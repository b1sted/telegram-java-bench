package tgbench.prod.common;

/** Signals a Bot API 429 response together with the server-provided retry delay. */
public final class RateLimitedException extends Exception {
    private final int retryAfterSeconds;

    public RateLimitedException(int retryAfterSeconds) {
        super("rate limited: retry_after=" + Math.max(1, retryAfterSeconds));
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public int retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
