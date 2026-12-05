package tgbench.prod.common;

/**
 * Thread-safe token bucket used by the proactive rate-limit mode.
 *
 * <p>The bucket refills continuously at {@code ratePerSec} and starts full. Its capacity is one
 * second worth of tokens (at least one), which keeps short bursts possible without letting a long
 * idle period turn into an unbounded burst. {@link #delayNanos(long)} and {@link #take(long)} are
 * separate so a caller can reserve a global and a per-chat token atomically under one outer lock.
 */
public final class TokenBucket {
    private final double ratePerSec;
    private final double capacity;
    private double tokens;
    private long lastRefillNs;

    public TokenBucket(int ratePerSec) {
        this.ratePerSec = Math.max(1, ratePerSec);
        this.capacity = Math.max(1.0, this.ratePerSec);
        this.tokens = capacity;
        this.lastRefillNs = System.nanoTime();
    }

    /** Returns 0 when a token is available, otherwise the wait until the next token. */
    public synchronized long delayNanos(long nowNs) {
        refill(nowNs);

        if (tokens >= 1.0) {
            return 0L;
        }

        return (long) Math.ceil((1.0 - tokens) * 1_000_000_000.0 / ratePerSec);
    }

    /** Consumes one token. The caller must have observed a zero delay first. */
    public synchronized void take(long nowNs) {
        refill(nowNs);

        if (tokens < 1.0) {
            throw new IllegalStateException("token bucket exhausted");
        }

        tokens -= 1.0;
    }

    /** Convenience blocking acquire for a single bucket. */
    public void acquire() throws InterruptedException {
        while (true) {
            long now = System.nanoTime();
            long delay = delayNanos(now);

            if (delay == 0L) {
                take(now);
                return;
            }

            sleepNanos(delay);
        }
    }

    private void refill(long nowNs) {
        long elapsed = nowNs - lastRefillNs;

        if (elapsed > 0L) {
            tokens = Math.min(capacity, tokens + elapsed / 1_000_000_000.0 * ratePerSec);
            lastRefillNs = nowNs;
        }
    }

    static void sleepNanos(long nanos) throws InterruptedException {
        if (nanos <= 0L) {
            return;
        }

        long millis = nanos / 1_000_000L;
        int rest = (int) (nanos % 1_000_000L);
        Thread.sleep(millis, rest);
    }
}
