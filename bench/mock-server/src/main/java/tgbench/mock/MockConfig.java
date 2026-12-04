package tgbench.mock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Parsed command-line and environment configuration for the mock server. */
public record MockConfig(
        int port, Path corpusPath, int eventLoops, long holdMaxSeconds, String host) {

    public static MockConfig parse(String[] args) {
        int port = intEnv("MOCK_PORT", 8080);
        int eventLoops = intEnv("MOCK_EVENT_LOOPS", 4);
        long holdMax = longEnv("MOCK_HOLD_MAX_SECONDS", 0L);
        String host = System.getenv().getOrDefault("MOCK_HOST", "0.0.0.0");
        Path corpus = envPath("MOCK_CORPUS");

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
                case "port" -> port = Integer.parseInt(value);
                case "corpus" -> corpus = Path.of(value);
                case "event-loops" -> eventLoops = Integer.parseInt(value);
                case "hold-max-seconds" -> holdMax = Long.parseLong(value);
                case "host" -> host = value;
                default -> throw new IllegalArgumentException("Unknown option: --" + key);
            }
        }

        if (corpus == null) {
            Path a = Path.of("corpus", "corpus-50000.jsonl");
            Path b = Path.of("corpus-50000.jsonl");
            corpus = Files.exists(a) ? a : b;
        }

        if (eventLoops <= 0) {
            eventLoops = Math.max(1, Runtime.getRuntime().availableProcessors());
        }

        if (holdMax < 0) {
            holdMax = 0;
        }

        return new MockConfig(port, corpus, eventLoops, holdMax, host);
    }

    public String describe() {
        return String.format(
                Locale.ROOT,
                "port=%d corpus=%s eventLoops=%d holdMaxSeconds=%d host=%s",
                port,
                corpusPath.toAbsolutePath(),
                eventLoops,
                holdMaxSeconds,
                host);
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
