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

    /**
     * Returns the update line with a synthetic {@code document} object injected into the top-level
     * message. The corpus itself is never modified; w4 gets a freshly built byte array.
     */
    public byte[] lineWithDocument(int index, long fileSizeBytes) {
        byte[] line = lines[index];

        if (fileSizeBytes <= 0) {
            return line;
        }

        int messageKey = indexOf(line, "\"message\"");

        if (messageKey < 0) {
            return line;
        }

        int afterKey = messageKey + "\"message\"".length();

        if (afterKey >= line.length || line[afterKey] != ':') {
            return line;
        }

        int open = skipSpace(line, afterKey + 1);

        if (open >= line.length || line[open] != '{') {
            return line;
        }

        int close = matchingBrace(line, open);

        if (close < 0) {
            return line;
        }

        String document =
                ",\"document\":{\"file_id\":\"prod-doc-"
                        + updateId(index)
                        + "\",\"file_unique_id\":\"prod-doc-"
                        + updateId(index)
                        + "\",\"file_name\":\"bench-"
                        + fileSizeBytes
                        + ".bin\",\"file_size\":"
                        + fileSizeBytes
                        + "}";
        byte[] extra = document.getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[line.length + extra.length];
        System.arraycopy(line, 0, out, 0, close);
        System.arraycopy(extra, 0, out, close, extra.length);
        System.arraycopy(line, close, out, close + extra.length, line.length - close);
        return out;
    }

    private static int indexOf(byte[] haystack, String needle) {
        byte[] target = needle.getBytes(StandardCharsets.UTF_8);
        int max = haystack.length - target.length;
        outer:
        for (int i = 0; i <= max; i++) {
            for (int j = 0; j < target.length; j++) {
                if (haystack[i + j] != target[j]) {
                    continue outer;
                }
            }

            return i;
        }

        return -1;
    }

    private static int skipSpace(byte[] bytes, int from) {
        int i = from;

        while (i < bytes.length && (bytes[i] == ' ' || bytes[i] == '\n' || bytes[i] == '\r' || bytes[i] == '\t')) {
            i++;
        }

        return i;
    }

    private static int matchingBrace(byte[] bytes, int open) {
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;

        for (int i = open; i < bytes.length; i++) {
            byte b = bytes[i];

            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (b == '\\') {
                    escaped = true;
                } else if (b == '"') {
                    inString = false;
                }

                continue;
            }

            if (b == '"') {
                inString = true;
            } else if (b == '{') {
                depth++;
            } else if (b == '}') {
                depth--;

                if (depth == 0) {
                    return i;
                }
            }
        }

        return -1;
    }

    public int updateId(int index) {
        return updateIds[index];
    }
}
