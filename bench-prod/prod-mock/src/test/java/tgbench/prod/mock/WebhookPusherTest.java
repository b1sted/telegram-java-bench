package tgbench.prod.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

/** Integration tests for the non-blocking webhook pusher. */
class WebhookPusherTest {

    @TempDir Path temp;

    @Test
    void pushesUpdatesWithSecretAndCountsInlineReply() throws Exception {
        Path corpus = TestSupport.writeCorpus(temp.resolve("corpus"), 1);

        try (Target target = new Target(true);
                MockServer.Running server =
                        MockServer.start(TestSupport.config(corpus, false, null, null, "h1"))) {
            RunState state = server.state();
            state.applyScenario(
                    TestSupport.scenario(
                            "w4", 1, "webhook", target.url(), "super-secret", 8, 0, 0, 0, 0, 1));

            TestSupport.await(
                    Duration.ofSeconds(10),
                    () -> {
                        String stats = state.statsJson(state.isCompleted());
                        return stats.contains("\"unique_replied\":1")
                                && stats.contains("\"webhook_ack_ok\":1");
                    });

            assertEquals("super-secret", target.secretToken());
            assertTrue(target.lastBody().contains("\"update_id\":1000000"));

            String stats = state.statsJson(state.isCompleted());
            assertTrue(stats.contains("\"webhook_sent\":1"));
            assertTrue(stats.contains("\"webhook_non_200\":0"));
            assertTrue(stats.contains("\"webhook_errors\":0"));
            assertTrue(stats.contains("\"ack_latency_ms\""));
        }
    }

    @Test
    void correlatesForwardedSendMessageWithWebhookUpdate() throws Exception {
        Path corpus = TestSupport.writeCorpus(temp.resolve("forward-corpus"), 1);

        try (Target target = new Target(false);
                MockServer.Running server =
                        MockServer.start(TestSupport.config(corpus, false, null, null, "h1"))) {
            target.setMockBaseUrl("http://127.0.0.1:" + server.port());
            RunState state = server.state();
            state.applyScenario(
                    TestSupport.scenario(
                            "w4", 1, "webhook", target.url(), "token-2", 4, 0, 0, 0, 0, 1));

            TestSupport.await(
                    Duration.ofSeconds(10),
                    () -> {
                        String stats = state.statsJson(state.isCompleted());
                        return stats.contains("\"unique_replied\":1")
                                && stats.contains("\"webhook_ack_ok\":1");
                    });

            String stats = state.statsJson(state.isCompleted());
            assertTrue(stats.contains("\"webhook_ack_ok\":1"));
            assertTrue(stats.contains("\"send_messages\":1"));
        }
    }

    /** Minimal target that either replies inline or forwards a sendMessage to the mock. */
    private static final class Target implements AutoCloseable {
        private final HttpServer server;
        private final boolean inline;
        private final AtomicReference<String> secretToken = new AtomicReference<>("");
        private final AtomicReference<String> lastBody = new AtomicReference<>("");
        private final AtomicReference<String> mockBaseUrl = new AtomicReference<>("");
        private final HttpClient client = HttpClient.newHttpClient();

        private Target(boolean inline) throws IOException {
            this.inline = inline;
            this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            this.server.setExecutor(Executors.newFixedThreadPool(2));
            this.server.createContext("/", this::handle);
            this.server.start();
        }

        private void setMockBaseUrl(String url) {
            mockBaseUrl.set(url);
        }

        private String url() {
            return "http://127.0.0.1:" + server.getAddress().getPort() + "/webhook";
        }

        private String secretToken() {
            return secretToken.get();
        }

        private String lastBody() {
            return lastBody.get();
        }

        private void handle(HttpExchange exchange) throws IOException {
            byte[] body = exchange.getRequestBody().readAllBytes();
            lastBody.set(new String(body, StandardCharsets.UTF_8));
            secretToken.set(
                    exchange.getRequestHeaders().getFirst("X-Telegram-Bot-Api-Secret-Token"));

            if (inline) {
                byte[] response =
                        ("{\"method\":\"sendMessage\",\"chat_id\":1,"
                                        + "\"text\":\"u1000000: inline\"}")
                                .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
                exchange.close();
                return;
            }

            String base = mockBaseUrl.get();

            if (!base.isEmpty()) {
                try {
                    String request =
                            "{\"chat_id\":1,\"text\":\"u1000000: forwarded\"}";
                    client.send(
                            java.net.http.HttpRequest.newBuilder(
                                            java.net.URI.create(
                                                    base
                                                            + "/bot"
                                                            + TestSupport.TOKEN
                                                            + "/sendMessage"))
                                    .header("Content-Type", "application/json")
                                    .POST(
                                            java.net.http.HttpRequest.BodyPublishers.ofString(
                                                    request))
                                    .build(),
                            java.net.http.HttpResponse.BodyHandlers.discarding());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }

            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
