package tgbench.prod.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Verifies that max_send_in_flight only tracks accepted sendMessage requests. */
class SendInFlightTest {

    private static final Pattern MAX_SEND =
            Pattern.compile("\"max_send_in_flight\":(\\d+)");
    private static final Pattern MAX_ALL = Pattern.compile("\"max_in_flight\":(\\d+)");
    private static final Pattern SEND_MESSAGES = Pattern.compile("\"send_messages\":(\\d+)");

    @TempDir Path temp;

    @Test
    void countsOnlyConcurrentSendMessages() throws Exception {
        Path corpus = TestSupport.writeCorpus(temp.resolve("corpus"), 1);
        HttpClient client = TestSupport.client(false, null);

        try (MockServer.Running server =
                MockServer.start(TestSupport.config(corpus, false, null, null, "h1"))) {
            RunState state = server.state();
            state.applyScenario(
                    new Scenario(
                            "s3",
                            0,
                            40,
                            0.0,
                            0,
                            0,
                            0,
                            "polling",
                            "",
                            "",
                            64,
                            0,
                            0,
                            0,
                            0,
                            0,
                            0,
                            0,
                            1));

            int sends = 5;
            int controlRequests = 20;
            ExecutorService pool = Executors.newFixedThreadPool(sends + controlRequests);

            try {
                List<CompletableFuture<HttpResponse<String>>> sendFutures = new ArrayList<>();

                for (int i = 0; i < sends; i++) {
                    final int index = i;
                    sendFutures.add(
                            CompletableFuture.supplyAsync(
                                    () ->
                                            sendMessageUnchecked(
                                                    client,
                                                    server.port(),
                                                    "u1000000: " + index),
                                    pool));
                }

                // recordReply() runs before the artificial delay, so reaching five means
                // every sendMessage has been accepted and is currently parked in delayMs.
                awaitField(state, SEND_MESSAGES, sends, 5_000);

                List<CompletableFuture<HttpResponse<String>>> statFutures = new ArrayList<>();

                for (int i = 0; i < controlRequests; i++) {
                    statFutures.add(
                            CompletableFuture.supplyAsync(
                                    () -> getStatsUnchecked(client, server.port()), pool));
                }

                for (CompletableFuture<HttpResponse<String>> future : sendFutures) {
                    assertEquals(200, future.get(10, TimeUnit.SECONDS).statusCode());
                }

                for (CompletableFuture<HttpResponse<String>> future : statFutures) {
                    assertEquals(200, future.get(10, TimeUnit.SECONDS).statusCode());
                }

                String stats = getStats(client, server.port()).body();
                int maxSend = intField(stats, MAX_SEND, "max_send_in_flight");

                assertTrue(
                        maxSend >= 2,
                        "expected overlapping sendMessage calls, got max_send_in_flight="
                                + maxSend);
                assertTrue(
                        maxSend <= sends,
                        "control-plane requests inflated max_send_in_flight: " + maxSend);

                // A control-only phase proves /_control/stats never touches the send gauge.
                state.reset(false);
                List<CompletableFuture<HttpResponse<String>>> controlOnly = new ArrayList<>();

                for (int i = 0; i < controlRequests; i++) {
                    controlOnly.add(
                            CompletableFuture.supplyAsync(
                                    () -> getStatsUnchecked(client, server.port()), pool));
                }

                for (CompletableFuture<HttpResponse<String>> future : controlOnly) {
                    assertEquals(200, future.get(10, TimeUnit.SECONDS).statusCode());
                }

                String controlStats = getStats(client, server.port()).body();
                assertEquals(
                        0,
                        intField(controlStats, MAX_SEND, "max_send_in_flight"),
                        "stats requests must not be counted as sendMessage in flight");
                assertTrue(
                        intField(controlStats, MAX_ALL, "max_in_flight") >= 1,
                        "stats requests should still be counted by max_in_flight");
            } finally {
                pool.shutdownNow();
            }
        }
    }

    private static HttpResponse<String> sendMessage(HttpClient client, int port, String text)
            throws Exception {
        String body = "{\"chat_id\":1,\"text\":\"" + text + "\"}";
        return TestSupport.postJson(
                client,
                "http://127.0.0.1:" + port + "/bot" + TestSupport.TOKEN + "/sendMessage",
                body);
    }

    private static HttpResponse<String> sendMessageUnchecked(
            HttpClient client, int port, String text) {
        try {
            return sendMessage(client, port, text);
        } catch (Exception e) {
            throw new CompletionException(e);
        }
    }

    private static HttpResponse<String> getStats(HttpClient client, int port) throws Exception {
        return TestSupport.get(client, "http://127.0.0.1:" + port + "/_control/stats");
    }

    private static HttpResponse<String> getStatsUnchecked(HttpClient client, int port) {
        try {
            return getStats(client, port);
        } catch (Exception e) {
            throw new CompletionException(e);
        }
    }

    private static void awaitField(
            RunState state, Pattern pattern, int expected, long timeoutMs) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs);
        int last = -1;

        while (System.nanoTime() < deadline) {
            last = intField(state.statsJson(state.isCompleted()), pattern, "field");

            if (last >= expected) {
                return;
            }

            Thread.sleep(1);
        }

        throw new AssertionError("expected field >= " + expected + " but was " + last);
    }

    private static int intField(String json, Pattern pattern, String name) {
        Matcher matcher = pattern.matcher(json);

        if (!matcher.find()) {
            throw new AssertionError("missing " + name + " in " + json);
        }

        return Integer.parseInt(matcher.group(1));
    }
}
