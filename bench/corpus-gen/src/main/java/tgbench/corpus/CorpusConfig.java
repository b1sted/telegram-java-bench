package tgbench.corpus;

import java.nio.file.Path;

/** Immutable configuration for the deterministic corpus generator. */
public record CorpusConfig(
        long seed,
        int count,
        Path out,
        double shareMessage,
        double shareReply,
        double shareCallback,
        double shareCommand,
        double shareEdited) {

    public CorpusConfig {
        if (count <= 0) {
            throw new IllegalArgumentException("count must be > 0");
        }

        if (shareMessage < 0
                || shareReply < 0
                || shareCallback < 0
                || shareCommand < 0
                || shareEdited < 0) {
            throw new IllegalArgumentException("shares must be >= 0");
        }

        if (shareMessage + shareReply + shareCallback + shareCommand + shareEdited <= 0) {
            throw new IllegalArgumentException("at least one share must be > 0");
        }
    }

    public Path metaPath() {
        String name = out.getFileName().toString();
        String metaName =
                name.endsWith(".jsonl")
                        ? name.substring(0, name.length() - ".jsonl".length()) + ".meta.json"
                        : name + ".meta.json";
        return out.resolveSibling(metaName);
    }
}
