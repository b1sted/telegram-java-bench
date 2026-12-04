package tgbench.corpus;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Deterministic generator for Telegram Bot API Update objects.
 *
 * <p>All randomness comes from a single {@link Random} seeded by the caller. JSON keys are emitted
 * in a fixed order. Entity offsets and lengths are Java {@code String} indices, i.e. UTF-16 code
 * units, exactly like Telegram.
 */
public final class CorpusGenerator {

    public static final int BASE_UPDATE_ID = 1_000_000;
    public static final int CHAT_COUNT = 5_000;
    public static final int USER_COUNT = 5_000;

    private static final String[] ENTITY_TYPES = {
        "bold",
        "italic",
        "code",
        "pre",
        "url",
        "text_link",
        "mention",
        "hashtag",
        "bot_command",
        "custom_emoji"
    };

    private static final String[] LATIN = {
        "lorem", "ipsum", "dolor", "sit", "amet", "bench", "telegram", "update",
        "message", "entity", "offset", "length", "chat", "user", "bot", "server",
        "netty", "json", "text", "line", "corpus", "sample", "reply", "keyboard"
    };
    private static final String[] CYRILLIC = {
        "привет", "мир", "тест", "сообщение", "обновление", "пользователь", "чат",
        "бот", "сервер", "текст", "строка", "данные", "проверка", "корпус",
        "бенчмарк", "ответ", "кнопка", "команда"
    };
    private static final String[] EMOJI = {
        "😀", "🚀", "🔥", "🎯", "📦", "🧪", "💬", "🌍", "✅", "⚡"
    };
    private static final String[] FIRST_NAMES = {
        "Alex", "Maria", "Ivan", "Olga", "Dmitry", "Anna", "Sergey", "Elena",
        "Max", "Nina", "Pavel", "Sofia", "Oleg", "Irina", "Nikita", "Yulia"
    };
    private static final String[] LAST_NAMES = {
        "Smith",
        "Ivanov",
        "Petrova",
        "Sidorov",
        "Kuznetsova",
        "Orlov",
        "Volkova",
        "Sokolov",
        "Morozova",
        "Lebedev"
    };

    private CorpusGenerator() {}

    public enum Kind {
        MESSAGE("message"),
        REPLY("reply"),
        CALLBACK("callback_query"),
        COMMAND("command"),
        EDITED("edited_message");

        final String metaName;

        Kind(String metaName) {
            this.metaName = metaName;
        }
    }

    public record Result(
            Path jsonl,
            Path meta,
            int count,
            long bytes,
            String sha256,
            double avgBytes,
            int p50Bytes,
            int p95Bytes,
            int maxBytes,
            Map<String, Integer> kinds,
            long entities,
            long commands) {}

    private record ChatInfo(
            long id,
            String type,
            String title,
            String firstName,
            String lastName,
            String username) {}

    private record UserInfo(
            long id, String firstName, String lastName, String username, String languageCode) {}

    private record Entity(
            String type,
            int offset,
            int length,
            String url,
            String language,
            String customEmojiId) {}

    private record TextWithEntities(String text, List<Entity> entities) {}

