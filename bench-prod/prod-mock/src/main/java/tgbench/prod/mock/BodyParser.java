package tgbench.prod.mock;

import io.netty.buffer.ByteBuf;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Fast field extraction for the handful of Bot API request fields the mock needs. It does not build
 * a JSON tree and never touches the Update payload.
 */
public final class BodyParser {

    public record Params(
            boolean hasOffset,
            long offset,
            boolean hasLimit,
            int limit,
            boolean hasTimeout,
            long timeout,
            boolean hasChatId,
            long chatId,
            String chatIdRaw,
            boolean hasText,
            String text,
            String textJsonLiteral) {
        public static final Params EMPTY =
                new Params(false, 0, false, 100, false, 0, false, 0, null, false, null, null);
    }

    public record ScenarioParams(
            String name,
            int updates,
            int sendMessageDelayMs,
            double retryAfterRatio,
            int expectedSends,
            int holdMaxSeconds,
            int warmupUpdates,
            String mode,
            String webhookUrl,
            String secretToken,
            int webhookConcurrency,
            int webhookTargetRps,
            long fileSizeBytes,
            int rateLimitGlobalPerSec,
            int rateLimitPerChatPerSec,
            int rateLimitBurst,
            int rateLimitBurstGlobal,
            int rateLimitBurstPerChat,
            int retryAfterSec) {}

    private record Raw(String raw, String decoded, boolean quoted) {}

    private BodyParser() {}

    /** Parses a getUpdates/sendMessage body in either JSON or form encoding. */
    public static Params parse(ByteBuf content, String contentType) {
        byte[] body = toBytes(content);

        if (body.length == 0) {
            return Params.EMPTY;
        }

        String ct = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);

        if (ct.contains("application/x-www-form-urlencoded")) {
            return parseForm(body);
        }

