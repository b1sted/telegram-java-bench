package tgbench.validate;

/** Library-neutral view of a callback query used by the validator. */
public record CallbackView(
        String data, String chatInstance, long fromId, int messageId, MessageView message) {}