    public static Result generate(CorpusConfig cfg) throws IOException {
        // Deterministic inputs: one seeded Random, fixed pools, and stable JSON key order.
        Random rnd = new Random(cfg.seed());
        int n = cfg.count();
        Kind[] kinds = assignKinds(cfg, rnd);

        ChatInfo[] chats = buildChats();
        UserInfo[] users = buildUsers();
        double[] chatCdf = zipfCdf(CHAT_COUNT, 1.10);
        double[] userCdf = zipfCdf(USER_COUNT, 0.80);

        Path out = cfg.out();

        if (out.getParent() != null) {
            Files.createDirectories(out.getParent());
        }

        Path meta = cfg.metaPath();

        int[] sizes = new int[n];
        Map<String, Integer> kindCounts = new LinkedHashMap<>();

        for (Kind kind : Kind.values()) {
            kindCounts.put(kind.metaName, 0);
        }

        long entityCount = 0;
        int commandCount = 0;
        int commandSeq = 0;
        long totalBytes = 0;
        MessageDigest digest = sha256();

        // One pass: build each JSON line, hash it, and collect size/kind statistics.
        try (OutputStream raw = Files.newOutputStream(out);
                BufferedOutputStream os = new BufferedOutputStream(raw, 1 << 20)) {
            for (int i = 0; i < n; i++) {
                int updateId = BASE_UPDATE_ID + i;
                Kind kind = kinds[i];
                kindCounts.merge(kind.metaName, 1, Integer::sum);

                ChatInfo chat = chats[sample(rnd, chatCdf)];
                UserInfo from = users[sample(rnd, userCdf)];
                long date = 1_700_000_000L + (i % 1_000_000L);

                StringBuilder sb = new StringBuilder(4_096);
                sb.append("{\"update_id\":").append(updateId).append(',');

                // Each kind writes exactly one top-level update payload.
                switch (kind) {
                    case MESSAGE -> {
                        int target = 300 + rnd.nextInt(3_500);
                        int entities = 4 + rnd.nextInt(8);
                        TextWithEntities text =
                                buildText(rnd, "u" + updateId + ": ", target, entities, i, null);
                        sb.append("\"message\":");
                        entityCount +=
                                appendMessageObject(
                                        sb,
                                        rnd,
                                        updateId,
                                        1_000_000 + i * 10,
                                        chat,
                                        from,
                                        date,
                                        -1,
                                        text,
                                        0,
                                        0);
                    }
                    case REPLY -> {
                        int target = 300 + rnd.nextInt(3_500);
                        int entities = 4 + rnd.nextInt(8);
                        TextWithEntities text =
                                buildText(rnd, "u" + updateId + ": ", target, entities, i, null);
                        int depth = rnd.nextDouble() < 0.35 ? 2 : 1;
                        sb.append("\"message\":");
                        entityCount +=
                                appendMessageObject(
                                        sb,
                                        rnd,
                                        updateId,
                                        1_000_000 + i * 10,
                                        chat,
                                        from,
                                        date,
                                        -1,
                                        text,
                                        depth,
                                        0);
                    }
                    case CALLBACK -> {
                        int target = 50 + rnd.nextInt(300);
                        int entities = 2 + rnd.nextInt(4);
                        TextWithEntities text =
                                buildText(rnd, "u" + updateId + ":cb: ", target, entities, i, null);
                        sb.append("\"callback_query\":{");
                        sb.append("\"id\":");
                        appendString(sb, "cb-" + updateId);
                        sb.append(",\"from\":");
                        appendUser(sb, from);
                        sb.append(",\"message\":");
                        entityCount +=
                                appendMessageObject(
                                        sb,
                                        rnd,
                                        updateId,
                                        1_000_000 + i * 10,
                                        chat,
                                        from,
                                        date,
                                        -1,
                                        text,
                                        0,
                                        0);
                        sb.append(",\"chat_instance\":");
                        appendString(sb, "ci-" + chat.id());
                        sb.append(",\"data\":");
                        appendString(sb, "u" + updateId + ":cb");
                        sb.append('}');
                    }
                    case COMMAND -> {
                        commandSeq++;
                        int cmdNo = 1 + ((commandSeq - 1) % 20);
                        String cmd = "/cmd" + cmdNo;
                        String prefix = cmd + " u" + updateId + ": ";
                        int target = 20 + rnd.nextInt(180);
                        int extraEntities = 1 + rnd.nextInt(3);
                        TextWithEntities text =
                                buildCommandText(rnd, prefix, cmd, target, extraEntities, i);
                        commandCount++;
                        sb.append("\"message\":");
                        entityCount +=
                                appendMessageObject(
                                        sb,
                                        rnd,
                                        updateId,
                                        1_000_000 + i * 10,
                                        chat,
                                        from,
                                        date,
                                        -1,
                                        text,
                                        0,
                                        0);
                    }
                    case EDITED -> {
                        int target = 300 + rnd.nextInt(3_500);
                        int entities = 4 + rnd.nextInt(8);
                        TextWithEntities text =
                                buildText(rnd, "u" + updateId + ": ", target, entities, i, null);
                        sb.append("\"edited_message\":");
                        entityCount +=
                                appendMessageObject(
                                        sb,
                                        rnd,
                                        updateId,
                                        1_000_000 + i * 10,
                                        chat,
                                        from,
                                        date,
                                        (int) (date + 10),
                                        text,
                                        0,
                                        0);
                    }
                    default -> throw new IllegalStateException("unhandled kind " + kind);
                }

                sb.append('}');
                byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
                os.write(bytes);
                os.write('\n');
                digest.update(bytes);
                digest.update((byte) '\n');
                sizes[i] = bytes.length;
                totalBytes += bytes.length + 1L;
            }
        }

        // Final statistics and metadata.
        String sha = HexFormat.of().formatHex(digest.digest());
        int[] sorted = sizes.clone();
        Arrays.sort(sorted);
        double avg = Arrays.stream(sizes).average().orElse(0.0);

        writeMeta(
                meta, cfg, n, totalBytes, sha, avg, sorted, kindCounts, entityCount, commandCount);

        return new Result(
                out,
                meta,
                n,
                totalBytes,
                sha,
                avg,
                percentile(sorted, 50),
                percentile(sorted, 95),
                sorted[sorted.length - 1],
                Map.copyOf(kindCounts),
                entityCount,
                commandCount);
    }

