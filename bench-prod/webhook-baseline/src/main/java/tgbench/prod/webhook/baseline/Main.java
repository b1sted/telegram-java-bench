package tgbench.prod.webhook.baseline;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import tgbench.prod.common.AsyncSubmitter;
import tgbench.prod.common.BotConfig;
import tgbench.prod.common.BotLifecycle;
import tgbench.prod.common.CommonHandler;
import tgbench.prod.common.Limits;
import tgbench.prod.common.RateLimitedException;
import tgbench.prod.common.RetrySupport;
import tgbench.prod.common.SendFunction;
import tgbench.prod.common.UpdateSideEffect;
import tgbench.prod.common.UpdateView;
import tgbench.prod.common.WebhookEndpoint;
import tgbench.prod.common.WebhookServer;
import tgbench.prod.common.WebhookServers;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Baseline webhook bot: plain {@link HttpClient} and Jackson, no Telegram library.
 *
 * <p>Supports {@code WEBHOOK_ENGINE=javalin|netty}. The secret header is checked by the shared
 * endpoint; a mismatch returns 403 before the body is parsed.
 */
public final class Main {
    private static final Pattern RETRY_AFTER =
            Pattern.compile("\"retry_after\"\\s*:\\s*(\\d+)");

    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("webhook-baseline");

        if (!config.webhookEngine().equals("javalin")
                && !config.webhookEngine().equals("netty")) {
            throw new IllegalArgumentException(
                    "webhook-baseline supports WEBHOOK_ENGINE=javalin|netty");
        }

        BotLifecycle lifecycle = new BotLifecycle(config);
        Limits limits = new Limits(config);
        ObjectMapper mapper = new ObjectMapper();
        HttpClient client =
                HttpClient.newBuilder()
                        .version(config.httpClientVersion())
                        .connectTimeout(Duration.ofSeconds(10))
                        .build();

        SendFunction rawSync =
                (chatId, text) -> sendSync(client, mapper, config, chatId, text);
        SendFunction sync = limits.sync(RetrySupport.wrap(config, lifecycle, rawSync));
        AsyncSubmitter rawAsync =
                (chatId, text, ok, fail) ->
                        sendAsync(client, mapper, config, lifecycle, chatId, text, ok, fail);
        AsyncSubmitter async = limits.async(rawAsync);
        CommonHandler handler = new CommonHandler(config, sync, lifecycle, limits);

        lifecycle.start();

