package tgbench.bot.baseline;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import tgbench.bot.common.AsyncSubmitter;
import tgbench.bot.common.BotConfig;
import tgbench.bot.common.BotLifecycle;
import tgbench.bot.common.Broadcast;
import tgbench.bot.common.CommonHandler;
import tgbench.bot.common.Limits;
import tgbench.bot.common.SendFunction;
import tgbench.bot.common.UpdateView;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Baseline: plain java.net.http.HttpClient (HTTP/1.1), hand-written getUpdates loop, Jackson
 * JsonNode parsing, and a configurable handler executor.
 */
public final class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);
    private static final int LIMIT = 100;

    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("baseline");
        BotLifecycle lifecycle = new BotLifecycle(config);
        Limits limits = new Limits(config);
        ObjectMapper mapper = new ObjectMapper();
        HttpClient client =
                HttpClient.newBuilder()
                        .version(HttpClient.Version.HTTP_1_1)
                        .connectTimeout(Duration.ofSeconds(10))
                        .build();

        try {
            // s3 bypasses polling entirely.
            if (config.s3()) {
                lifecycle.start();
                SendFunction sync =
                        limits.sync(
                                (chatId, text) -> sendSync(client, mapper, config, chatId, text));
                AsyncSubmitter async =
                        limits.async(
                                (chatId, text, ok, fail) ->
                                        sendAsync(client, mapper, config, chatId, text, ok, fail));
                Broadcast.run(config, lifecycle, sync, async);
                return;
            }

            // Build the shared handler once so every update follows the same path.
            ExecutorService handlers =
                    config.virtualThreads()
                            ? Executors.newVirtualThreadPerTaskExecutor()
                            : Executors.newFixedThreadPool(
                                    config.threads(),
                                    Thread.ofPlatform().name("handler-", 0).factory());
            CommonHandler handler =
                    new CommonHandler(
                            config,
                            limits.sync(
                                    (chatId, text) ->
                                            sendSync(client, mapper, config, chatId, text)),
                            lifecycle,
                            limits);
            lifecycle.start();
            pollLoop(client, mapper, config, lifecycle, handler, handlers);
        } catch (Throwable t) {
            lifecycle.fatal(t);
        }
    }

    private static void pollLoop(
            HttpClient client,
            ObjectMapper mapper,
            BotConfig config,
            BotLifecycle lifecycle,
            CommonHandler handler,
            ExecutorService handlers)
            throws Exception {
        long offset = 0L;

        while (!lifecycle.isFinished()) {
            JsonNode response = getUpdates(client, mapper, config, offset);

            if (response == null) {
                sleep(50);
                continue;
            }

            JsonNode result = response.path("result");

            if (!result.isArray()) {
                log.warn("getUpdates result is not an array: {}", result);
                sleep(100);
                continue;
            }

            // Advance the offset monotonically, even if a batch arrives out of order.
            long nextOffset = offset;

            for (JsonNode update : result) {
                long updateId = update.path("update_id").asLong(-1L);

                if (updateId >= 0) {
                    nextOffset = Math.max(nextOffset, updateId + 1);
                }

                try {
                    UpdateView view = toView(update);
                    handlers.execute(() -> handler.handle(view));
                } catch (Throwable t) {
                    lifecycle.onError(updateId, t);
                }
            }

            offset = nextOffset;
        }
    }

    private static JsonNode getUpdates(
            HttpClient client, ObjectMapper mapper, BotConfig config, long offset) {
        try {
            ObjectNode body = mapper.createObjectNode();
            body.put("offset", offset);
            body.put("limit", LIMIT);
            body.put("timeout", config.pollTimeoutSec());
            HttpRequest request =
                    HttpRequest.newBuilder(URI.create(config.botApiUrl() + "/getUpdates"))
                            .timeout(Duration.ofSeconds(config.pollTimeoutSec() + 10L))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                            .build();
            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                log.warn("getUpdates HTTP {}: {}", response.statusCode(), response.body());
                return null;
            }

            JsonNode node = mapper.readTree(response.body());

            if (!node.path("ok").asBoolean(false)) {
                log.warn("getUpdates ok=false: {}", response.body());
                return null;
            }

            return node;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }

            log.warn("getUpdates failed: {}", e.toString());
            return null;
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
                                checkSendResponse(mapper, response.statusCode(), response.body());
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
            throws IOException {
        if (status != 200) {
            throw new IOException("sendMessage HTTP " + status + ": " + body);
        }

        JsonNode node = mapper.readTree(body);

        if (!node.path("ok").asBoolean(false)) {
            throw new IOException("sendMessage ok=false: " + body);
        }
    }

    /** Maps the three update shapes present in the corpus to the shared view. */
    private static UpdateView toView(JsonNode update) {
        long updateId = update.path("update_id").asLong(-1L);
        JsonNode message;

        if (update.hasNonNull("message")) {
            message = update.get("message");
            return messageView(updateId, "message", message);
        }

        if (update.hasNonNull("edited_message")) {
            message = update.get("edited_message");
            return messageView(updateId, "edited_message", message);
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
            return new UpdateView(updateId, "callback_query", chatId, fromId, textLength, entities);
        }

        return new UpdateView(updateId, "other", null, null, 0, 0);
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

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
