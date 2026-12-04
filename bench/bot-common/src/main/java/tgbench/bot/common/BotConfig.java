package tgbench.bot.common;

import java.util.Locale;
import java.util.Map;

/**
 * Environment-driven configuration shared by every bot.
 *
 * <p>All values are read once at startup. Unknown scenarios are rejected so a typo cannot silently
 * turn into a different benchmark.
 */
public record BotConfig(
        String botName,
        String mockUrl,
        String token,
        String scenario,
        long dbDelayMs,
        int expected,
        int sendCount,
        String sendMode,
        String mode,
        String metricsOut,
        int threads,
        String executor,
        int pollTimeoutSec,
        int telebofNumThreads,
        int warmup,
        int concurrency,
        int dbPool) {

    public static BotConfig load(String botName) {
        Map<String, String> env = System.getenv();

        // Validate the enumerated settings first so a typo fails fast.
        String scenario = value(env, "SCENARIO", "s1b").toLowerCase(Locale.ROOT);

        if (!scenario.equals("s1a")
                && !scenario.equals("s1b")
                && !scenario.equals("s2")
                && !scenario.equals("s3")) {
            throw new IllegalArgumentException("unknown SCENARIO=" + scenario);
        }

        String sendMode = value(env, "SEND_MODE", "sync").toLowerCase(Locale.ROOT);

        if (!sendMode.equals("sync") && !sendMode.equals("async")) {
            throw new IllegalArgumentException("unknown SEND_MODE=" + sendMode);
        }

        String mode = value(env, "MODE", "naive").toLowerCase(Locale.ROOT);

        if (!mode.equals("naive") && !mode.equals("tuned")) {
            throw new IllegalArgumentException("unknown MODE=" + mode);
        }

        String executor = value(env, "EXECUTOR", "platform").toLowerCase(Locale.ROOT);

        if (!executor.equals("platform") && !executor.equals("virtual")) {
            throw new IllegalArgumentException("unknown EXECUTOR=" + executor);
        }

        // THREADS accepts either a positive integer or the literal "virtual".
        String threadsRaw = value(env, "THREADS", "8").toLowerCase(Locale.ROOT);
        int threads;

        if (threadsRaw.equals("virtual")) {
            threads = 0;
            executor = "virtual";
        } else {
            threads = Integer.parseInt(threadsRaw);

            if (threads <= 0) {
                throw new IllegalArgumentException("THREADS must be positive or virtual");
            }
        }

        // Optional load-shaping limits; zero means "unlimited".
        int warmup = intValue(env, "WARMUP", 0);

        if (warmup < 0) {
            throw new IllegalArgumentException("WARMUP must be >= 0");
        }

        int concurrency = intValue(env, "CONCURRENCY", 0);

        if (concurrency < 0) {
            throw new IllegalArgumentException("CONCURRENCY must be >= 0");
        }

        int dbPool = intValue(env, "DB_POOL", 0);

        if (dbPool < 0) {
            throw new IllegalArgumentException("DB_POOL must be >= 0");
        }

        return new BotConfig(
                botName,
                stripTrailingSlash(value(env, "MOCK_URL", "http://127.0.0.1:8080")),
                value(env, "TOKEN", "123456:TESTTOKEN"),
                scenario,
                longValue(env, "DB_DELAY_MS", 0),
                intValue(env, "EXPECTED", 0),
                intValue(env, "SEND_COUNT", 5000),
                sendMode,
                mode,
                value(env, "METRICS_OUT", "metrics.json"),
                threads,
                executor,
                intValue(env, "POLL_TIMEOUT_SEC", 2),
                intValue(env, "TELEBOF_NUM_THREADS", 2),
                warmup,
                concurrency,
                dbPool);
    }

    public boolean virtualThreads() {
        return executor.equals("virtual");
    }

    /**
     * Telebof 2.3.0 has a library-level Request.Builder race; a tuned mode cannot safely use more
     * than one handler thread, so it is flagged in the metrics instead of being presented as a real
     * tuned configuration.
     */
    public boolean tunedSupported() {
        return !(botName.equals("telebof") && mode.equals("tuned"));
    }

    public String botApiUrl() {
        return mockUrl + "/bot" + token;
    }

    public String controlUrl(String action) {
        return mockUrl + "/_control/" + action;
    }

    public boolean s1a() {
        return scenario.equals("s1a");
    }

    public boolean s3() {
        return scenario.equals("s3");
    }

    /** Text starts with the mock's correlation prefix: {@code u<update_id>:}. */
    public String replyText(long updateId) {
        return "u" + updateId + ": ok";
    }

    private static String value(Map<String, String> env, String key, String fallback) {
        String value = env.get(key);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static int intValue(Map<String, String> env, String key, int fallback) {
        String value = env.get(key);

        if (value == null || value.isBlank()) {
            return fallback;
        }

        return Integer.parseInt(value.trim());
    }

    private static long longValue(Map<String, String> env, String key, long fallback) {
        String value = env.get(key);

        if (value == null || value.isBlank()) {
            return fallback;
        }

        return Long.parseLong(value.trim());
    }

    private static String stripTrailingSlash(String url) {
        int end = url.length();

        while (end > 0 && url.charAt(end - 1) == '/') {
            end--;
        }

        return url.substring(0, end);
    }
}
