package tgbench.prod.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.nio.file.Path;

/** Integration tests for the stateful global and per-chat token buckets. */
class RateLimiterTest {

    @TempDir Path temp;

    @Test
    void globalBucketReturns429WithRetryAfter() throws Exception {
        Path corpus = TestSupport.writeCorpus(temp.resolve("global-corpus"), 1);
        HttpClient client = TestSupport.client(false, null);

        try (MockServer.Running server =
                MockServer.start(TestSupport.config(corpus, false, null, null, "h1"))) {
            RunState state = server.state();
            state.applyScenario(
                    TestSupport.scenario(
                            "w5", 0, "polling", "", "", 64, 0, 1, 0, 1, 2));

            HttpResponse<String> first = sendMessage(client, server.port(), 1, "u1000000: one");
            HttpResponse<String> second = sendMessage(client, server.port(), 1, "u1000000: two");

            assertEquals(200, first.statusCode());
            assertEquals(429, second.statusCode());
            assertTrue(second.body().contains("\"error_code\":429"));
            assertTrue(second.body().contains("\"retry_after\":2"));
            assertEquals("2", second.headers().firstValue("Retry-After").orElse(""));
            assertTrue(
                    state.statsJson(state.isCompleted()).contains("\"rate_limited_429\":1"));
        }
    }

    @Test
    void perChatBucketIsIndependentForDifferentChats() throws Exception {
        Path corpus = TestSupport.writeCorpus(temp.resolve("chat-corpus"), 1);
        HttpClient client = TestSupport.client(false, null);

        try (MockServer.Running server =
                MockServer.start(TestSupport.config(corpus, false, null, null, "h1"))) {
            RunState state = server.state();
            state.applyScenario(
                    TestSupport.scenario(
                            "w5", 0, "polling", "", "", 64, 0, 0, 1, 1, 1));

            HttpResponse<String> chat1First = sendMessage(client, server.port(), 1, "u1000000: a");
            HttpResponse<String> chat1Second = sendMessage(client, server.port(), 1, "u1000000: b");
            HttpResponse<String> chat2First = sendMessage(client, server.port(), 2, "u1000000: c");

            assertEquals(200, chat1First.statusCode());
            assertEquals(429, chat1Second.statusCode());
            assertEquals(200, chat2First.statusCode());
            assertTrue(
                    state.statsJson(state.isCompleted()).contains("\"rate_limited_429\":1"));
        }
    }

    private static HttpResponse<String> sendMessage(
            HttpClient client, int port, long chatId, String text) throws Exception {
        String body = "{\"chat_id\":" + chatId + ",\"text\":\"" + text + "\"}";
        return TestSupport.postJson(
                client,
                "http://127.0.0.1:" + port + "/bot" + TestSupport.TOKEN + "/sendMessage",
                body);
    }
}
