package tgbench.prod.common;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookEndpointStreamTest {
    private static final String UPDATE =
            "{\"update_id\":42,\"message\":{\"message_id\":1,"
                    + "\"chat\":{\"id\":1001,\"type\":\"private\"},"
                    + "\"from\":{\"id\":7,\"first_name\":\"bench\"},\"text\":\"hello\"}}";
    private static final Pattern UPDATE_ID = Pattern.compile("\"update_id\"\\s*:\\s*(-?\\d+)");
    private static final Pattern CHAT_ID =
            Pattern.compile("\"chat\"\\s*:\\s*\\{\\s*\"id\"\\s*:\\s*(-?\\d+)");

    @Test
    void streamIsParsedBeforeAsyncHandleStreamReturns() throws Exception {
        BotConfig config = config("", "async");
        ExecutorService executor = Executors.newSingleThreadExecutor();
        CountDownLatch releaseExecutor = new CountDownLatch(1);
        CountDownLatch handled = new CountDownLatch(1);
        AtomicReference<Long> sentChatId = new AtomicReference<>();
        AtomicReference<String> sentText = new AtomicReference<>();

        // Occupy the only executor thread: if parsing happened in the background, the
        // stream would still be unread when handleStream returns.
        executor.execute(
                () -> {
                    try {
                        releaseExecutor.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });

        CommonHandler handler =
                new CommonHandler(
                        config,
                        (chatId, text) -> {
                            sentChatId.set(chatId);
                            sentText.set(text);
                            handled.countDown();
                        },
                        new BotLifecycle(config),
                        new Limits(config));

        Function<byte[], UpdateView> byteParser =
                body -> {
                    throw new AssertionError("byte[] parser must not be used in stream mode");
                };
        ByteArrayInputStream body =
                new ByteArrayInputStream(UPDATE.getBytes(StandardCharsets.UTF_8));
        WebhookEndpoint endpoint =
                new WebhookEndpoint(config, handler, executor, byteParser, null,
                        WebhookEndpointStreamTest::parse);

        try {
            WebhookResponse response = endpoint.handleStream(null, body);

            assertEquals(200, response.status());
            assertEquals(0, body.available(), "stream must be consumed before handleStream returns");
            assertFalse(
                    handled.await(200, TimeUnit.MILLISECONDS),
                    "async handler must run on the executor, not inline");

            releaseExecutor.countDown();

            assertTrue(handled.await(5, TimeUnit.SECONDS), "handler did not run");
            assertEquals(Long.valueOf(1001L), sentChatId.get());
            assertEquals(config.replyText(42L), sentText.get());
        } finally {
            releaseExecutor.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void wrongSecretReturnsForbiddenWithoutReadingBody() throws Exception {
        BotConfig config = config("sec", "async");
        ExecutorService executor = Executors.newSingleThreadExecutor();
        UnreadableInputStream body = new UnreadableInputStream();

        Function<byte[], UpdateView> byteParser =
                bytes -> {
                    throw new AssertionError("byte[] parser must not run");
                };
        Function<InputStream, UpdateView> streamParser =
                stream -> {
                    throw new AssertionError("stream parser must not run");
                };
        WebhookEndpoint endpoint =
                new WebhookEndpoint(
                        config, dummyHandler(config), executor, byteParser, null, streamParser);

        try {
            WebhookResponse response = endpoint.handleStream("wrong", body);

            assertEquals(403, response.status());
            assertEquals(0, body.reads, "body must not be read when the secret is wrong");
        } finally {
            executor.shutdownNow();
        }
    }

    private static CommonHandler dummyHandler(BotConfig config) {
        return new CommonHandler(
                config, (chatId, text) -> {}, new BotLifecycle(config), new Limits(config));
    }

    /** Minimal streaming parser used by the test; consumes the whole stream. */
    private static UpdateView parse(InputStream input) {
        try {
            String json = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            Matcher updateId = UPDATE_ID.matcher(json);
            Matcher chatId = CHAT_ID.matcher(json);

            if (!updateId.find() || !chatId.find()) {
                throw new IllegalArgumentException("cannot parse update");
            }

            return new UpdateView(
                    Long.parseLong(updateId.group(1)),
                    "message",
                    Long.parseLong(chatId.group(1)),
                    7L,
                    5,
                    0);
        } catch (IOException e) {
            throw new IllegalArgumentException("cannot read update", e);
        }
    }

    private static BotConfig config(String webhookSecret, String ackMode) {
        return new BotConfig(
                "test",
                "http://127.0.0.1:1",
                "123456:TESTTOKEN",
                "w1",
                0,
                "build/test-metrics.json",
                9090,
                "/webhook",
                webhookSecret,
                ackMode,
                "javalin",
                "h1",
                "none",
                0L,
                "stream",
                "none",
                0,
                0,
                50,
                1,
                1,
                "platform",
                0,
                0,
                0,
                0,
                "sync",
                0L,
                0,
                false,
                true,
                false);
    }

    private static final class UnreadableInputStream extends InputStream {
        private int reads;

        @Override
        public int read() {
            reads++;
            throw new AssertionError("body must not be read");
        }

        @Override
        public int read(byte[] buffer, int offset, int length) {
            reads++;
            throw new AssertionError("body must not be read");
        }
    }
}