    /** Turns the configured shares into an exact per-kind count and shuffles the result. */
    private static Kind[] assignKinds(CorpusConfig cfg, Random rnd) {
        double[] shares = {
            cfg.shareMessage(),
            cfg.shareReply(),
            cfg.shareCallback(),
            cfg.shareCommand(),
            cfg.shareEdited()
        };
        double sum = Arrays.stream(shares).sum();
        Kind[] all = Kind.values();
        int n = cfg.count();
        int[] counts = new int[all.length];
        int assigned = 0;

        for (int i = 0; i < shares.length - 1; i++) {
            counts[i] = (int) Math.round(n * (shares[i] / sum));
            assigned += counts[i];
        }

        counts[shares.length - 1] = Math.max(0, n - assigned);

        if (counts[shares.length - 1] == 0 && assigned > n) {
            // Rounding overshoot: remove from the largest bucket.
            int largest = 0;

            for (int i = 1; i < counts.length; i++) {
                if (counts[i] > counts[largest]) {
                    largest = i;
                }
            }

            counts[largest] -= assigned - n;
        }

        Kind[] kinds = new Kind[n];
        int at = 0;

        for (int i = 0; i < counts.length; i++) {
            for (int j = 0; j < counts[i] && at < n; j++) {
                kinds[at++] = all[i];
            }
        }
        while (at < n) {
            kinds[at++] = Kind.MESSAGE;
        }

        for (int i = n - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            Kind tmp = kinds[i];
            kinds[i] = kinds[j];
            kinds[j] = tmp;
        }

        return kinds;
    }

    private static ChatInfo[] buildChats() {
        ChatInfo[] chats = new ChatInfo[CHAT_COUNT];

        for (int i = 0; i < CHAT_COUNT; i++) {
            if (i < 3_500) {
                long id = 1_000_000L + i;
                String first = FIRST_NAMES[i % FIRST_NAMES.length];
                String last = LAST_NAMES[i % LAST_NAMES.length];
                String username = i % 10 < 7 ? "user_" + i : null;
                chats[i] = new ChatInfo(id, "private", null, first, last, username);
            } else if (i < 4_500) {
                long id = -(1_000_000L + i);
                chats[i] = new ChatInfo(id, "group", "Group " + i, null, null, null);
            } else {
                long id = -(1_000_000L + i);
                chats[i] = new ChatInfo(id, "supergroup", "Supergroup " + i, null, null, null);
            }
        }

        return chats;
    }

