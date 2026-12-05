package tgbench.prod.common;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reactive retry helper for {@code RATE_LIMIT_MODE=reactive}.
 *
 * <p>The library exceptions differ, so the delay is extracted from the exception message (the mock
 * returns {@code retry_after} in the JSON body) or from {@link RateLimitedException}.
 */
public final class RetrySupport {
    private static final int MAX_RETRIES = 5;
    private static final Pattern RETRY_AFTER =
            Pattern.compile("(?i)(?:retry_after|retry after)[^0-9]{0,8}(\\d+)");

    private RetrySupport() {}

    public static SendFunction wrap(
            BotConfig config, BotLifecycle lifecycle, SendFunction raw) {
        return (chatId, text) -> {
            int attempts = 0;

            while (true) {
                try {
                    raw.send(chatId, text);
                    return;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw e;
                } catch (Exception e) {
                    boolean rateLimited = isRateLimit(e);

                    if (rateLimited) {
                        lifecycle.recordRateLimited();
                    }

                    int retryAfter = retryAfterSeconds(e);

                    if (!config.reactiveRateLimit()
                            || retryAfter <= 0
                            || attempts >= MAX_RETRIES) {
                        throw e;
                    }

                    lifecycle.recordRetry();
                    Thread.sleep(retryAfter * 1_000L);
                    attempts++;
                }
            }
        };
    }

    public static int retryAfterSeconds(Throwable error) {
        Throwable current = error;

        while (current != null) {
            if (current instanceof RateLimitedException limited) {
                return limited.retryAfterSeconds();
            }

            String message = current.getMessage();

            if (message != null) {
                Matcher matcher = RETRY_AFTER.matcher(message);

                if (matcher.find()) {
                    try {
                        return Math.max(1, Integer.parseInt(matcher.group(1)));
                    } catch (NumberFormatException ignored) {
                        // fall through to the cause
                    }
                }
            }

            current = current.getCause();
        }

        return 0;
    }

    public static boolean isRateLimit(Throwable error) {
        return retryAfterSeconds(error) > 0;
    }
}
