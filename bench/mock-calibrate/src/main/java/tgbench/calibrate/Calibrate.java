package tgbench.calibrate;

import org.HdrHistogram.Histogram;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Standalone load generator for calibrating the mock server. It runs in a separate process from the
 * mock and uses one HttpClient per worker so that HTTP/1.1 keep-alive connections are not shared
 * between workers.
 */
public final class Calibrate {

    private static final Pattern EVENT_LOOPS = Pattern.compile("\"event_loops\"\\s*:\\s*(\\d+)");
    private static final Pattern TRANSPORT = Pattern.compile("\"transport\"\\s*:\\s*\"([^\"]+)\"");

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

        // Parse --key=value (or --key value) options.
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
                default -> throw new IllegalArgumentException("Unknown option: --" + key);
            }
        }

        if (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }

        if (!mode.equals("sendMessage") && !mode.equals("getUpdates")) {
            throw new IllegalArgumentException("mode must be sendMessage or getUpdates");
        }

        HttpClient control =
                HttpClient.newBuilder()
                        .version(HttpClient.Version.HTTP_1_1)
                        .connectTimeout(Duration.ofSeconds(5))
                        .build();

        // Configure the mock for the requested traffic pattern.
        String scenario;

        if (mode.equals("getUpdates")) {
            scenario =
                    "{\"name\":\"s1\",\"updates\":"
                            + scenarioUpdates
                            + ",\"expectedSends\":0,\"holdMaxSeconds\":1}";
        } else {
            scenario =
                    "{\"name\":\"s3\",\"updates\":0,\"expectedSends\":0," + "\"holdMaxSeconds\":1}";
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

        // Warm up, then measure CPU around the steady-state phase.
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

        // Report both a human-readable row and a machine-readable JSON row.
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

        if (!result.firstError().isEmpty()) {
            System.out.println("FIRST_ERROR " + result.firstError());
        }

        if (result.errors() > 0) {
            System.exit(2);
        }
    }

    /**
     * Runs one load phase: every worker builds its own HttpClient, waits on a start barrier, then
     * loops until the deadline. Per-worker histograms are merged at the end.
     */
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
                            .name("load-" + i)
                            .start(
                                    () -> {
                                        try {
                                            HttpClient client =
                                                    HttpClient.newBuilder()
                                                            .version(HttpClient.Version.HTTP_1_1)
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
                                                                    "HTTP " + response.statusCode();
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

    private record WorkerResult(
            long requests, long failures, String firstError, Histogram histogram) {}

    private record PhaseResult(
            long requests,
            long errors,
            String firstError,
            Histogram histogram,
            double elapsedSeconds) {}
}
