package tgbench.prod.common;

import java.net.http.HttpClient;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Environment-driven configuration shared by every production-like webhook bot.
 *
 * <p>The scenarios are {@code w1} through {@code w5}. They share one code path; the scenario name
 * only selects the completion rule and is copied into the metrics. Every knob is validated at
 * startup so a typo cannot silently turn into a different benchmark.
 */
public record BotConfig(
        String botName,
        String mockUrl,
        String token,
        String scenario,
        int expected,
        String metricsOut,
        int webhookPort,
        String webhookPath,
        String webhookSecret,
        String webhookAckMode,
        String webhookEngine,
        String httpProtocol,
        String fileOp,
        long fileSizeBytes,
        String fileMode,
        String rateLimitMode,
        int rateGlobal,
        int ratePerChat,
        int rateChats,
        int threads,
        int webhookThreads,
        String executor,
        int concurrency,
        int maxRequestsPerHost,
        int warmup,
        int sendCount,
        String sendMode,
        long dbDelayMs,
        int dbPool,
        boolean okhttpEventListener,
        boolean webhookStreamParse,
        boolean webhookSkipSecretHeader) {

    public static BotConfig load(String botName) {
        Map<String, String> env = System.getenv();

        String scenario = value(env, "SCENARIO", "w1").toLowerCase(Locale.ROOT);

        if (!scenario.equals("w1")
                && !scenario.equals("w2")
                && !scenario.equals("w3")
                && !scenario.equals("w4")
                && !scenario.equals("w5")) {
            throw new IllegalArgumentException("unknown SCENARIO=" + scenario);
        }

        String ackMode = value(env, "WEBHOOK_ACK_MODE", "sync").toLowerCase(Locale.ROOT);

        if (!ackMode.equals("sync") && !ackMode.equals("async") && !ackMode.equals("reply")) {
            throw new IllegalArgumentException("unknown WEBHOOK_ACK_MODE=" + ackMode);
        }

        String engine = value(env, "WEBHOOK_ENGINE", "javalin").toLowerCase(Locale.ROOT);

        if (!engine.equals("javalin")
                && !engine.equals("tomcat")
                && !engine.equals("tomcat-vt")
                && !engine.equals("netty")) {
            throw new IllegalArgumentException("unknown WEBHOOK_ENGINE=" + engine);
        }

        String httpProtocol = value(env, "HTTP_PROTOCOL", "h1").toLowerCase(Locale.ROOT);

        if (!httpProtocol.equals("h1") && !httpProtocol.equals("h2")) {
            throw new IllegalArgumentException("unknown HTTP_PROTOCOL=" + httpProtocol);
        }

        String fileOp = value(env, "FILE_OP", "none").toLowerCase(Locale.ROOT);

        if (!fileOp.equals("none") && !fileOp.equals("download") && !fileOp.equals("upload")) {
            throw new IllegalArgumentException("unknown FILE_OP=" + fileOp);
        }

        String fileMode = value(env, "FILE_MODE", "stream").toLowerCase(Locale.ROOT);

        if (!fileMode.equals("stream")
                && !fileMode.equals("bytes")
                && !fileMode.equals("stream-api")) {
            throw new IllegalArgumentException("unknown FILE_MODE=" + fileMode);
        }

        String rateLimitMode = value(env, "RATE_LIMIT_MODE", "none").toLowerCase(Locale.ROOT);

        if (!rateLimitMode.equals("none")
                && !rateLimitMode.equals("reactive")
                && !rateLimitMode.equals("proactive")) {
            throw new IllegalArgumentException("unknown RATE_LIMIT_MODE=" + rateLimitMode);
        }

        String sendMode = value(env, "SEND_MODE", "sync").toLowerCase(Locale.ROOT);

        if (!sendMode.equals("sync") && !sendMode.equals("async")) {
            throw new IllegalArgumentException("unknown SEND_MODE=" + sendMode);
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

        // WEBHOOK_THREADS controls the Javalin/Jetty pool independently of the
        // handler executor. "default" leaves Jetty's own pool untouched.
        String webhookThreadsRaw = value(env, "WEBHOOK_THREADS", "").toLowerCase(Locale.ROOT);
        int webhookThreads;

        if (webhookThreadsRaw.isEmpty() || webhookThreadsRaw.equals("same")) {
            webhookThreads = threads;
        } else if (webhookThreadsRaw.equals("default")) {
            webhookThreads = 0;
        } else {
            webhookThreads = Integer.parseInt(webhookThreadsRaw);

            if (webhookThreads <= 0) {
                throw new IllegalArgumentException(
                        "WEBHOOK_THREADS must be positive, same or default");
            }
        }

        int concurrency = intValue(env, "CONCURRENCY", 64);
        if (concurrency < 0) {
            throw new IllegalArgumentException("CONCURRENCY must be >= 0");
        }

        int maxRequestsPerHost = intValue(env, "MAX_REQUESTS_PER_HOST", 0);
        if (maxRequestsPerHost < 0) {
            throw new IllegalArgumentException("MAX_REQUESTS_PER_HOST must be >= 0");
        }

        int warmup = intValue(env, "WARMUP", 0);

        if (warmup < 0) {
            throw new IllegalArgumentException("WARMUP must be >= 0");
        }

        int expected = intValue(env, "EXPECTED", 0);

        if (expected < 0) {
            throw new IllegalArgumentException("EXPECTED must be >= 0");
        }

        int webhookPort = intValue(env, "WEBHOOK_PORT", 9090);

        if (webhookPort <= 0 || webhookPort > 65535) {
            throw new IllegalArgumentException("WEBHOOK_PORT must be in 1..65535");
        }

        String webhookPath = value(env, "WEBHOOK_PATH", "/webhook");

        if (!webhookPath.startsWith("/")) {
            webhookPath = "/" + webhookPath;
        }

        int rateGlobal = intValue(env, "RATE_GLOBAL", 0);

        if (rateGlobal < 0) {
            throw new IllegalArgumentException("RATE_GLOBAL must be >= 0");
        }

        int ratePerChat = intValue(env, "RATE_PER_CHAT", 0);

        if (ratePerChat < 0) {
            throw new IllegalArgumentException("RATE_PER_CHAT must be >= 0");
        }

        int rateChats = intValue(env, "RATE_CHATS", 50);

        if (rateChats <= 0) {
            throw new IllegalArgumentException("RATE_CHATS must be > 0");
        }

        long fileSizeBytes = longValue(env, "FILE_SIZE_BYTES", 1_048_576L);

        if (fileSizeBytes < 0) {
            throw new IllegalArgumentException("FILE_SIZE_BYTES must be >= 0");
        }

        return new BotConfig(
                botName,
                stripTrailingSlash(value(env, "MOCK_URL", "http://127.0.0.1:8080")),
                value(env, "TOKEN", "123456:TESTTOKEN"),
                scenario,
                expected,
                value(env, "METRICS_OUT", "metrics.json"),
                webhookPort,
                webhookPath,
                value(env, "WEBHOOK_SECRET", ""),
                ackMode,
                engine,
                httpProtocol,
                fileOp,
                fileSizeBytes,
                fileMode,
                rateLimitMode,
                rateGlobal,
                ratePerChat,
                rateChats,
                threads,
                webhookThreads,
                executor,
                concurrency,
                maxRequestsPerHost,
                warmup,
                intValue(env, "SEND_COUNT", 0),
                sendMode,
                longValue(env, "DB_DELAY_MS", 0),
                intValue(env, "DB_POOL", 0),
                booleanValue(env, "OKHTTP_EVENT_LISTENER", false),
                booleanValue(env, "WEBHOOK_STREAM_PARSE", false),
                booleanValue(env, "WEBHOOK_SKIP_SECRET_HEADER", false));
    }

    public boolean virtualThreads() {
        return executor.equals("virtual");
    }

    public boolean isW1() {
        return scenario.equals("w1");
    }

    public boolean webhookAsync() {
        return webhookAckMode.equals("async");
    }

    public boolean webhookReply() {
        return webhookAckMode.equals("reply");
    }

    public boolean proactiveRateLimit() {
        return rateLimitMode.equals("proactive");
    }

    public boolean reactiveRateLimit() {
        return rateLimitMode.equals("reactive");
    }

    public boolean fileDownload() {
        return fileOp.equals("download");
    }

    public boolean fileUpload() {
        return fileOp.equals("upload");
    }

    public boolean streamFiles() {
        return fileMode.equals("stream");
    }

    /** Download through the library's getFileStream(File) API. */
    public boolean streamApiFiles() {
        return fileMode.equals("stream-api");
    }

    public String botApiUrl() {
        return mockUrl + "/bot" + token;
    }

    public String controlUrl(String action) {
        return mockUrl + "/_control/" + action;
    }

    public HttpClient.Version httpClientVersion() {
        return httpProtocol.equals("h2") ? HttpClient.Version.HTTP_2 : HttpClient.Version.HTTP_1_1;
    }

    public ExecutorService newHandlerExecutor() {
        if (virtualThreads()) {
            return Executors.newVirtualThreadPerTaskExecutor();
        }

        return Executors.newFixedThreadPool(
                threads, Thread.ofPlatform().name("webhook-handler-", 0).factory());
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

    private static boolean booleanValue(Map<String, String> env, String key, boolean fallback) {
        String value = env.get(key);

        if (value == null || value.isBlank()) {
            return fallback;
        }

        return Boolean.parseBoolean(value.trim());
    }

    private static String stripTrailingSlash(String url) {
        int end = url.length();

        while (end > 0 && url.charAt(end - 1) == '/') {
            end--;
        }

        return url.substring(0, end);
    }
}
