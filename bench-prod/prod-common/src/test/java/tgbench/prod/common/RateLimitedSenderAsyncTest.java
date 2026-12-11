package tgbench.prod.common;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitedSenderAsyncTest {

    @Test
    void sendAsyncReturnsImmediatelyAndRetriesRateLimits() throws Exception {
        BotConfig config = config("proactive", 10_000, 0, 100);
        BotLifecycle lifecycle = new BotLifecycle(config);
        AtomicInteger calls = new AtomicInteger();
        AsyncSubmitter submitter =
                (chatId, text, ok, fail) -> {
                    if (calls.incrementAndGet() <= 10) {
                        fail.accept(new RateLimitHitException(1));
                    } else {
                        ok.run();
                    }
                };

        List<CompletableFuture<Void>> futures =
                Collections.synchronizedList(new ArrayList<>());
        CountDownLatch ready = new CountDownLatch(100);
        CountDownLatch go = new CountDownLatch(1);
        CountDownLatch submitted = new CountDownLatch(100);
        ExecutorService callers = Executors.newVirtualThreadPerTaskExecutor();

        try (RateLimitedSender sender =
                new RateLimitedSender(config, lifecycle, (chatId, text) -> {})) {
            for (int i = 0; i < 100; i++) {
                final int index = i;
                callers.execute(
                        () -> {
                            ready.countDown();

                            try {
                                go.await();
                                long chatId = 1L + (index % config.rateChats());
                                futures.add(
                                        sender.sendAsync(
                                                chatId, "w5-" + index, submitter));
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            } finally {
                                submitted.countDown();
                            }
                        });
            }

            assertTrue(ready.await(5, TimeUnit.SECONDS), "callers did not start");
            long start = System.nanoTime();
            go.countDown();
            assertTrue(submitted.await(5, TimeUnit.SECONDS), "sendAsync did not return");
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

            assertTrue(
                    elapsedMs < 50L,
                    "100 sendAsync calls blocked for " + elapsedMs + " ms");
            assertEquals(100, futures.size());

            CompletableFuture<?>[] pending;

            synchronized (futures) {
                pending = futures.toArray(new CompletableFuture<?>[0]);
            }

            CompletableFuture.allOf(pending).get(15, TimeUnit.SECONDS);

            for (CompletableFuture<Void> future : futures) {
                assertTrue(future.isDone(), "future did not complete");
                assertFalse(future.isCompletedExceptionally(), "future failed");
            }

            assertEquals(10L, sender.rateLimitedHits());
            assertEquals(10L, sender.retries());
            assertEquals(0L, sender.errors());
        } finally {
            callers.shutdownNow();
        }
    }

    @Test
    void tokenBucketSpacingUnderConcurrentCallsIsNonBlocking() throws Exception {
        TokenBucket bucket = new TokenBucket(2);
        long now = System.nanoTime();

        for (int i = 0; i < 2; i++) {
            assertEquals(0L, bucket.delayNanos(now));
            bucket.take(now);
        }

        int probes = 32;
        ExecutorService pool = Executors.newFixedThreadPool(probes);
        CountDownLatch ready = new CountDownLatch(probes);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Long>> results = new ArrayList<>();
        AtomicLong maxCallNanos = new AtomicLong();

        try {
            for (int i = 0; i < probes; i++) {
                results.add(
                        pool.submit(
                                () -> {
                                    ready.countDown();
                                    go.await();
                                    long callStart = System.nanoTime();
                                    long delay = bucket.delayNanos(System.nanoTime());
                                    long callNanos = System.nanoTime() - callStart;
                                    maxCallNanos.accumulateAndGet(callNanos, Math::max);
                                    return delay;
                                }));
            }

            assertTrue(ready.await(5, TimeUnit.SECONDS), "probes did not start");
            long start = System.nanoTime();
            go.countDown();

            for (Future<Long> result : results) {
                long delay = result.get(5, TimeUnit.SECONDS);
                assertTrue(delay > 0L, "expected a positive spacing delay");
                assertTrue(delay <= 600_000_000L, "spacing delay too large: " + delay);
            }

            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
            assertTrue(
                    elapsedMs < 50L,
                    "concurrent delayNanos calls blocked for " + elapsedMs + " ms");
            assertTrue(
                    maxCallNanos.get() < 50_000_000L,
                    "delayNanos blocked for " + maxCallNanos.get() + " ns");
        } finally {
            pool.shutdownNow();
        }
    }

    private static BotConfig config(
            String rateLimitMode, int rateGlobal, int ratePerChat, int sendCount) {
        return new BotConfig(
                "test",
                "http://127.0.0.1:1",
                "123456:TESTTOKEN",
                "w5",
                0,
                "build/test-metrics.json",
                9090,
                "/webhook",
                "",
                "sync",
                "javalin",
                "h1",
                "none",
                0L,
                "stream",
                rateLimitMode,
                rateGlobal,
                ratePerChat,
                50,
                1,
                1,
                "platform",
                0,
                0,
                0,
                sendCount,
                "async",
                0L,
                0,
                false,
                false,
                false);
    }
}