    private static UserInfo[] buildUsers() {
        UserInfo[] users = new UserInfo[USER_COUNT];

        for (int i = 0; i < USER_COUNT; i++) {
            String first = FIRST_NAMES[i % FIRST_NAMES.length];
            String last = i % 2 == 0 ? LAST_NAMES[i % LAST_NAMES.length] : null;
            String username = i % 10 < 6 ? "tg_user_" + i : null;
            String lang = i % 10 < 3 ? (i % 2 == 0 ? "en" : "ru") : null;
            users[i] = new UserInfo(10_000_000L + i, first, last, username, lang);
        }

        return users;
    }

    private static double[] zipfCdf(int n, double s) {
        double[] cdf = new double[n];
        double sum = 0;

        for (int i = 0; i < n; i++) {
            sum += 1.0 / Math.pow(i + 1, s);
            cdf[i] = sum;
        }

        for (int i = 0; i < n; i++) {
            cdf[i] /= sum;
        }

        return cdf;
    }

    private static int sample(Random rnd, double[] cdf) {
        double u = rnd.nextDouble();
        int lo = 0;
        int hi = cdf.length - 1;

        while (lo < hi) {
            int mid = (lo + hi) >>> 1;

            if (u <= cdf[mid]) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }

        return lo;
    }

    private static TextWithEntities buildText(
            Random rnd, String prefix, int targetLen, int entityCount, int salt, String firstType) {
        StringBuilder sb = new StringBuilder(Math.max(64, targetLen + 32));
        List<Entity> entities = new ArrayList<>(entityCount + 1);
        sb.append(prefix);

        if (firstType != null) {
            // Not used by the default corpus; kept for profiles that need a fixed leading entity.
            appendEntity(sb, entities, firstType, rnd, salt);
        }

        appendEntitiesAndFiller(sb, entities, rnd, targetLen, entityCount, salt, 0);
        return new TextWithEntities(sb.toString(), entities);
    }

    private static TextWithEntities buildCommandText(
            Random rnd, String prefix, String command, int targetLen, int extraEntities, int salt) {
        StringBuilder sb = new StringBuilder(Math.max(64, targetLen + 32));
        List<Entity> entities = new ArrayList<>(extraEntities + 1);
        sb.append(prefix);
        entities.add(new Entity("bot_command", 0, command.length(), null, null, null));
        appendEntitiesAndFiller(sb, entities, rnd, targetLen, extraEntities, salt, 1);
        return new TextWithEntities(sb.toString(), entities);
    }

    private static void appendEntitiesAndFiller(
            StringBuilder sb,
            List<Entity> entities,
            Random rnd,
            int targetLen,
            int entityCount,
            int salt,
            int typeOffset) {
        for (int j = 0; j < entityCount; j++) {
            appendFiller(sb, rnd, 4 + rnd.nextInt(10));
            String type = ENTITY_TYPES[Math.floorMod(salt + typeOffset + j, ENTITY_TYPES.length)];
            appendEntity(sb, entities, type, rnd, salt + j);
        }

        int guard = 0;

        while (sb.length() < targetLen && guard++ < 2_000) {
            appendFiller(sb, rnd, 6);
        }
    }

    private static void appendEntity(
            StringBuilder sb, List<Entity> entities, String type, Random rnd, int salt) {
        int offset = sb.length();
        String token;
        String url = null;
        String language = null;
        String customEmojiId = null;

        switch (type) {
            case "bold" -> token = "BOLD_" + salt;
            case "italic" -> token = "italic_" + salt;
            case "code" -> token = "code_" + salt + "()";
            case "pre" -> {
                token = "pre_line_" + salt + "\nsecond_line";
                language =
                        switch (rnd.nextInt(3)) {
                            case 0 -> "java";
                            case 1 -> "sql";
                            default -> "bash";
                        };
            }
            case "url" -> token = "https://example.com/p/" + salt + "/" + rnd.nextInt(100_000);
            case "text_link" -> {
                token = "link_" + salt;
                url = "https://example.com/link/" + salt + "/" + rnd.nextInt(100_000);
            }
            case "mention" -> token = "@tg_user_" + rnd.nextInt(USER_COUNT);
            case "hashtag" -> token = "#tag_" + salt;
            case "bot_command" -> token = "/cmd" + (1 + rnd.nextInt(20));
            case "custom_emoji" -> {
                token = "😀";
                customEmojiId = "5368324170671202286";
            }
            default -> throw new IllegalArgumentException("unknown entity type: " + type);
        }

        sb.append(token);
        entities.add(new Entity(type, offset, token.length(), url, language, customEmojiId));
    }

