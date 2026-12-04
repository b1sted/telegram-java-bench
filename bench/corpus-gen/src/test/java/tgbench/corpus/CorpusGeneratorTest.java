package tgbench.corpus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/** Deterministic-output and structural checks for {@link CorpusGenerator}. */
class CorpusGeneratorTest {

    private static final Set<String> ENTITY_TYPES =
            Set.of(
                    "bold",
                    "italic",
                    "code",
                    "pre",
                    "url",
                    "text_link",
                    "mention",
                    "hashtag",
                    "bot_command",
                    "custom_emoji");

    @TempDir Path temp;

    @Test
    void sameSeedProducesSameShaAndBytes() throws Exception {
        CorpusConfig config =
                new CorpusConfig(
                        123L, 5_000, temp.resolve("a.jsonl"), 0.60, 0.15, 0.10, 0.10, 0.05);
        CorpusGenerator.Result first = CorpusGenerator.generate(config);
        CorpusConfig secondConfig =
                new CorpusConfig(
                        123L, 5_000, temp.resolve("b.jsonl"), 0.60, 0.15, 0.10, 0.10, 0.05);
        CorpusGenerator.Result second = CorpusGenerator.generate(secondConfig);

        assertEquals(first.sha256(), second.sha256());
        assertEquals(first.bytes(), second.bytes());
        assertEquals(first.sha256(), sha256(first.jsonl()));
    }

    @Test
    void updateIdsAreSequentialAndEntitiesStayInsideText() throws Exception {
        CorpusConfig config =
                new CorpusConfig(
                        7L, 2_000, temp.resolve("corpus.jsonl"), 0.60, 0.15, 0.10, 0.10, 0.05);
        CorpusGenerator.Result result = CorpusGenerator.generate(config);
        List<String> lines = Files.readAllLines(result.jsonl(), StandardCharsets.UTF_8);
        assertEquals(2_000, lines.size());

        long entities = 0;

        for (int i = 0; i < lines.size(); i++) {
            JsonObject update = JsonParser.parseString(lines.get(i)).getAsJsonObject();
            assertEquals(CorpusGenerator.BASE_UPDATE_ID + i, update.get("update_id").getAsInt());

            int payloads = 0;

            if (update.has("message")) {
                payloads++;
                entities += checkMessage(update.getAsJsonObject("message"), false);
            }

            if (update.has("edited_message")) {
                payloads++;
                entities += checkMessage(update.getAsJsonObject("edited_message"), true);
            }

            if (update.has("callback_query")) {
                payloads++;
                JsonObject callback = update.getAsJsonObject("callback_query");
                assertNotNull(callback.get("from"));
                assertNotNull(callback.get("chat_instance"));
                assertNotNull(callback.get("data"));
                entities += checkMessage(callback.getAsJsonObject("message"), false);
            }

            assertEquals(1, payloads, "exactly one update payload");
        }

        assertEquals(result.entities(), entities);
    }

    @Test
    void commandTextsRemainRoutableAndCarryCorrelationPrefix() throws Exception {
        CorpusConfig config =
                new CorpusConfig(
                        11L, 2_000, temp.resolve("corpus.jsonl"), 0.60, 0.15, 0.10, 0.10, 0.05);
        CorpusGenerator.Result result = CorpusGenerator.generate(config);
        List<String> lines = Files.readAllLines(result.jsonl(), StandardCharsets.UTF_8);

        int commands = 0;

        for (String line : lines) {
            JsonObject update = JsonParser.parseString(line).getAsJsonObject();

            if (!update.has("message")) {
                continue;
            }

            JsonObject message = update.getAsJsonObject("message");
            String text = message.get("text").getAsString();

            if (text.startsWith("/cmd")) {
                commands++;
                int id = update.get("update_id").getAsInt();
                assertTrue(
                        text.matches("(?s)^/cmd([1-9]|1[0-9]|20) u" + id + ":.*"),
                        "command text: " + text.substring(0, Math.min(40, text.length())));
                JsonArray entities = message.getAsJsonArray("entities");
                JsonObject first = entities.get(0).getAsJsonObject();
                assertEquals("bot_command", first.get("type").getAsString());
                assertEquals(0, first.get("offset").getAsInt());
            }
        }

        assertTrue(commands > 0);
        assertEquals(result.commands(), commands);
    }

    private static long checkMessage(JsonObject message, boolean edited) {
        assertNotNull(message.get("message_id"));
        assertNotNull(message.get("date"));
        assertNotNull(message.get("chat"));
        String text = message.get("text").getAsString();
        assertTrue(text.length() <= 4_096, "text is within Telegram limit");

        if (edited) {
            assertNotNull(message.get("edit_date"));
        }

        JsonArray entities = message.getAsJsonArray("entities");
        assertNotNull(entities);

        for (JsonElement element : entities) {
            JsonObject entity = element.getAsJsonObject();
            String type = entity.get("type").getAsString();
            assertTrue(ENTITY_TYPES.contains(type), "known entity type: " + type);
            int offset = entity.get("offset").getAsInt();
            int length = entity.get("length").getAsInt();
            assertTrue(offset >= 0, "offset >= 0");
            assertTrue(length > 0, "length > 0");
            assertTrue(
                    offset + length <= text.length(),
                    "entity "
                            + type
                            + " ["
                            + offset
                            + ","
                            + (offset + length)
                            + ") in "
                            + text.length());
        }

        long count = entities.size();

        if (message.has("reply_to_message")) {
            count += checkMessage(message.getAsJsonObject("reply_to_message"), false);
        }

        return count;
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        try (var in = Files.newInputStream(file)) {
            byte[] buffer = new byte[1 << 16];
            int n;

            while ((n = in.read(buffer)) >= 0) {
                digest.update(buffer, 0, n);
            }
        }

        return HexFormat.of().formatHex(digest.digest());
    }
}
