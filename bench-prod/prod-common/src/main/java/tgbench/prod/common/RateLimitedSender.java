package tgbench.prod.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

/**
 * Shared w5 send policy on top of a library-specific {@link SendFunction}.
 *
 * <ul>
 *   <li>{@code none}: send directly and only count 429s and errors.
 *   <li>{@code reactive}: on {@link RateLimitHitException} sleep for {@code retry_after + 50 ms}
 *       and retry, up to ten attempts. {@link Thread#sleep} is safe on both platform and virtual
 *       threads.
 *   <li>{@code proactive}: acquire global and per-chat token buckets before every attempt and, on
 *       a rare 429, schedule the retry on a {@link ScheduledExecutorService} instead of sleeping
 *       the caller. The synchronous {@link #send} waits for that deferred attempt so callers keep
 *       the normal {@link SendFunction} contract; the retry itself never occupies a worker with
 *       {@code Thread.sleep}.
 * </ul>
 *
 * <p>The sender owns the 429/retry/error counters. Callers should not count the same failure again;
 * the w5 runner uses {@link #errors()} when it needs the final error total.
 */
public final class RateLimitedSender implements SendFunction, AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(RateLimitedSender.class);
    private static final int MAX_ATTEMPTS = 10;
    private static final long RETRY_MARGIN_MS = 50L;

    private final BotConfig config;
    private final BotLifecycle lifecycle;
    private final SendFunction delegate;
    private final LongAdder errors = new LongAdder();
    private final LongAdder rateLimited = new LongAdder();
    private final LongAdder retries = new LongAdder();
    private final Object bucketLock = new Object();
    private final TokenBucket globalBucket;
    private final int chatRate;
    private final Map<Long, TokenBucket> chatBuckets = new ConcurrentHashMap<>();
    private final ScheduledExecutorService retryScheduler;

    public RateLimitedSender(BotConfig config, BotLifecycle lifecycle, SendFunction delegate) {
        this.config = config;
        this.lifecycle = lifecycle;
        this.delegate = delegate;

        if (config.proactiveRateLimit()) {
            this.globalBucket =
                    config.rateGlobal() > 0 ? new TokenBucket(config.rateGlobal()) : null;
            this.chatRate = config.ratePerChat();
            this.retryScheduler =
                    Executors.newSingleThreadScheduledExecutor(
                            runnable -> {
                                Thread thread =
                                        new Thread(runnable, "rate-limit-retry");
                                thread.setDaemon(true);
                                return thread;
                            });
        } else {
            this.globalBucket = null;
            this.chatRate = 0;
            this.retryScheduler = null;
        }
    }

    @Override
    public void send(long chatId, String text) throws Exception {
        if (config.proactiveRateLimit()) {
            sendProactive(chatId, text);
            return;
        }

        if (config.reactiveRateLimit()) {
            sendReactive(chatId, text);
            return;
        }

        sendDirect(chatId, text);
    }

    private void sendDirect(long chatId, String text) throws Exception {
        try {
            delegate.send(chatId, text);
        } catch (RateLimitHitException e) {
            recordRateLimit();
            fail(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail(e);
        } catch (Exception e) {
            fail(e);
        }
    }

    private void sendReactive(long chatId, String text) throws Exception {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            try {
                delegate.send(chatId, text);
                return;
            } catch (RateLimitHitException e) {
                recordRateLimit();

                if (attempt == MAX_ATTEMPTS - 1) {
                    fail(e);
                }

                recordRetry();

                try {
                    Thread.sleep(e.retryAfterSec() * 1_000L + RETRY_MARGIN_MS);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    fail(interrupted);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                fail(e);
            } catch (Exception e) {
                fail(e);
            }
        }

        throw new IllegalStateException("reactive retry loop exited unexpectedly");
    }

    private void sendProactive(long chatId, String text) throws Exception {
        CompletableFuture<Void> deferred = new CompletableFuture<>();
        acquireProactive(chatId);

        try {
            delegate.send(chatId, text);
            return;
        } catch (RateLimitHitException e) {
            recordRateLimit();
            recordRetry();
            scheduleRetry(chatId, text, 1, deferred, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail(e);
        } catch (Exception e) {
            fail(e);
        }

        awaitDeferred(deferred);
    }

    private void scheduleRetry(
            long chatId,
            String text,
            int retryNumber,
            CompletableFuture<Void> deferred,
            RateLimitHitException last) {
        long delayMs = last.retryAfterSec() * 1_000L + RETRY_MARGIN_MS;

        try {
            retryScheduler.schedule(
                    () -> {
                        try {
                            acquireProactive(chatId);
                            delegate.send(chatId, text);
                            deferred.complete(null);
                        } catch (RateLimitHitException e) {
                            recordRateLimit();

                            if (retryNumber >= MAX_ATTEMPTS - 1) {
                                deferred.completeExceptionally(e);
                                return;
                            }

                            recordRetry();
                            scheduleRetry(chatId, text, retryNumber + 1, deferred, e);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            deferred.completeExceptionally(e);
                        } catch (Throwable t) {
                            deferred.completeExceptionally(t);
                        }
                    },
                    delayMs,
                    TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            deferred.completeExceptionally(e);
        }
    }

    private void awaitDeferred(CompletableFuture<Void> deferred) throws Exception {
        try {
            deferred.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail(e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();

            if (cause instanceof Exception exception) {
                fail(exception);
            }

            if (cause instanceof Error error) {
                fail(error);
            }

            fail(cause == null ? e : cause);
        }
    }

    private void acquireProactive(long chatId) throws InterruptedException {
        if (globalBucket == null && chatRate <= 0) {
            return;
        }

        TokenBucket perChat = chatRate <= 0 ? null : chatBucket(chatId);

        while (true) {
            long waitNanos;

            synchronized (bucketLock) {
                long now = System.nanoTime();
                long globalWait = globalBucket == null ? 0L : globalBucket.delayNanos(now);
                long chatWait = perChat == null ? 0L : perChat.delayNanos(now);

                if (globalWait == 0L && chatWait == 0L) {
                    if (globalBucket != null) {
                        globalBucket.take(now);
                    }

                    if (perChat != null) {
                        perChat.take(now);
                    }

                    return;
                }

                waitNanos = Math.max(globalWait, chatWait);
            }

            TokenBucket.sleepNanos(waitNanos);
        }
    }

    private TokenBucket chatBucket(long chatId) {
        return chatBuckets.computeIfAbsent(chatId, ignored -> new TokenBucket(chatRate));
    }

    private void recordRateLimit() {
        rateLimited.increment();
        lifecycle.recordRateLimited();
    }

    private void recordRetry() {
        retries.increment();
        lifecycle.recordRetry();
    }

    private void fail(Throwable error) throws Exception {
        errors.increment();
        log.warn("rate-limited send failed: {}", error.toString());

        if (error instanceof Exception exception) {
            throw exception;
        }

        if (error instanceof Error fatal) {
            throw fatal;
        }

        throw new IllegalStateException(error);
    }

    public long errors() {
        return errors.sum();
    }

    public long rateLimitedHits() {
        return rateLimited.sum();
    }

    public long retries() {
        return retries.sum();
    }

    @Override
    public void close() {
        if (retryScheduler != null) {
            retryScheduler.shutdownNow();
        }
    }
}