        UpdateSideEffect sideEffect =
                config.fileOp().equals("none")
                        ? null
                        : new HttpFileSideEffect(config, lifecycle, client);
        WebhookEndpoint endpoint =
                new WebhookEndpoint(
                        config,
                        handler,
                        config.newHandlerExecutor(),
                        body -> toView(mapper, body),
                        sideEffect,
                        stream -> toView(readTree(mapper, stream)));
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
            BotLifecycle lifecycle,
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
                                if (RetrySupport.isRateLimit(t)) {
                                    lifecycle.recordRateLimited();
                                }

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
            throws IOException, RateLimitedException {
        if (status == 429) {
            throw new RateLimitedException(retryAfter(body));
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
        return toView(readTree(mapper, body));
    }

    private static UpdateView toView(JsonNode update) {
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
    }

    private static JsonNode readTree(ObjectMapper mapper, byte[] body) {
        try {
            return mapper.readTree(body);
        } catch (IOException e) {
            throw new IllegalArgumentException("cannot parse update", e);
        }
    }

    private static JsonNode readTree(ObjectMapper mapper, InputStream stream) {
        try {
            return mapper.readTree(stream);
        } catch (IOException e) {
            throw new IllegalArgumentException("cannot parse update", e);
        }
    }

    private static UpdateView messageView(long updateId, String type, JsonNode message) {
        Long chatId = idOrNull(message.path("chat"));
        Long fromId = idOrNull(message.path("from"));
        int textLength = textLength(message.path("text"));
        int entities = arraySize(message.path("entities"));
        return new UpdateView(updateId, type, chatId, fromId, textLength, entities);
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
     * Baseline file work: one GET or multipart POST per update. This exercises the mock's file
     * endpoints without depending on a library's file API.
     */
    private static final class HttpFileSideEffect implements UpdateSideEffect {
        private final BotConfig config;
        private final BotLifecycle lifecycle;
        private final HttpClient client;

        private HttpFileSideEffect(BotConfig config, BotLifecycle lifecycle, HttpClient client) {
            this.config = config;
            this.lifecycle = lifecycle;
            this.client = client;
        }

        @Override
        public void accept(UpdateView update) throws Exception {
            if (config.fileDownload()) {
                download();
            } else if (config.fileUpload()) {
                upload(update.chatId() == null ? 1L : update.chatId());
            }
        }

        private void download() throws Exception {
            String url =
                    config.mockUrl()
                            + "/file/bot"
                            + config.token()
                            + "/documents/bench-"
                            + config.fileSizeBytes()
                            + ".bin";
            HttpRequest request =
                    HttpRequest.newBuilder(URI.create(url))
                            .timeout(Duration.ofSeconds(120))
                            .GET()
                            .build();

            if (config.streamFiles()) {
                HttpResponse<InputStream> response =
                        client.send(request, HttpResponse.BodyHandlers.ofInputStream());

                if (response.statusCode() != 200) {
                    throw new IOException("file download HTTP " + response.statusCode());
                }

                long total = 0L;

                try (InputStream input = response.body()) {
                    byte[] buffer = new byte[64 * 1024];
                    int read;

                    while ((read = input.read(buffer)) >= 0) {
                        total += read;
                    }
                }

                lifecycle.addBytesDownloaded(total);
            } else {
                HttpResponse<byte[]> response =
                        client.send(request, HttpResponse.BodyHandlers.ofByteArray());

                if (response.statusCode() != 200) {
                    throw new IOException("file download HTTP " + response.statusCode());
                }

                lifecycle.addBytesDownloaded(response.body().length);
            }
        }

        private void upload(long chatId) throws Exception {
            long size = config.fileSizeBytes();

            if (size > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("FILE_SIZE_BYTES is too large for the baseline");
            }

            byte[] file = new byte[(int) size];
            String boundary = "----prod-baseline-" + Long.toHexString(System.nanoTime());
            byte[] body = multipart(boundary, chatId, file);
            HttpRequest.BodyPublisher publisher =
                    config.streamFiles()
                            ? HttpRequest.BodyPublishers.ofInputStream(
                                    () -> new ByteArrayInputStream(body))
                            : HttpRequest.BodyPublishers.ofByteArray(body);
            HttpRequest request =
                    HttpRequest.newBuilder(URI.create(config.botApiUrl() + "/sendDocument"))
                            .timeout(Duration.ofSeconds(120))
                            .header(
                                    "Content-Type",
                                    "multipart/form-data; boundary=" + boundary)
                            .POST(publisher)
                            .build();
            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new IOException(
                        "sendDocument HTTP " + response.statusCode() + ": " + response.body());
            }

            lifecycle.addBytesUploaded(file.length);
        }

        private static byte[] multipart(String boundary, long chatId, byte[] file)
                throws IOException {
            ByteArrayOutputStream out = new ByteArrayOutputStream(file.length + 512);
            out.write(
                    ("--" + boundary + "\r\n")
                            .getBytes(StandardCharsets.UTF_8));
            out.write(
                    "Content-Disposition: form-data; name=\"chat_id\"\r\n\r\n"
                            .getBytes(StandardCharsets.UTF_8));
            out.write(Long.toString(chatId).getBytes(StandardCharsets.UTF_8));
            out.write("\r\n".getBytes(StandardCharsets.UTF_8));
            out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(
                    "Content-Disposition: form-data; name=\"document\"; filename=\"bench.bin\"\r\n"
                            .getBytes(StandardCharsets.UTF_8));
            out.write(
                    "Content-Type: application/octet-stream\r\n\r\n"
                            .getBytes(StandardCharsets.UTF_8));
            out.write(file);
            out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            return out.toByteArray();
        }
    }
}