    private static void appendFiller(StringBuilder sb, Random rnd, int words) {
        for (int i = 0; i < words; i++) {
            int r = rnd.nextInt(12);

            if (r < 5) {
                appendWord(sb, LATIN[rnd.nextInt(LATIN.length)]);
            } else if (r < 10) {
                appendWord(sb, CYRILLIC[rnd.nextInt(CYRILLIC.length)]);
            } else if (r == 10) {
                appendWord(sb, EMOJI[rnd.nextInt(EMOJI.length)]);
            } else {
                sb.append('\n');
            }
        }
    }

    private static void appendWord(StringBuilder sb, String word) {
        if (sb.length() > 0
                && sb.charAt(sb.length() - 1) != '\n'
                && sb.charAt(sb.length() - 1) != ' ') {
            sb.append(' ');
        }

        sb.append(word);
    }

    /**
     * Appends one Message object (with optional nested reply and inline keyboard) and returns the
     * total number of entities written, including nested replies.
     */
    private static int appendMessageObject(
            StringBuilder sb,
            Random rnd,
            int updateId,
            int messageId,
            ChatInfo chat,
            UserInfo from,
            long date,
            int editDate,
            TextWithEntities text,
            int replyDepth,
            int nestingLevel) {
        int entityTotal = text.entities().size();
        sb.append('{');
        sb.append("\"message_id\":").append(messageId);
        sb.append(",\"from\":");
        appendUser(sb, from);
        sb.append(",\"date\":").append(date);

        if (editDate > 0) {
            sb.append(",\"edit_date\":").append(editDate);
        }

        sb.append(",\"chat\":");
        appendChat(sb, chat);
        sb.append(",\"text\":");
        appendString(sb, text.text());
        sb.append(",\"entities\":");
        appendEntities(sb, text.entities());

        if (replyDepth > 0) {
            int nestedLevel = nestingLevel + 1;
            int target = 80 + rnd.nextInt(400);
            int entities = 3 + rnd.nextInt(4);
            TextWithEntities nestedText =
                    buildText(
                            rnd,
                            "u" + updateId + ":r" + nestedLevel + ": ",
                            target,
                            entities,
                            updateId + nestedLevel,
                            null);
            sb.append(",\"reply_to_message\":");
            entityTotal +=
                    appendMessageObject(
                            sb,
                            rnd,
                            updateId,
                            messageId + 1,
                            chat,
                            from,
                            date - 60L,
                            -1,
                            nestedText,
                            replyDepth - 1,
                            nestedLevel);
        }

        if (nestingLevel > 0) {
            double p = nestingLevel == 1 ? 0.50 : 0.30;

            if (rnd.nextDouble() < p) {
                sb.append(",\"reply_markup\":");
                appendInlineKeyboard(sb, updateId, nestingLevel);
            }
        }

        sb.append('}');
        return entityTotal;
    }

    private static void appendInlineKeyboard(StringBuilder sb, int updateId, int level) {
        sb.append("{\"inline_keyboard\":[[{\"text\":\"Open\",\"callback_data\":\"cb:")
                .append(updateId)
                .append(':')
                .append(level)
                .append("\"},{\"text\":\"Close\",\"callback_data\":\"cb:close\"}]]}");
    }

