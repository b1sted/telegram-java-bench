package tgbench.prod.baseline;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import tgbench.prod.common.AsyncSubmitter;
import tgbench.prod.common.BotConfig;
import tgbench.prod.common.BotLifecycle;
import tgbench.prod.common.Broadcast;
import tgbench.prod.common.ChatDistributor;
import tgbench.prod.common.CommonHandler;
import tgbench.prod.common.FileDownloadResult;
import tgbench.prod.common.FileSupport;
import tgbench.prod.common.Limits;
import tgbench.prod.common.RateLimitHitException;
import tgbench.prod.common.RateLimitWorkload;
import tgbench.prod.common.RateLimitedSender;
import tgbench.prod.common.SendFunction;
import tgbench.prod.common.UpdateSideEffect;
import tgbench.prod.common.UpdateView;
import tgbench.prod.common.WebhookEndpoint;
import tgbench.prod.common.WebhookServer;
import tgbench.prod.common.WebhookServers;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain {@link HttpClient} + Jackson production-like bot for w3, w4 and w5.
 *
 * <p>w3 selects HTTP/2 or HTTP/1.1 on the outbound Bot API client. w4 downloads files through
 * {@code getFile} with either a byte-array or an input-stream body and uploads multipart
 * {@code sendDocument} requests from one reusable buffer. w5 delegates to the shared
 * {@link RateLimitedSender} with chats spread over {@code 1..50}.
 */
public final class Main {
    private static final Pattern RETRY_AFTER =
            Pattern.compile("\"retry_after\"\\s*:\\s*(\\d+)");

    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("prod-baseline");
        BotLifecycle lifecycle = new BotLifecycle(config);
        Limits limits = new Limits(config);
        ObjectMapper mapper = new ObjectMapper();
        HttpClient client =
                HttpClient.newBuilder()
                        .version(config.httpClientVersion())
                        .connectTimeout(Duration.ofSeconds(10))
                        .build();

