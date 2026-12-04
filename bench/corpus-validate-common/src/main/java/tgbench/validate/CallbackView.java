package tgbench.validate;

public record CallbackView(String data, String chatInstance, long fromId,
                           int messageId, MessageView message) {
}
