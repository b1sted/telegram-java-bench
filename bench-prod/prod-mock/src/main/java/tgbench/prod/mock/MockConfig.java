package tgbench.prod.mock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Parsed command-line and environment configuration for the production-like mock server. */
public record MockConfig(
        int port,
        Path corpusPath,
        int eventLoops,
        long holdMaxSeconds,
        String host,
        boolean tls,
        Path certPath,
        Path keyPath,
        String alpn) {

    public static MockConfig parse(String[] args) {
        int port = intEnv("MOCK_PORT", 8080);
        int eventLoops = intEnv("MOCK_EVENT_LOOPS", 4);
        long holdMax = longEnv("MOCK_HOLD_MAX_SECONDS", 0L);
        String host = System.getenv().getOrDefault("MOCK_HOST", "0.0.0.0");
        Path corpus = envPath("MOCK_CORPUS");
        boolean tls = Boolean.parseBoolean(System.getenv().getOrDefault("MOCK_TLS", "false"));
        Path cert = envPath("MOCK_CERT");
        Path key = envPath("MOCK_KEY");
        String alpn = System.getenv("MOCK_ALPN");

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            String keyName;
            String value;
            int eq = arg.indexOf('=');

            if (arg.startsWith("--") && eq > 0) {
                keyName = arg.substring(2, eq);
                value = arg.substring(eq + 1);
            } else if (arg.startsWith("--")) {
                keyName = arg.substring(2);

                if (keyName.equals("tls")) {
                    value = "true";
                } else if (i + 1 < args.length) {
                    value = args[++i];
                } else {
                    throw new IllegalArgumentException("Missing value for --" + keyName);
                }
            } else {
                throw new IllegalArgumentException("Unknown argument: " + arg);
            }

            switch (keyName) {
                case "port" -> port = Integer.parseInt(value);
                case "corpus" -> corpus = Path.of(value);
                case "event-loops" -> eventLoops = Integer.parseInt(value);
                case "hold-max-seconds" -> holdMax = Long.parseLong(value);
                case "host" -> host = value;
                case "tls" -> tls = value.isEmpty() || Boolean.parseBoolean(value);
                case "cert" -> cert = Path.of(value);
                case "key" -> key = Path.of(value);
                case "alpn" -> alpn = value;
                default -> throw new IllegalArgumentException("Unknown option: --" + keyName);
            }
        }

        if (corpus == null) {
            Path local = Path.of("corpus", "corpus-50000.jsonl");
            Path parent = Path.of("..", "bench", "corpus", "corpus-50000.jsonl");
            Path flat = Path.of("corpus-50000.jsonl");
            corpus = Files.exists(local) ? local : Files.exists(parent) ? parent : flat;
        }

        if (cert == null) {
            cert = defaultCert("server.crt");
        }

        if (key == null) {
            key = defaultCert("server.key");
        }

        if (alpn == null || alpn.isBlank()) {
            alpn = tls ? "h2" : "h1";
        }

        alpn = alpn.toLowerCase(Locale.ROOT);

        if (!alpn.equals("h1") && !alpn.equals("h2")) {
            throw new IllegalArgumentException("--alpn must be h1 or h2: " + alpn);
        }

        if (eventLoops <= 0) {
            eventLoops = Math.max(1, Runtime.getRuntime().availableProcessors());
        }

        if (holdMax < 0) {
            holdMax = 0;
        }

        return new MockConfig(port, corpus, eventLoops, holdMax, host, tls, cert, key, alpn);
    }

    public String describe() {
        return String.format(
                Locale.ROOT,
                "port=%d corpus=%s eventLoops=%d holdMaxSeconds=%d host=%s tls=%s alpn=%s"
                        + " cert=%s key=%s",
                port,
                corpusPath.toAbsolutePath(),
                eventLoops,
                holdMaxSeconds,
                host,
                tls,
                alpn,
                certPath.toAbsolutePath(),
                keyPath.toAbsolutePath());
    }

    private static Path defaultCert(String name) {
        Path local = Path.of("certs", name);
        Path parent = Path.of("..", "certs", name);
        return Files.exists(local) ? local : parent;
    }

    private static int intEnv(String name, int def) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? def : Integer.parseInt(value.trim());
    }

    private static long longEnv(String name, long def) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? def : Long.parseLong(value.trim());
    }

    private static Path envPath(String name) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? null : Path.of(value.trim());
    }
}