        try {
            SendFunction rawSync =
                    (chatId, text) -> sendSync(client, mapper, config, chatId, text);
            AsyncSubmitter rawAsync =
                    (chatId, text, ok, fail) ->
                            sendAsync(client, mapper, config, chatId, text, ok, fail);
            SendFunction sync = limits.sync(rawSync);

            lifecycle.start();

            // Outbound-only runs (SEND_COUNT > 0) do not need a webhook server.
            if (config.sendCount() > 0 && !config.fileDownload() && !config.fileUpload()) {
                if (config.scenario().equals("w5")) {
                    try (RateLimitedSender sender =
                            new RateLimitedSender(config, lifecycle, rawSync)) {
                        RateLimitWorkload.run(config, lifecycle, sender, rawAsync);
                    }
                } else {
                    AsyncSubmitter async = limits.async(rawAsync);
                    Broadcast.run(config, lifecycle, sync, async);
                }

                return;
            }

            SendFunction reply;
            RateLimitedSender rateLimited = null;

            if (config.scenario().equals("w5")) {
                rateLimited = new RateLimitedSender(config, lifecycle, rawSync);
                reply = new ChatDistributor(rateLimited);
            } else if (config.fileUpload()) {
                // The upload itself carries the correlated caption; avoid a second reply.
                reply = (chatId, text) -> {};
            } else {
                reply = sync;
            }

            CommonHandler handler = new CommonHandler(config, reply, lifecycle, limits);
            UpdateSideEffect sideEffect =
                    config.fileOp().equals("none")
                            ? null
                            : new HttpFileSideEffect(config, lifecycle, client, mapper);
            WebhookEndpoint endpoint =
                    new WebhookEndpoint(
                            config,
                            handler,
                            config.newHandlerExecutor(),
                            body -> toView(mapper, body),
                            sideEffect);
            WebhookServer server = WebhookServers.create(config, endpoint);
            server.start();

            System.out.printf(
                    "WEBHOOK_READY bot=%s engine=%s port=%d path=%s ack=%s scenario=%s%n",
                    config.botName(),
                    config.webhookEngine(),
                    config.webhookPort(),
                    config.webhookPath(),
                    config.webhookAckMode(),
                    config.scenario());
            System.out.flush();
        } catch (Throwable t) {
            lifecycle.fatal(t);
        }
    }

    private static void sendSync(
            HttpClient client, ObjectMapper mapper, BotConfig config, long chatId, String text)
            throws Exception {
        HttpRequest request = sendRequest(mapper, config, chatId, text);
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        checkSendResponse(mapper, response.statusCode(), response.body());
    }

    private static void sendAsync(
            HttpClient client,
            ObjectMapper mapper,
            BotConfig config,
            long chatId,
            String text,
            Runnable ok,
            Consumer<Throwable> fail) {
        HttpRequest request = sendRequest(mapper, config, chatId, text);
        client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .whenComplete(
                        (response, error) -> {
                            if (error != null) {
                                fail.accept(error);
                                return;
                            }

                            try {
                                checkSendResponse(
                                        mapper, response.statusCode(), response.body());
                                ok.run();
                            } catch (Throwable t) {
                                fail.accept(t);
                            }
                        });
    }

    private static HttpRequest sendRequest(
            ObjectMapper mapper, BotConfig config, long chatId, String text) {
        ObjectNode body = mapper.createObjectNode();
        body.put("chat_id", chatId);
        body.put("text", text);
        return HttpRequest.newBuilder(URI.create(config.botApiUrl() + "/sendMessage"))
                .timeout(Duration.ofSeconds(120))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
    }

    private static void checkSendResponse(ObjectMapper mapper, int status, String body)
            throws Exception {
        if (status == 429) {
            throw new RateLimitHitException(retryAfter(body));
        }

        if (status != 200) {
            throw new IOException("sendMessage HTTP " + status + ": " + body);
        }

        JsonNode node = mapper.readTree(body);

        if (!node.path("ok").asBoolean(false)) {
            throw new IOException("sendMessage ok=false: " + body);
        }
    }

    private static int retryAfter(String body) {
        Matcher matcher = RETRY_AFTER.matcher(body);

        if (matcher.find()) {
            return Math.max(1, Integer.parseInt(matcher.group(1)));
        }

        return 1;
    }

    /** Maps the three update shapes present in the corpus to the shared view. */
    private static UpdateView toView(ObjectMapper mapper, byte[] body) {
        try {
            JsonNode update = mapper.readTree(body);
            long updateId = update.path("update_id").asLong(-1L);

            if (update.hasNonNull("message")) {
                return messageView(updateId, "message", update.get("message"));
            }

            if (update.hasNonNull("edited_message")) {
                return messageView(updateId, "edited_message", update.get("edited_message"));
            }

            if (update.hasNonNull("callback_query")) {
                JsonNode callback = update.get("callback_query");
                JsonNode callbackMessage = callback.path("message");
                Long chatId =
                        callbackMessage.isObject() ? idOrNull(callbackMessage.path("chat")) : null;
                Long fromId = idOrNull(callback.path("from"));
                int textLength =
                        callbackMessage.isObject() ? textLength(callbackMessage.path("text")) : 0;
                int entities =
                        callbackMessage.isObject() ? arraySize(callbackMessage.path("entities")) : 0;
                return new UpdateView(
                        updateId, "callback_query", chatId, fromId, textLength, entities);
            }

            return new UpdateView(updateId, "other", null, null, 0, 0);
        } catch (IOException e) {
            throw new IllegalArgumentException("cannot parse update", e);
        }
    }

    private static UpdateView messageView(long updateId, String type, JsonNode message) {
        Long chatId = idOrNull(message.path("chat"));
        Long fromId = idOrNull(message.path("from"));
        int textLength = textLength(message.path("text"));
        int entities = arraySize(message.path("entities"));
        JsonNode document = message.path("document");
        String documentFileId =
                document.isObject() && document.hasNonNull("file_id")
                        ? document.get("file_id").asText()
                        : null;
        Long documentSize =
                document.isObject() && document.hasNonNull("file_size")
                        ? document.get("file_size").asLong()
                        : null;
        return new UpdateView(
                updateId,
                type,
                chatId,
                fromId,
                textLength,
                entities,
                documentFileId,
                documentSize);
    }

    private static Long idOrNull(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }

        JsonNode id = node.path("id");

        if (id.isNumber()) {
            return id.asLong();
        }

        if (id.isTextual()) {
            try {
                return Long.parseLong(id.asText());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }

        return null;
    }

    private static int textLength(JsonNode text) {
        return text != null && text.isTextual() ? text.asText().length() : 0;
    }

    private static int arraySize(JsonNode node) {
        return node != null && node.isArray() ? node.size() : 0;
    }

    /**
     * Baseline w4 file work. Download first calls {@code getFile} to obtain the path, then reads the
     * payload with the configured body handler. Upload sends a multipart document built from one
     * buffer allocated at startup.
     */
    private static final class HttpFileSideEffect implements UpdateSideEffect {
        private final BotConfig config;
        private final BotLifecycle lifecycle;
        private final HttpClient client;
        private final ObjectMapper mapper;
        private final byte[] uploadBuffer;

        private HttpFileSideEffect(
                BotConfig config,
                BotLifecycle lifecycle,
                HttpClient client,
                ObjectMapper mapper) {
            this.config = config;
            this.lifecycle = lifecycle;
            this.client = client;
            this.mapper = mapper;
            this.uploadBuffer = FileSupport.buffer(config.fileSizeBytes());
        }

        @Override
        public void accept(UpdateView update) throws Exception {
            if (config.fileDownload()) {
                download(update);
            } else if (config.fileUpload()) {
                upload(update);
            }
        }

        private void download(UpdateView update) throws Exception {
            String fileId =
                    update.documentFileId() == null
                            ? "prod-file-" + config.fileSizeBytes()
                            : update.documentFileId();
            ObjectNode body = mapper.createObjectNode();
            body.put("file_id", fileId);
            HttpRequest getFile =
                    HttpRequest.newBuilder(URI.create(config.botApiUrl() + "/getFile"))
                            .timeout(Duration.ofSeconds(120))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                            .build();
            HttpResponse<String> response =
                    client.send(getFile, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new IOException("getFile HTTP " + response.statusCode());
            }

            JsonNode node = mapper.readTree(response.body());
            String filePath = node.path("result").path("file_path").asText(null);

            if (filePath == null || filePath.isBlank()) {
                throw new IOException("getFile returned no file_path: " + response.body());
            }

            String url =
                    config.mockUrl() + "/file/bot" + config.token() + "/" + filePath;
            HttpRequest download =
                    HttpRequest.newBuilder(URI.create(url))
                            .timeout(Duration.ofSeconds(120))
                            .GET()
                            .build();
            FileDownloadResult result;

            if (config.streamFiles()) {
                HttpResponse<InputStream> streamed =
                        client.send(download, HttpResponse.BodyHandlers.ofInputStream());

                if (streamed.statusCode() != 200) {
                    throw new IOException("file download HTTP " + streamed.statusCode());
                }

                try (InputStream input = streamed.body()) {
                    result = FileSupport.consume(input, new byte[64 * 1024]);
                }
            } else {
                HttpResponse<byte[]> bytes =
                        client.send(download, HttpResponse.BodyHandlers.ofByteArray());

                if (bytes.statusCode() != 200) {
                    throw new IOException("file download HTTP " + bytes.statusCode());
                }

                result = FileSupport.digest(bytes.body());
            }

            FileSupport.requireSize(result, config.fileSizeBytes());
            lifecycle.addBytesDownloaded(result.bytes());
        }

        private void upload(UpdateView update) throws Exception {
            long chatId = update.chatId() == null ? 1L : update.chatId();
            String boundary = "----prod-baseline-" + Long.toHexString(System.nanoTime());
            byte[] head =
                    ("--"
                                    + boundary
                                    + "\r\nContent-Disposition: form-data; name=\"chat_id\""
                                    + "\r\n\r\n"
                                    + chatId
                                    + "\r\n--"
                                    + boundary
                                    + "\r\nContent-Disposition: form-data; name=\"caption\""
                                    + "\r\n\r\nu"
                                    + update.updateId()
                                    + ": upload\r\n--"
                                    + boundary
                                    + "\r\nContent-Disposition: form-data; name=\"document\";"
                                    + " filename=\"bench.bin\"\r\n"
                                    + "Content-Type: application/octet-stream\r\n\r\n")
                            .getBytes(StandardCharsets.UTF_8);
            byte[] tail =
                    ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
            HttpRequest request =
                    HttpRequest.newBuilder(URI.create(config.botApiUrl() + "/sendDocument"))
                            .timeout(Duration.ofSeconds(120))
                            .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                            .POST(
                                    HttpRequest.BodyPublishers.ofByteArrays(
                                            List.of(head, uploadBuffer, tail)))
                            .build();
            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 429) {
                throw new RateLimitHitException(retryAfter(response.body()));
            }

            if (response.statusCode() != 200) {
                throw new IOException(
                        "sendDocument HTTP " + response.statusCode() + ": " + response.body());
            }

            JsonNode node = mapper.readTree(response.body());

            if (!node.path("ok").asBoolean(false)) {
                throw new IOException("sendDocument ok=false: " + response.body());
            }

            lifecycle.addBytesUploaded(uploadBuffer.length);
        }
    }
}
