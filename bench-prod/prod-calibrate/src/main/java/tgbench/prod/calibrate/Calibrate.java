package tgbench.prod.calibrate;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.HdrHistogram.Histogram;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Standalone load generator for calibrating prod-mock.
 *
 * <p>Modes: {@code sendMessage}, {@code getUpdates} and {@code webhook}. In webhook mode the
 * calibrator runs a dummy target that always answers {@code 200 OK} and lets the mock push the
 * corpus to it.
 */
public final class Calibrate {

    private static final Pattern EVENT_LOOPS = Pattern.compile("\"event_loops\"\\s*:\\s*(\\d+)");
    private static final Pattern TRANSPORT = Pattern.compile("\"transport\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern WEBHOOK_SENT = Pattern.compile("\"webhook_sent\"\\s*:\\s*(\\d+)");
    private static final Pattern WEBHOOK_ACK =
            Pattern.compile("\"webhook_ack_ok\"\\s*:\\s*(\\d+)");
    private static final Pattern WEBHOOK_NON_200 =
            Pattern.compile("\"webhook_non_200\"\\s*:\\s*(\\d+)");
    private static final Pattern WEBHOOK_ERRORS =
            Pattern.compile("\"webhook_errors\"\\s*:\\s*(\\d+)");
    private static final Pattern ACK_P50 =
            Pattern.compile("\"ack_latency_ms\"\\s*:\\s*\\{\\s*\"p50\"\\s*:\\s*([0-9.]+)");
    private static final Pattern ACK_P99 =
            Pattern.compile(
                    "\"ack_latency_ms\"\\s*:\\s*\\{\\s*\"p50\"\\s*:\\s*[0-9.]+\\s*,"
                            + "\\s*\"p90\"\\s*:\\s*[0-9.]+\\s*,"
                            + "\\s*\"p95\"\\s*:\\s*[0-9.]+\\s*,"
                            + "\\s*\"p99\"\\s*:\\s*([0-9.]+)");

    private Calibrate() {}

    public static void main(String[] args) throws Exception {
        String url = "http://127.0.0.1:8080";
        String mode = "sendMessage";
        int connections = 64;
        int durationSec = 10;
        int warmupSec = 2;
        long mockPid = 0;
        int scenarioUpdates = 50_000;
        String token = "123456:TESTTOKEN";
        int webhookTargetRps = 0;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            String key;
            String value;
            int eq = arg.indexOf('=');

            if (arg.startsWith("--") && eq > 0) {
                key = arg.substring(2, eq);
                value = arg.substring(eq + 1);
            } else if (arg.startsWith("--") && i + 1 < args.length) {
                key = arg.substring(2);
                value = args[++i];
            } else {
                throw new IllegalArgumentException("Unknown argument: " + arg);
            }

            switch (key) {
                case "url" -> url = value;
                case "mode" -> mode = value;
                case "connections" -> connections = Integer.parseInt(value);
                case "duration" -> durationSec = Integer.parseInt(value);
                case "warmup" -> warmupSec = Integer.parseInt(value);
                case "mock-pid" -> mockPid = Long.parseLong(value);
                case "scenario-updates" -> scenarioUpdates = Integer.parseInt(value);
                case "token" -> token = value;
                case "webhook-target-rps" -> webhookTargetRps = Integer.parseInt(value);
                default -> throw new IllegalArgumentException("Unknown option: --" + key);
            }
        }

        if (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }

        if (!mode.equals("sendMessage")
                && !mode.equals("getUpdates")
                && !mode.equals("webhook")) {
            throw new IllegalArgumentException("mode must be sendMessage, getUpdates or webhook");
        }

        HttpClient control = controlClient(url);

        if (mode.equals("webhook")) {
            runWebhook(
                    url,
                    control,
                    token,
                    scenarioUpdates,
                    connections,
                    webhookTargetRps,
                    durationSec);
            return;
        }

