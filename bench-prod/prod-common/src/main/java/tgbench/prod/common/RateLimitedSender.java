package tgbench.prod.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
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
 * <p>{@link #sendAsync} is the fully non-blocking path: the caller only enqueues the request and
 * returns a {@link CompletableFuture}. Proactive pacing is implemented with one timer per queue
 * head, so concurrent submitters cannot form a thundering herd and no scheduler task ever sleeps,
 * calls {@code get()} or {@code join()}.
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
    private final ArrayDeque<PendingAcquire> waitQueue = new ArrayDeque<>();
    private boolean pacingScheduled;

    public RateLimitedSender(BotConfig config, BotLifecycle lifecycle, SendFunction delegate) {
        this.config = config;
        this.lifecycle = lifecycle;
        this.delegate = delegate;

        boolean needsScheduler =
                config.proactiveRateLimit()
                        || config.reactiveRateLimit()
                        || config.sendMode().equals("async");

        if (needsScheduler) {
            this.retryScheduler =
                    Executors.newSingleThreadScheduledExecutor(
                            runnable -> {
                                Thread thread =
                                        new Thread(runnable, "rate-limit-retry");
                                thread.setDaemon(true);
                                return thread;
                            });
        } else {
            this.retryScheduler = null;
        }

        if (config.proactiveRateLimit()) {
            this.globalBucket =
                    config.rateGlobal() > 0 ? new TokenBucket(config.rateGlobal()) : null;
            this.chatRate = config.ratePerChat();
        } else {
            this.globalBucket = null;
            this.chatRate = 0;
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

    /**
     * Non-blocking counterpart of {@link #send}. The returned future completes when the library
     * reports success or when the retry policy gives up.
     */
    public CompletableFuture<Void> sendAsync(
            long chatId, String text, AsyncSubmitter asyncDelegate) {
        CompletableFuture<Void> result = new CompletableFuture<>();

        if (asyncDelegate == null) {
            result.completeExceptionally(new IllegalArgumentException("asyncDelegate is required"));
            return result;
        }

        if (config.proactiveRateLimit()) {
            acquireProactiveAsync(
                    chatId,
                    () -> submitAsync(chatId, text, asyncDelegate, result, true, 1));
        } else {
            submitAsync(chatId, text, asyncDelegate, result, false, 1);
        }

        return result;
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
                    () ->
                            acquireProactiveAsync(
                                    chatId,
                                    () -> attemptDeferred(
                                            chatId, text, retryNumber, deferred)),
                    delayMs,
                    TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            deferred.completeExceptionally(e);
        }
    }

    private void attemptDeferred(
            long chatId, String text, int retryNumber, CompletableFuture<Void> deferred) {
        try {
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
    }

    private void submitAsync(
            long chatId,
            String text,
            AsyncSubmitter asyncDelegate,
            CompletableFuture<Void> result,
            boolean proactive,
            int attempt) {
        if (result.isDone()) {
            return;
        }

        try {
            asyncDelegate.submit(
                    chatId,
                    text,
                    () -> result.complete(null),
                    error ->
                            onAsyncFailure(
                                    chatId,
                                    text,
                                    asyncDelegate,
                                    result,
                                    proactive,
                                    attempt,
                                    error));
        } catch (Throwable t) {
            onAsyncFailure(chatId, text, asyncDelegate, result, proactive, attempt, t);
        }
    }

    private void onAsyncFailure(
            long chatId,
            String text,
            AsyncSubmitter asyncDelegate,
            CompletableFuture<Void> result,
            boolean proactive,
            int attempt,
            Throwable error) {
        if (result.isDone()) {
            return;
        }

        if (error instanceof RateLimitHitException rateLimit) {
            recordRateLimit();

            if ((config.proactiveRateLimit() || config.reactiveRateLimit())
                    && attempt < MAX_ATTEMPTS) {
                recordRetry();
                scheduleAsyncRetry(
                        chatId,
                        text,
                        asyncDelegate,
                        result,
                        proactive,
                        attempt + 1,
                        rateLimit.retryAfterSec() * 1_000L + RETRY_MARGIN_MS);
                return;
            }

            failAsync(result, rateLimit);
            return;
        }

        failAsync(result, error);
    }

    private void scheduleAsyncRetry(
            long chatId,
            String text,
            AsyncSubmitter asyncDelegate,
            CompletableFuture<Void> result,
            boolean proactive,
            int attempt,
            long delayMs) {
        try {
            retryScheduler.schedule(
                    () -> {
                        if (proactive) {
                            acquireProactiveAsync(
                                    chatId,
                                    () ->
                                            submitAsync(
                                                    chatId,
                                                    text,
                                                    asyncDelegate,
                                                    result,
                                                    true,
                                                    attempt));
                        } else {
                            submitAsync(
                                    chatId, text, asyncDelegate, result, false, attempt);
                        }
                    },
                    delayMs,
                    TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException e) {
            failAsync(result, e);
        }
    }

    private void failAsync(CompletableFuture<Void> result, Throwable error) {
        if (result.completeExceptionally(error)) {
            errors.increment();
            log.warn("rate-limited send failed: {}", error.toString());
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

    /**
     * Enqueues one waiter and guarantees that a single timer is armed for the queue head. The timer
     * task issues one token and re-arms only for the next waiter, so a burst of submissions is
     * paced without a thundering herd.
     */
    private void acquireProactiveAsync(long chatId, Runnable onAcquired) {
        if (globalBucket == null && chatRate <= 0) {
            onAcquired.run();
            return;
        }

        synchronized (bucketLock) {
            waitQueue.addLast(new PendingAcquire(chatId, onAcquired));

            if (!pacingScheduled) {
                pacingScheduled = true;
                schedulePacingLocked(nextWaitNanosLocked());
            }
        }
    }

    private void pump() {
        PendingAcquire ready = null;

        synchronized (bucketLock) {
            PendingAcquire head = waitQueue.peekFirst();

            if (head == null) {
                pacingScheduled = false;
                return;
            }

            long now = System.nanoTime();
            TokenBucket perChat = chatRate <= 0 ? null : chatBucket(head.chatId);
            long globalWait = globalBucket == null ? 0L : globalBucket.delayNanos(now);
            long chatWait = perChat == null ? 0L : perChat.delayNanos(now);
            long wait = Math.max(globalWait, chatWait);

            if (wait <= 0L) {
                waitQueue.pollFirst();

                if (globalBucket != null) {
                    globalBucket.take(now);
                }

                if (perChat != null) {
                    perChat.take(now);
                }

                ready = head;

                if (waitQueue.isEmpty()) {
                    pacingScheduled = false;
                } else {
                    schedulePacingLocked(nextWaitNanosLocked());
                }
            } else {
                schedulePacingLocked(wait);
            }
        }

        if (ready != null) {
            try {
                ready.onAcquired.run();
            } catch (Throwable t) {
                log.warn("proactive acquire callback failed: {}", t.toString());
            }
        }
    }

    private long nextWaitNanosLocked() {
        PendingAcquire head = waitQueue.peekFirst();

        if (head == null) {
            return 0L;
        }

        long now = System.nanoTime();
        TokenBucket perChat = chatRate <= 0 ? null : chatBucket(head.chatId);
        long globalWait = globalBucket == null ? 0L : globalBucket.delayNanos(now);
        long chatWait = perChat == null ? 0L : perChat.delayNanos(now);
        return Math.max(globalWait, chatWait);
    }

    private void schedulePacingLocked(long delayNanos) {
        try {
            retryScheduler.schedule(
                    this::pump, Math.max(0L, delayNanos), TimeUnit.NANOSECONDS);
        } catch (RejectedExecutionException e) {
            pacingScheduled = false;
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

    private record PendingAcquire(long chatId, Runnable onAcquired) {}
}