    private static void appendEntities(StringBuilder sb, List<Entity> entities) {
        sb.append('[');

        for (int i = 0; i < entities.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }

            Entity e = entities.get(i);
            sb.append("{\"type\":");
            appendString(sb, e.type());
            sb.append(",\"offset\":").append(e.offset());
            sb.append(",\"length\":").append(e.length());

            if (e.url() != null) {
                sb.append(",\"url\":");
                appendString(sb, e.url());
            }

            if (e.language() != null) {
                sb.append(",\"language\":");
                appendString(sb, e.language());
            }

            if (e.customEmojiId() != null) {
                sb.append(",\"custom_emoji_id\":");
                appendString(sb, e.customEmojiId());
            }

            sb.append('}');
        }

        sb.append(']');
    }

    private static void appendUser(StringBuilder sb, UserInfo user) {
        sb.append("{\"id\":").append(user.id());
        sb.append(",\"is_bot\":false");
        sb.append(",\"first_name\":");
        appendString(sb, user.firstName());

        if (user.lastName() != null) {
            sb.append(",\"last_name\":");
            appendString(sb, user.lastName());
        }

        if (user.username() != null) {
            sb.append(",\"username\":");
            appendString(sb, user.username());
        }

        if (user.languageCode() != null) {
            sb.append(",\"language_code\":");
            appendString(sb, user.languageCode());
        }

        sb.append('}');
    }

    private static void appendChat(StringBuilder sb, ChatInfo chat) {
        sb.append("{\"id\":").append(chat.id());
        sb.append(",\"type\":");
        appendString(sb, chat.type());

        if (chat.title() != null) {
            sb.append(",\"title\":");
            appendString(sb, chat.title());
        }

        if (chat.firstName() != null) {
            sb.append(",\"first_name\":");
            appendString(sb, chat.firstName());
        }

        if (chat.lastName() != null) {
            sb.append(",\"last_name\":");
            appendString(sb, chat.lastName());
        }

        if (chat.username() != null) {
            sb.append(",\"username\":");
            appendString(sb, chat.username());
        }

        sb.append('}');
    }

    private static void appendString(StringBuilder sb, String value) {
        sb.append('"');

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }

        sb.append('"');
    }

    private static void writeMeta(
            Path meta,
            CorpusConfig cfg,
            int count,
            long totalBytes,
            String sha,
            double avg,
            int[] sorted,
            Map<String, Integer> kindCounts,
            long entities,
            int commands)
            throws IOException {
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\n");
        sb.append("  \"seed\": ").append(cfg.seed()).append(",\n");
        sb.append("  \"count\": ").append(count).append(",\n");
        sb.append("  \"sha256\": \"").append(sha).append("\",\n");
        sb.append("  \"sizeBytes\": ").append(totalBytes).append(",\n");
        sb.append("  \"avgBytes\": ").append(String.format(Locale.ROOT, "%.2f", avg)).append(",\n");
        sb.append("  \"p50Bytes\": ").append(percentile(sorted, 50)).append(",\n");
        sb.append("  \"p95Bytes\": ").append(percentile(sorted, 95)).append(",\n");
        sb.append("  \"maxBytes\": ").append(sorted[sorted.length - 1]).append(",\n");
        sb.append("  \"types\": {");
        int i = 0;

        for (Map.Entry<String, Integer> e : kindCounts.entrySet()) {
            if (i++ > 0) {
                sb.append(", ");
            }

            sb.append('"').append(e.getKey()).append("\": ").append(e.getValue());
        }

        sb.append("},\n");
        sb.append("  \"entities\": ").append(entities).append(",\n");
        sb.append("  \"commands\": ").append(commands).append('\n');
        sb.append("}\n");
        Files.writeString(meta, sb.toString(), StandardCharsets.UTF_8);
    }

    private static int percentile(int[] sorted, int p) {
        if (sorted.length == 0) {
            return 0;
        }

        int idx = (int) Math.ceil(p / 100.0 * sorted.length) - 1;

        if (idx < 0) {
            idx = 0;
        }

        if (idx >= sorted.length) {
            idx = sorted.length - 1;
        }

        return sorted[idx];
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
