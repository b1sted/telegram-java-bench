package tgbench.corpus;

import java.nio.file.Path;
import java.util.Locale;

/**
 * CLI entry point for the deterministic Telegram Update corpus generator.
 *
 * <pre>
 *   --seed 42 --count 50000 --out corpus-50000.jsonl
 *   --share-message 0.60 --share-reply 0.15 --share-callback 0.10
 *   --share-command 0.10 --share-edited 0.05
 *   --profile full|messages
 * </pre>
 */
public final class CorpusGen {

    private CorpusGen() {}

    public static void main(String[] args) throws Exception {
        long seed = 42L;
        int count = 50_000;
        Path out = null;
        double message = 0.60;
        double reply = 0.15;
        double callback = 0.10;
        double command = 0.10;
        double edited = 0.05;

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
                case "seed" -> seed = Long.parseLong(value);
                case "count" -> count = Integer.parseInt(value);
                case "out" -> out = Path.of(value);
                case "share-message" -> message = Double.parseDouble(value);
                case "share-reply" -> reply = Double.parseDouble(value);
                case "share-callback" -> callback = Double.parseDouble(value);
                case "share-command" -> command = Double.parseDouble(value);
                case "share-edited" -> edited = Double.parseDouble(value);
                case "profile" -> {
                    switch (value.toLowerCase(Locale.ROOT)) {
                        case "full" -> {
                            message = 0.60;
                            reply = 0.15;
                            callback = 0.10;
                            command = 0.10;
                            edited = 0.05;
                        }
                        case "messages" -> {
                            // Smoke bots only consume top-level Message updates.
                            message = 0.75;
                            reply = 0.15;
                            callback = 0.0;
                            command = 0.10;
                            edited = 0.0;
                        }
                        default -> throw new IllegalArgumentException("Unknown profile: " + value);
                    }
                }
                default -> throw new IllegalArgumentException("Unknown option: --" + key);
            }
        }

        if (out == null) {
            out = Path.of("corpus-" + count + ".jsonl");
        }

        CorpusConfig config =
                new CorpusConfig(seed, count, out, message, reply, callback, command, edited);
        CorpusGenerator.Result result = CorpusGenerator.generate(config);

        System.out.printf(
                Locale.ROOT,
                "CORPUS_GENERATED file=%s meta=%s count=%d bytes=%d sha256=%s "
                        + "avg=%.2f p50=%d p95=%d max=%d entities=%d commands=%d types=%s%n",
                result.jsonl(),
                result.meta(),
                result.count(),
                result.bytes(),
                result.sha256(),
                result.avgBytes(),
                result.p50Bytes(),
                result.p95Bytes(),
                result.maxBytes(),
                result.entities(),
                result.commands(),
                result.kinds());
    }
}
