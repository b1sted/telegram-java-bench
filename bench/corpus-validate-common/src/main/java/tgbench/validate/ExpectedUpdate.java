package tgbench.validate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Independent, library-neutral expectations extracted from one JSONL line. Gson is used here only
 * as a reference parser, not as the library under test.
 */
public record ExpectedUpdate(
        int updateId,
        ExpectedMessage message,
        ExpectedMessage editedMessage,
        ExpectedCallback callback) {

    public record ExpectedMessage(int textLength, int entityCount, ExpectedMessage replyTo) {}

    public record ExpectedCallback(
            String data,
            String chatInstance,
            long fromId,
            int messageId,
            ExpectedMessage message) {}

    public static ExpectedUpdate parse(String line) {
        JsonObject root = JsonParser.parseString(line).getAsJsonObject();
        int updateId = root.get("update_id").getAsInt();
        ExpectedMessage message =
                root.has("message") ? parseMessage(root.getAsJsonObject("message")) : null;
        ExpectedMessage edited =
                root.has("edited_message")
                        ? parseMessage(root.getAsJsonObject("edited_message"))
                        : null;
        ExpectedCallback callback = null;

        if (root.has("callback_query")) {
            JsonObject c = root.getAsJsonObject("callback_query");
            JsonObject m = c.getAsJsonObject("message");
            callback =
                    new ExpectedCallback(
                            stringOrNull(c, "data"),
                            stringOrNull(c, "chat_instance"),
                            c.getAsJsonObject("from").get("id").getAsLong(),
                            m.get("message_id").getAsInt(),
                            parseMessage(m));
        }

        return new ExpectedUpdate(updateId, message, edited, callback);
    }

    private static ExpectedMessage parseMessage(JsonObject m) {
        String text =
                m.has("text") && !m.get("text").isJsonNull() ? m.get("text").getAsString() : "";
        JsonArray entities =
                m.has("entities") && !m.get("entities").isJsonNull()
                        ? m.getAsJsonArray("entities")
                        : new JsonArray();
        ExpectedMessage reply =
                m.has("reply_to_message")
                        ? parseMessage(m.getAsJsonObject("reply_to_message"))
                        : null;
        return new ExpectedMessage(text.length(), entities.size(), reply);
    }

    private static String stringOrNull(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element == null || element.isJsonNull() ? null : element.getAsString();
    }
}
