package tgbench.prod.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/** w5 outbound workload: {@code SEND_COUNT} messages spread over chats {@code 1 + (i % rateChats)}. */
public final class RateLimitWorkload {
    private static final Logger log = LoggerFactory.getLogger(RateLimitWorkload.class);
    private static final long WAIT_SECONDS = 300L;

    private RateLimitWorkload() {}

    public static void run(BotConfig config, BotLifecycle lifecycle, RateLimitedSender sender) {
        run(config, lifecycle, sender, null);
    }

    /**
     * Runs the w5 workload in the execution mode selected by {@code SEND_MODE}.
     *
     * <p>{@code sync} on one platform thread keeps the historical sequential loop. {@code sync}
     * on a pool (or virtual threads) submits one blocking task per message, which is exactly what
     * exposes worker starvation for reactive retries. {@code async} submits through the pool only
     * to obtain a {@link CompletableFuture}; the worker is released immediately.
     */
    public static void run(
            BotConfig config,
            BotLifecycle lifecycle,
            RateLimitedSender sender,
            AsyncSubmitter rawAsync) {
        int total = config.sendCount() > 0 ? config.sendCount() : config.expected();

        if (total <= 0) {
            throw new IllegalArgumentException("w5 needs SEND_COUNT or EXPECTED > 0");
        }

        if (config.sendMode().equals("async")) {
            if (rawAsync == null) {
                throw new IllegalArgumentException("SEND_MODE=async needs an AsyncSubmitter");
            }

            runAsync(config, lifecycle, sender, rawAsync, total);
            return;
        }

        if (config.threads() == 1 && !config.virtualThreads()) {
            runSyncSingleThread(config, lifecycle, sender, total);
            return;
        }

        runSyncPool(config, lifecycle, sender, total);
    }

    private static void runSyncSingleThread(
            BotConfig config, BotLifecycle lifecycle, RateLimitedSender sender, int total) {
        int ok = 0;
        int errors = 0;

        for (int i = 0; i < total; i++) {
            lifecycle.onEventStart();
            long chatId = chatId(config, i);

            try {
                sender.send(chatId, "w5-" + i);
                ok++;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                errors++;
                log.warn("w5 send {} interrupted", i);
            } catch (Throwable e) {
                errors++;
                log.warn("w5 send {} failed: {}", i, e.toString());
            }
        }

        lifecycle.finish(ok, errors, "w5-send");
    }

    private static void runSyncPool(
            BotConfig config, BotLifecycle lifecycle, RateLimitedSender sender, int total) {
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        CountDownLatch done = new CountDownLatch(total);
        ExecutorService executor = config.newHandlerExecutor();
        boolean complete = false;

        try {
            for (int i = 0; i < total; i++) {
                lifecycle.onEventStart();
                final int index = i;
                final long chatId = chatId(config, i);
                final String text = "w5-" + i;

                try {
                    executor.execute(
                            () -> {
                                try {
                                    sender.send(chatId, text);
                                    ok.incrementAndGet();
                                } catch (InterruptedException e) {
                                    Thread.currentThread().interrupt();
                                    errors.incrementAndGet();
                                    log.warn("w5 send {} interrupted", index);
                                } catch (Throwable e) {
                                    errors.incrementAndGet();
                                    log.warn("w5 send {} failed: {}", index, e.toString());
                                } finally {
                                    done.countDown();
                                }
                            });
                } catch (RejectedExecutionException e) {
                    errors.incrementAndGet();
                    done.countDown();
                }
            }

            complete = done.await(WAIT_SECONDS, TimeUnit.SECONDS);

            if (!complete) {
                log.warn("w5 sync pool did not complete: remaining={}", done.getCount());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("w5 sync pool interrupted");
        } finally {
            executor.shutdown();
        }

        lifecycle.finish(
                ok.get(), errors.get(), complete ? "w5-send" : "w5-timeout");
    }

    private static void runAsync(
            BotConfig config,
            BotLifecycle lifecycle,
            RateLimitedSender sender,
            AsyncSubmitter rawAsync,
            int total) {
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        CountDownLatch submitted = new CountDownLatch(total);
        List<CompletableFuture<Void>> futures =
                Collections.synchronizedList(new ArrayList<>(total));
        ExecutorService executor = config.newHandlerExecutor();
        boolean complete = false;

        try {
            for (int i = 0; i < total; i++) {
                lifecycle.onEventStart();
                final int index = i;
                final long chatId = chatId(config, i);
                final String text = "w5-" + i;

                try {
                    executor.execute(
                            () -> {
                                try {
                                    CompletableFuture<Void> future =
                                            sender.sendAsync(chatId, text, rawAsync);
                                    futures.add(
                                            future.whenComplete(
                                                    (ignored, error) -> {
                                                        if (error == null) {
                                                            ok.incrementAndGet();
                                                        } else {
                                                            errors.incrementAndGet();
                                                            log.warn(
                                                                    "w5 send {} failed: {}",
                                                                    index,
                                                                    error.toString());
                                                        }
                                                    }));
                                } catch (Throwable e) {
                                    errors.incrementAndGet();
                                    log.warn("w5 submit {} failed: {}", index, e.toString());
                                } finally {
                                    submitted.countDown();
                                }
                            });
                } catch (RejectedExecutionException e) {
                    errors.incrementAndGet();
                    submitted.countDown();
                }
            }

            if (!submitted.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
                log.warn("w5 async submissions did not finish: remaining={}", submitted.getCount());
            }

            CompletableFuture<?>[] pending;

            synchronized (futures) {
                pending = futures.toArray(new CompletableFuture<?>[0]);
            }

            try {
                CompletableFuture.allOf(pending).get(WAIT_SECONDS, TimeUnit.SECONDS);
                complete = true;
            } catch (ExecutionException e) {
                // Every tracked future is done; the failure was already counted above.
                complete = true;
            } catch (TimeoutException e) {
                log.warn("w5 async sends did not complete within {}s", WAIT_SECONDS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("w5 async workload interrupted");
        } finally {
            executor.shutdown();
        }

        lifecycle.finish(
                ok.get(), errors.get(), complete ? "w5-send" : "w5-timeout");
    }

    private static long chatId(BotConfig config, int index) {
        return 1L + (index % config.rateChats());
    }
}
