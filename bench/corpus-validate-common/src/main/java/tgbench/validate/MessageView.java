package tgbench.validate;

/**
 * Library-neutral view of a Message used by the validation harness.
 */
public record MessageView(int textLength, int entityCount, MessageView replyTo) {
}