        runHttpMode(
                url,
                control,
                mode,
                token,
                scenarioUpdates,
                connections,
                warmupSec,
                durationSec,
                mockPid);
    }

    private static void runWebhook(
            String url,
            HttpClient control,
            String token,
            int scenarioUpdates,
            int concurrency,
            int targetRps,
            int durationSec)
            throws Exception {
        try (DummyTarget target = new DummyTarget()) {
            String scenario =
                    "{\"name\":\"w4\",\"updates\":"
                            + scenarioUpdates
                            + ",\"mode\":\"webhook\",\"webhookUrl\":"
                            + quote(target.url())
                            + ",\"secretToken\":\"calibrate-secret\","
                            + "\"webhookConcurrency\":"
                            + concurrency
                            + ",\"webhookTargetRps\":"
                            + targetRps
                            + ",\"holdMaxSeconds\":1}";
            post(control, url + "/_control/scenario", scenario);

            long started = System.nanoTime();
            long deadline = started + TimeUnit.SECONDS.toNanos(Math.max(1, durationSec));
            String stats = get(control, url + "/_control/stats");

            while (System.nanoTime() < deadline) {
                long ack = longMatch(WEBHOOK_ACK, stats);

                if (ack >= scenarioUpdates) {
                    break;
                }

                Thread.sleep(200);
                stats = get(control, url + "/_control/stats");
            }

            double elapsed = (System.nanoTime() - started) / 1_000_000_000.0;
            long sent = longMatch(WEBHOOK_SENT, stats);
            long ack = longMatch(WEBHOOK_ACK, stats);
            long non200 = longMatch(WEBHOOK_NON_200, stats);
            long errors = longMatch(WEBHOOK_ERRORS, stats);
            double p50 = doubleMatch(ACK_P50, stats);
            double p99 = doubleMatch(ACK_P99, stats);
            double rps = elapsed > 0 ? ack / elapsed : 0;
            double targetRate = targetRps > 0 ? targetRps : scenarioUpdates;
            boolean targetMet = targetRps == 0 ? ack >= scenarioUpdates : rps >= targetRps;

            System.out.printf(
                    Locale.ROOT,
                    "CALIBRATE mode=webhook connections=%d durationSec=%.2f requests=%d "
                            + "rps=%.1f p50_ms=%.3f p99_ms=%.3f errors=%d "
                            + "webhook_sent=%d webhook_ack_ok=%d webhook_non_200=%d "
                            + "targetRps=%.0f targetMet=%s%n",
                    concurrency,
                    elapsed,
                    sent,
                    rps,
                    p50,
                    p99,
                    errors,
                    sent,
                    ack,
                    non200,
                    targetRate,
                    targetMet);
            System.out.printf(
                    Locale.ROOT,
                    "CALIBRATE_JSON {\"mode\":\"webhook\",\"connections\":%d,"
                            + "\"durationSec\":%.3f,\"requests\":%d,\"rps\":%.3f,"
                            + "\"p50_ms\":%.3f,\"p99_ms\":%.3f,\"errors\":%d,"
                            + "\"webhook_sent\":%d,\"webhook_ack_ok\":%d,"
                            + "\"webhook_non_200\":%d,\"targetRps\":%.0f,"
                            + "\"targetMet\":%s}%n",
                    concurrency,
                    elapsed,
                    sent,
                    rps,
                    p50,
                    p99,
                    errors,
                    sent,
                    ack,
                    non200,
                    targetRate,
                    targetMet);

            if (errors > 0 || non200 > 0) {
                System.exit(2);
            }
        }
    }

    private static void runHttpMode(
            String url,
            HttpClient control,
            String mode,
            String token,
            int scenarioUpdates,
            int connections,
            int warmupSec,
            int durationSec,
            long mockPid)
            throws Exception {
        String scenario;

        if (mode.equals("getUpdates")) {
            scenario =
                    "{\"name\":\"s1\",\"updates\":"
                            + scenarioUpdates
                            + ",\"expectedSends\":0,\"holdMaxSeconds\":1}";
        } else {
            scenario =
                    "{\"name\":\"s3\",\"updates\":0,\"expectedSends\":0,\"holdMaxSeconds\":1}";
        }

        post(control, url + "/_control/scenario", scenario);

        String statsBefore = get(control, url + "/_control/stats");
        int eventLoops = intMatch(EVENT_LOOPS, statsBefore);
        String transport = stringMatch(TRANSPORT, statsBefore);
        String path =
                mode.equals("getUpdates")
                        ? "/bot" + token + "/getUpdates"
                        : "/bot" + token + "/sendMessage";
        byte[] requestBody =
                (mode.equals("getUpdates")
                                ? "{\"offset\":0,\"limit\":100,\"timeout\":0}"
                                : "{\"chat_id\":1,\"text\":\"bench\"}")
                        .getBytes(StandardCharsets.UTF_8);

        if (warmupSec > 0) {
            runPhase(url, path, requestBody, connections, warmupSec);
        }

        long cpuBefore = cpuNanos(mockPid);
        PhaseResult result = runPhase(url, path, requestBody, connections, durationSec);
        long cpuAfter = cpuNanos(mockPid);
        double rps = result.requests() / result.elapsedSeconds();
        double p50 =
                result.histogram().getTotalCount() == 0
                        ? 0
                        : result.histogram().getValueAtPercentile(50) / 1_000_000.0;
        double p99 =
                result.histogram().getTotalCount() == 0
                        ? 0
                        : result.histogram().getValueAtPercentile(99) / 1_000_000.0;
        double max =
                result.histogram().getTotalCount() == 0
                        ? 0
                        : result.histogram().getMaxValue() / 1_000_000.0;
        double cpuPercent = -1;

        if (mockPid > 0 && cpuBefore >= 0 && cpuAfter >= 0) {
            cpuPercent = (cpuAfter - cpuBefore) / 1_000_000_000.0 / result.elapsedSeconds() * 100.0;
        }

        double updatesPerSec = mode.equals("getUpdates") ? rps * 100.0 : 0;
        double target = mode.equals("getUpdates") ? 3_000 : 30_000;
        boolean targetMet = rps >= target;

        System.out.printf(
                Locale.ROOT,
                "CALIBRATE mode=%s connections=%d durationSec=%.2f requests=%d "
                        + "rps=%.1f updatesPerSec=%.0f p50_ms=%.3f p99_ms=%.3f max_ms=%.3f "
                        + "errors=%d mockCpuPercent=%.1f eventLoops=%d transport=%s "
                        + "targetRps=%.0f targetMet=%s%n",
                mode,
                connections,
                result.elapsedSeconds(),
                result.requests(),
                rps,
                updatesPerSec,
                p50,
                p99,
                max,
                result.errors(),
                cpuPercent,
                eventLoops,
                transport,
                target,
                targetMet);
        System.out.printf(
                Locale.ROOT,
                "CALIBRATE_JSON {\"mode\":\"%s\",\"connections\":%d,\"durationSec\":%.3f,"
                        + "\"requests\":%d,\"rps\":%.3f,\"updatesPerSec\":%.1f,"
                        + "\"p50_ms\":%.3f,\"p99_ms\":%.3f,\"max_ms\":%.3f,"
                        + "\"errors\":%d,\"mockCpuPercent\":%.1f,\"eventLoops\":%d,"
                        + "\"transport\":\"%s\",\"targetRps\":%.0f,\"targetMet\":%s}%n",
                mode,
                connections,
                result.elapsedSeconds(),
                result.requests(),
                rps,
                updatesPerSec,
                p50,
                p99,
                max,
                result.errors(),
                cpuPercent,
                eventLoops,
                transport,
                target,
                targetMet);

        if (result.errors() > 0) {
            System.exit(2);
        }
    }

    private static PhaseResult runPhase(
            String url, String path, byte[] body, int connections, int seconds) throws Exception {
        CountDownLatch ready = new CountDownLatch(connections);
        CountDownLatch go = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>(connections);
        List<WorkerResult> results = new ArrayList<>(connections);
        List<String> errors = new ArrayList<>();
        long durationNanos = TimeUnit.SECONDS.toNanos(seconds);

        for (int i = 0; i < connections; i++) {
            Thread thread =
                    Thread.ofPlatform()
                            .name("prod-load-" + i)
                            .start(
                                    () -> {
                                        try {
                                            HttpClient client =
                                                    HttpClient.newBuilder()
                                                            .version(
                                                                    HttpClient.Version.HTTP_1_1)
                                                            .connectTimeout(Duration.ofSeconds(5))
                                                            .build();
                                            HttpRequest request =
                                                    HttpRequest.newBuilder(URI.create(url + path))
                                                            .header(
                                                                    "Content-Type",
                                                                    "application/json")
                                                            .POST(
                                                                    HttpRequest.BodyPublishers
                                                                            .ofByteArray(body))
                                                            .build();
                                            Histogram histogram =
                                                    new Histogram(
                                                            1, TimeUnit.SECONDS.toNanos(120), 3);
                                            long requests = 0;
                                            long failures = 0;
                                            String firstError = "";
                                            ready.countDown();
                                            go.await();
                                            long deadline = System.nanoTime() + durationNanos;

                                            while (System.nanoTime() < deadline) {
                                                long started = System.nanoTime();

                                                try {
                                                    HttpResponse<Void> response =
                                                            client.send(
                                                                    request,
                                                                    HttpResponse.BodyHandlers
                                                                            .discarding());

                                                    if (response.statusCode() >= 400) {
                                                        failures++;

                                                        if (firstError.isEmpty()) {
                                                            firstError =
                                                                    "HTTP "
                                                                            + response
                                                                                    .statusCode();
                                                        }
                                                    } else {
                                                        histogram.recordValue(
                                                                System.nanoTime() - started);
                                                        requests++;
                                                    }
                                                } catch (Throwable t) {
                                                    failures++;

                                                    if (firstError.isEmpty()) {
                                                        firstError =
                                                                t.getClass().getName()
                                                                        + ": "
                                                                        + t.getMessage();
                                                    }
                                                }
                                            }

                                            synchronized (results) {
                                                results.add(
                                                        new WorkerResult(
                                                                requests,
                                                                failures,
                                                                firstError,
                                                                histogram));
                                            }
                                        } catch (Throwable t) {
                                            ready.countDown();

                                            synchronized (results) {
                                                results.add(
                                                        new WorkerResult(
                                                                0,
                                                                1,
                                                                String.valueOf(t),
                                                                new Histogram(
                                                                        1,
                                                                        TimeUnit.SECONDS.toNanos(
                                                                                120),
                                                                        3)));
                                            }
                                        }
                                    });
            threads.add(thread);
        }

        ready.await();
        long started = System.nanoTime();
        go.countDown();

        for (Thread thread : threads) {
            thread.join();
        }

        long elapsed = System.nanoTime() - started;
        long requests = 0;
        long failures = 0;
        Histogram merged = new Histogram(1, TimeUnit.SECONDS.toNanos(120), 3);

        for (WorkerResult result : results) {
            requests += result.requests();
            failures += result.failures();

            if (!result.firstError().isEmpty() && errors.size() < 5) {
                errors.add(result.firstError());
            }

            merged.add(result.histogram());
        }

        return new PhaseResult(
                requests,
                failures,
                errors.isEmpty() ? "" : errors.get(0),
                merged,
                elapsed / 1_000_000_000.0);
    }

    private static HttpClient controlClient(String url) throws Exception {
        HttpClient.Builder builder =
                HttpClient.newBuilder()
                        .version(HttpClient.Version.HTTP_1_1)
                        .connectTimeout(Duration.ofSeconds(5));

        if (url.startsWith("https://")) {
            builder.sslContext(trustAllContext());
        }

        return builder.build();
    }

    private static SSLContext trustAllContext() throws Exception {
        TrustManager[] managers =
                new TrustManager[] {
                    new X509TrustManager() {
                        @Override
                        public void checkClientTrusted(X509Certificate[] chain, String authType) {}

                        @Override
                        public void checkServerTrusted(X509Certificate[] chain, String authType) {}

                        @Override
                        public X509Certificate[] getAcceptedIssuers() {
                            return new X509Certificate[0];
                        }
                    }
                };
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, managers, new SecureRandom());
        return context;
    }

    private static void post(HttpClient client, String url, String body) throws Exception {
        HttpRequest request =
                HttpRequest.newBuilder(URI.create(url))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IllegalStateException(
                    "control request failed: " + response.statusCode() + " " + response.body());
        }
    }

    private static String get(HttpClient client, String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        return response.body();
    }

    private static int intMatch(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : -1;
    }

    private static long longMatch(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? Long.parseLong(matcher.group(1)) : 0;
    }

    private static double doubleMatch(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? Double.parseDouble(matcher.group(1)) : 0;
    }

    private static String stringMatch(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(1) : "unknown";
    }

    private static long cpuNanos(long pid) {
        if (pid <= 0) {
            return -1;
        }

        Optional<ProcessHandle> handle = ProcessHandle.of(pid);

        if (handle.isEmpty()) {
            return -1;
        }

        Optional<Duration> cpu = handle.get().info().totalCpuDuration();
        return cpu.map(Duration::toNanos).orElse(-1L);
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private record WorkerResult(
            long requests, long failures, String firstError, Histogram histogram) {}

    private record PhaseResult(
            long requests,
            long errors,
            String firstError,
            Histogram histogram,
            double elapsedSeconds) {}

    /** Dummy webhook target: always answers 200 OK without parsing the update. */
    private static final class DummyTarget implements AutoCloseable {
        private final HttpServer server;

        private DummyTarget() throws IOException {
            this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            this.server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            this.server.createContext("/", this::handle);
            this.server.start();
        }

        private String url() {
            return "http://127.0.0.1:" + server.getAddress().getPort() + "/webhook";
        }

        private void handle(HttpExchange exchange) throws IOException {
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
