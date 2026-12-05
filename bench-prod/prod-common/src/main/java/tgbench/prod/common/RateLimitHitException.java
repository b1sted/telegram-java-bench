package tgbench.prod.common;

/**
 * Typed Bot API 429 signal used by the file/rate-limit scenarios.
 *
 * <p>Unlike {@link RateLimitedException}, this exception is the contract consumed by
 * {@link RateLimitedSender}. Libraries translate their own 429 representation into this type so the
 * retry policy stays identical for every bot implementation.
 */
public final class RateLimitHitException extends Exception {
    private final int retryAfterSec;

    public RateLimitHitException(int retryAfterSec) {
        super("rate limited: retry_after=" + Math.max(1, retryAfterSec));
        this.retryAfterSec = Math.max(1, retryAfterSec);
    }

    public int retryAfterSec() {
        return retryAfterSec;
    }
}