        requireJsonObject(body);
        return parseJson(body);
    }

    /** Parses the small JSON object posted to {@code /_control/scenario}. */
    public static ScenarioParams parseScenario(ByteBuf content) {
        byte[] body = toBytes(content);
        requireJsonObject(body);
        String name = findString(body, "name");
        Long updates = findLong(body, "updates");
        Long delay = findLong(body, "sendMessageDelayMs");
        Double ratio = findDouble(body, "retryAfterRatio");
        Long expected = findLong(body, "expectedSends");
        Long hold = findLong(body, "holdMaxSeconds");
        Long warmup = findLong(body, "warmupUpdates");
        String mode = findString(body, "mode");
        String webhookUrl = findString(body, "webhookUrl");
        String secretToken = findString(body, "secretToken");
        Long webhookConcurrency = findLong(body, "webhookConcurrency");
        Long webhookTargetRps = findLong(body, "webhookTargetRps");
        Long fileSizeBytes = findLong(body, "fileSizeBytes");
        Long rateGlobal = findLong(body, "rateLimitGlobalPerSec");
        Long rateChat = findLong(body, "rateLimitPerChatPerSec");
        Long rateBurst = findLong(body, "rateLimitBurst");
        Long rateBurstGlobal = findLong(body, "rateLimitBurstGlobal");
        Long rateBurstPerChat = findLong(body, "rateLimitBurstPerChat");
        Long retryAfter = findLong(body, "retryAfterSec");
        return new ScenarioParams(
                name == null ? "s1" : name,
                updates == null ? 0 : updates.intValue(),
                delay == null ? 0 : delay.intValue(),
                ratio == null ? 0.0 : ratio,
                expected == null ? 0 : expected.intValue(),
                hold == null ? 0 : hold.intValue(),
                warmup == null ? 0 : warmup.intValue(),
                mode == null ? "polling" : mode,
                webhookUrl == null ? "" : webhookUrl,
                secretToken == null ? "" : secretToken,
                webhookConcurrency == null ? 64 : webhookConcurrency.intValue(),
                webhookTargetRps == null ? 0 : webhookTargetRps.intValue(),
                fileSizeBytes == null ? 0 : fileSizeBytes,
                rateGlobal == null ? 0 : rateGlobal.intValue(),
                rateChat == null ? 0 : rateChat.intValue(),
                rateBurst == null ? 0 : rateBurst.intValue(),
                rateBurstGlobal == null ? 0 : rateBurstGlobal.intValue(),
                rateBurstPerChat == null ? 0 : rateBurstPerChat.intValue(),
                retryAfter == null ? 1 : retryAfter.intValue());
    }

    /** Reads the {@code handled} counter posted to {@code /_control/done}. */
    public static int parseHandled(ByteBuf content) {
        byte[] body = toBytes(content);
        requireJsonObject(body);
        Long handled = findLong(body, "handled");
        return handled == null ? 0 : handled.intValue();
    }

    private static void requireJsonObject(byte[] body) {
        int first = 0;

        while (first < body.length && isSpace(body[first])) {
            first++;
        }

        int last = body.length - 1;

        while (last >= first && isSpace(body[last])) {
            last--;
        }

        if (first > last || body[first] != '{' || body[last] != '}') {
            throw new IllegalArgumentException("request body is not a JSON object");
        }
    }

    private static Params parseJson(byte[] body) {
        Long offset = findLong(body, "offset");
        Long limit = findLong(body, "limit");
        Long timeout = findLong(body, "timeout");
        Raw chat = findRaw(body, "chat_id");
        Raw text = findRaw(body, "text");

        long chatId = 0;

        if (chat != null) {
            try {
                chatId = Long.parseLong(chat.decoded());
            } catch (NumberFormatException ignored) {
                chatId = 0;
            }
        }

        return new Params(
                offset != null,
                offset == null ? 0 : offset,
                limit != null,
                limit == null ? 100 : limit.intValue(),
                timeout != null,
                timeout == null ? 0 : timeout,
                chat != null,
                chatId,
                chat == null ? null : chat.raw(),
                text != null,
                text == null ? null : text.decoded(),
                text != null && text.quoted() ? text.raw() : null);
    }

    private static Params parseForm(byte[] body) {
        String value = new String(body, StandardCharsets.UTF_8);
        boolean hasOffset = false;
        long offset = 0;
        boolean hasLimit = false;
        int limit = 100;
        boolean hasTimeout = false;
        long timeout = 0;
        boolean hasChatId = false;
        long chatId = 0;
        String chatIdRaw = null;
        boolean hasText = false;
        String text = null;

        for (String pair : value.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }

            int eq = pair.indexOf('=');
            String key = eq < 0 ? pair : pair.substring(0, eq);
            String rawValue = eq < 0 ? "" : pair.substring(eq + 1);
            String decodedKey = URLDecoder.decode(key, StandardCharsets.UTF_8);
            String decodedValue = URLDecoder.decode(rawValue, StandardCharsets.UTF_8);

            switch (decodedKey) {
                case "offset" -> {
                    hasOffset = true;
                    offset = parseLong(decodedValue, 0);
                }
                case "limit" -> {
                    hasLimit = true;
                    limit = (int) parseLong(decodedValue, 100);
                }
                case "timeout" -> {
                    hasTimeout = true;
                    timeout = parseLong(decodedValue, 0);
                }
                case "chat_id" -> {
                    hasChatId = true;
                    chatIdRaw = decodedValue;
                    chatId = parseLong(decodedValue, 0);
                }
                case "text" -> {
                    hasText = true;
                    text = decodedValue;
                }
                default -> {}
            }
        }

        return new Params(
                hasOffset,
                offset,
                hasLimit,
                limit,
                hasTimeout,
                timeout,
                hasChatId,
                chatId,
                chatIdRaw,
                hasText,
                text,
                null);
    }

    private static long parseLong(String value, long def) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static Long findLong(byte[] body, String key) {
        Raw raw = findRaw(body, key);

        if (raw == null) {
            return null;
        }

        try {
            return Long.parseLong(raw.decoded().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Double findDouble(byte[] body, String key) {
        Raw raw = findRaw(body, key);

        if (raw == null) {
            return null;
        }

        try {
            return Double.parseDouble(raw.decoded().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String findString(byte[] body, String key) {
        Raw raw = findRaw(body, key);
        return raw == null ? null : raw.decoded();
    }

    /**
     * Finds the first {@code "key": value} pair and returns the raw token plus its decoded form.
     * This deliberately scans bytes instead of building a JSON tree: the mock only needs a handful
     * of fields and the update payload must stay untouched.
     */
    private static Raw findRaw(byte[] body, String key) {
        byte[] needle = ("\"" + key + "\"").getBytes(StandardCharsets.UTF_8);
        int keyAt = indexOf(body, needle, 0);

        if (keyAt < 0) {
            return null;
        }

        int i = keyAt + needle.length;

        while (i < body.length && isSpace(body[i])) {
            i++;
        }

        if (i >= body.length || body[i] != ':') {
            return null;
        }

        i++;

        while (i < body.length && isSpace(body[i])) {
            i++;
        }

        if (i >= body.length) {
            return null;
        }

        if (body[i] == '"') {
            int start = i;
            int end = i + 1;

            while (end < body.length) {
                byte b = body[end];

                if (b == '\\') {
                    end += 2;
                    continue;
                }

                if (b == '"') {
                    end++;
                    break;
                }

                end++;
            }

            if (end > body.length) {
                throw new IllegalArgumentException("unterminated JSON string for " + key);
            }

            String raw = new String(body, start, end - start, StandardCharsets.UTF_8);
            String decoded = decodeJsonString(body, start + 1, end - 1);
            return new Raw(raw, decoded, true);
        }

        int start = i;

        while (i < body.length) {
            byte b = body[i];

            if (b == ',' || b == '}' || b == ']' || isSpace(b)) {
                break;
            }

            i++;
        }

        if (i == start) {
            return null;
        }

        String raw = new String(body, start, i - start, StandardCharsets.UTF_8);
        return new Raw(raw, raw, false);
    }

    /** Decodes the escapes inside a JSON string literal. */
    private static String decodeJsonString(byte[] body, int from, int to) {
        StringBuilder sb = new StringBuilder(to - from);
        int runStart = from;

        for (int i = from; i < to; i++) {
            if (body[i] != '\\') {
                continue;
            }

            if (i > runStart) {
                sb.append(new String(body, runStart, i - runStart, StandardCharsets.UTF_8));
            }

            i++;

            if (i >= to) {
                throw new IllegalArgumentException("trailing backslash in JSON string");
            }

            char c = (char) (body[i] & 0xff);

            switch (c) {
                case '"' -> sb.append('"');
                case '\\' -> sb.append('\\');
                case '/' -> sb.append('/');
                case 'b' -> sb.append('\b');
                case 'f' -> sb.append('\f');
                case 'n' -> sb.append('\n');
                case 'r' -> sb.append('\r');
                case 't' -> sb.append('\t');
                case 'u' -> {
                    if (i + 4 >= to) {
                        throw new IllegalArgumentException("bad \\u escape");
                    }

                    int code = 0;

                    for (int j = 0; j < 4; j++) {
                        int digit = Character.digit((char) (body[++i] & 0xff), 16);

                        if (digit < 0) {
                            throw new IllegalArgumentException("bad \\u escape");
                        }

                        code = (code << 4) | digit;
                    }

                    sb.append((char) code);
                }
                default -> throw new IllegalArgumentException("bad JSON escape: \\" + c);
            }

            runStart = i + 1;
        }

        if (runStart < to) {
            sb.append(new String(body, runStart, to - runStart, StandardCharsets.UTF_8));
        }

        return sb.toString();
    }

    private static byte[] toBytes(ByteBuf content) {
        byte[] bytes = new byte[content.readableBytes()];
        content.getBytes(content.readerIndex(), bytes);
        return bytes;
    }

    private static int indexOf(byte[] haystack, byte[] needle, int from) {
        int max = haystack.length - needle.length;
        outer:
        for (int i = from; i <= max; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) {
                    continue outer;
                }
            }

            return i;
        }

        return -1;
    }

    private static boolean isSpace(byte b) {
        return b == ' ' || b == '\n' || b == '\r' || b == '\t';
    }
}
