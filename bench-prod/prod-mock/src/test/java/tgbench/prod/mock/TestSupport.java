package tgbench.prod.mock;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** Shared helpers for the prod-mock integration tests. */
final class TestSupport {

    static final String TOKEN = "123456:TESTTOKEN";

    private TestSupport() {}

    static Path writeCorpus(Path directory, int count) throws IOException {
        Files.createDirectories(directory);
        Path file = directory.resolve("corpus.jsonl");
        StringBuilder sb = new StringBuilder(count * 256);

        for (int i = 0; i < count; i++) {
            int updateId = 1_000_000 + i;
            sb.append("{\"update_id\":")
                    .append(updateId)
                    .append(",\"message\":{\"message_id\":")
                    .append(updateId)
                    .append(",\"date\":1700000000,\"chat\":{\"id\":1,\"type\":\"private\"},")
                    .append("\"from\":{\"id\":1,\"is_bot\":false,\"first_name\":\"Test\"},")
                    .append("\"text\":\"u")
                    .append(updateId)
                    .append(": hello\"}}\n");
        }

        Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        return file;
    }

    static MockConfig config(Path corpus, boolean tls, Path cert, Path key, String alpn) {
        return new MockConfig(
                0,
                corpus,
                1,
                0,
                "127.0.0.1",
                tls,
                cert == null ? Path.of("") : cert,
                key == null ? Path.of("") : key,
                alpn);
    }

    static Path[] generateCerts(Path directory) throws Exception {
        Path script = Path.of("..", "scripts", "gen-certs.sh").toAbsolutePath().normalize();

        if (!Files.exists(script)) {
            throw new IllegalStateException("certificate generator not found: " + script);
        }

        Process process =
                new ProcessBuilder("bash", script.toString(), directory.toString())
                        .redirectErrorStream(true)
                        .start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        if (!process.waitFor(60, TimeUnit.SECONDS) || process.exitValue() != 0) {
            throw new IllegalStateException("certificate generation failed:\n" + output);
        }

        return new Path[] {directory.resolve("server.crt"), directory.resolve("server.key")};
    }

    static SSLContext trustAllContext() throws Exception {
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

    static HttpClient client(boolean http2, SSLContext sslContext) {
        HttpClient.Builder builder =
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .version(http2 ? HttpClient.Version.HTTP_2 : HttpClient.Version.HTTP_1_1);

        if (sslContext != null) {
            builder.sslContext(sslContext);
        }

        return builder.build();
    }

    static HttpResponse<String> get(HttpClient client, String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    static HttpResponse<String> postJson(HttpClient client, String url, String body)
            throws Exception {
        HttpRequest request =
                HttpRequest.newBuilder(URI.create(url))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    static HttpResponse<String> post(
            HttpClient client, String url, String contentType, byte[] body) throws Exception {
        HttpRequest request =
                HttpRequest.newBuilder(URI.create(url))
                        .header("Content-Type", contentType)
                        .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                        .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    static void await(Duration timeout, BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();

        while (!condition.getAsBoolean()) {
            if (System.nanoTime() >= deadline) {
                throw new AssertionError("condition was not met within " + timeout);
            }

            Thread.sleep(20);
        }
    }

    static Scenario scenario(
            String name,
            int updates,
            String mode,
            String webhookUrl,
            String secretToken,
            int webhookConcurrency,
            long fileSizeBytes,
            int rateGlobal,
            int rateChat,
            int burst,
            int retryAfterSec) {
        return new Scenario(
                name,
                updates,
                0,
                0.0,
                0,
                0,
                0,
                mode,
                webhookUrl,
                secretToken,
                webhookConcurrency,
                0,
                fileSizeBytes,
                rateGlobal,
                rateChat,
                burst,
                0,
                0,
                retryAfterSec);
    }

    static List<String> splitLines(String value) {
        return value.lines().toList();
    }
}
