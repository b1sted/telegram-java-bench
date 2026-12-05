package tgbench.prod.mock;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Pre-serialized corpus. Every JSONL line is kept as a byte[] so getUpdates responses can be
 * assembled without re-serializing anything.
 */
public final class Corpus {

    private final byte[][] lines;
    private final int[] updateIds;
    private final int baseId;

    private Corpus(byte[][] lines, int[] updateIds, int baseId) {
        this.lines = lines;
        this.updateIds = updateIds;
        this.baseId = baseId;
    }

    /** Loads a JSONL corpus and verifies that update ids are sequential. */
    public static Corpus load(Path path) throws IOException {
        List<byte[]> bytes = new ArrayList<>();
        List<Integer> ids = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            int lineNo = 0;

            while ((line = reader.readLine()) != null) {
                lineNo++;

                if (line.isEmpty()) {
                    continue;
                }

                int id = parseUpdateId(line, lineNo);

                if (!ids.isEmpty() && id != ids.get(ids.size() - 1) + 1) {
                    throw new IllegalArgumentException(
                            "corpus update_id is not sequential at line "
                                    + lineNo
                                    + ": previous="
                                    + ids.get(ids.size() - 1)
                                    + " current="
                                    + id);
                }

                ids.add(id);
                bytes.add(line.getBytes(StandardCharsets.UTF_8));
            }
        }

        if (ids.isEmpty()) {
            throw new IllegalArgumentException("corpus is empty: " + path);
        }

        byte[][] lines = bytes.toArray(byte[][]::new);
        int[] updateIds = new int[ids.size()];

        for (int i = 0; i < updateIds.length; i++) {
            updateIds[i] = ids.get(i);
        }

        return new Corpus(lines, updateIds, updateIds[0]);
    }

    /** Fast scan for {@code "update_id": <number>} without parsing the whole line. */
    private static int parseUpdateId(String line, int lineNo) {
        int key = line.indexOf("\"update_id\"");

        if (key < 0) {
            throw new IllegalArgumentException("no update_id at line " + lineNo);
        }

        int i = key + "\"update_id\"".length();

        while (i < line.length() && Character.isWhitespace(line.charAt(i))) {
            i++;
        }

        if (i >= line.length() || line.charAt(i) != ':') {
            throw new IllegalArgumentException("bad update_id at line " + lineNo);
        }

        i++;

        while (i < line.length() && Character.isWhitespace(line.charAt(i))) {
            i++;
        }

        boolean negative = false;

        if (i < line.length() && line.charAt(i) == '-') {
            negative = true;
            i++;
        }

        long value = 0;
        int digits = 0;

        while (i < line.length() && line.charAt(i) >= '0' && line.charAt(i) <= '9') {
            value = value * 10 + (line.charAt(i) - '0');
            i++;
            digits++;
        }

        if (digits == 0) {
            throw new IllegalArgumentException("bad update_id at line " + lineNo);
        }

        return (int) (negative ? -value : value);
    }

    public int size() {
        return lines.length;
    }

    public int baseId() {
        return baseId;
    }

    public byte[] line(int index) {
        return lines[index];
    }

    public int updateId(int index) {
        return updateIds[index];
    }
}
