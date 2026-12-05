package tgbench.prod.mock;

import java.util.HashMap;
import java.util.Map;

/**
 * Stateful token-bucket rate limiter for the production-like mock.
 *
 * <p>It uses {@link System#nanoTime()} only and never sleeps. The global bucket and per-chat
 * buckets are checked under one short lock so that a request can be rejected without touching the
 * event loop.
 */
public final class RateLimiter {

    private static final class Bucket {
        private double tokens;
        private long lastRefillNs;

        private Bucket(double tokens, long nowNs) {
            this.tokens = tokens;
            this.lastRefillNs = nowNs;
        }

        private void refill(double ratePerSec, double capacity, long nowNs) {
            double elapsedSec = (nowNs - lastRefillNs) / 1_000_000_000.0;

            if (elapsedSec > 0) {
                tokens = Math.min(capacity, tokens + elapsedSec * ratePerSec);
                lastRefillNs = nowNs;
            }
        }

        private boolean canTake(double ratePerSec, double capacity, long nowNs) {
            refill(ratePerSec, capacity, nowNs);
            return tokens >= 1.0;
        }

        private void take(double ratePerSec, double capacity, long nowNs) {
            refill(ratePerSec, capacity, nowNs);
            tokens -= 1.0;
        }
    }

    private final Object lock = new Object();
    private final Map<Long, Bucket> chatBuckets = new HashMap<>();

    private int globalPerSec;
    private int chatPerSec;
    private int burst;
    private int retryAfterSec;

    private Bucket globalBucket;

    /** Replaces the active configuration and clears all buckets. */
    public void configure(Scenario scenario) {
        synchronized (lock) {
            globalPerSec = scenario.rateLimitGlobalPerSec();
            chatPerSec = scenario.rateLimitPerChatPerSec();
            burst = scenario.rateLimitBurst();
            retryAfterSec = scenario.retryAfterSec();
            chatBuckets.clear();

            long now = System.nanoTime();
            globalBucket = globalPerSec > 0 ? new Bucket(capacity(globalPerSec), now) : null;
        }
    }

    /**
     * Tries to consume one token for the request.
     *
     * @return {@code 0} when the request is allowed, otherwise the configured retry-after value
     */
    public int acquire(long chatId) {
        synchronized (lock) {
            if (globalPerSec <= 0 && chatPerSec <= 0) {
                return 0;
            }

            long now = System.nanoTime();
            Bucket chatBucket = null;

            if (chatPerSec > 0) {
                chatBucket = chatBuckets.computeIfAbsent(chatId, id -> new Bucket(capacity(chatPerSec), now));
            }

            if (globalBucket != null
                    && !globalBucket.canTake(globalPerSec, capacity(globalPerSec), now)) {
                return retryAfterSec;
            }

            if (chatBucket != null && !chatBucket.canTake(chatPerSec, capacity(chatPerSec), now)) {
                return retryAfterSec;
            }

            if (globalBucket != null) {
                globalBucket.take(globalPerSec, capacity(globalPerSec), now);
            }

            if (chatBucket != null) {
                chatBucket.take(chatPerSec, capacity(chatPerSec), now);
            }

            return 0;
        }
    }

    private double capacity(int perSec) {
        return burst > 0 ? burst : Math.max(1, perSec);
    }
}
