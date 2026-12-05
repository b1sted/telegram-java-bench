package tgbench.prod.common;

/**
 * Library-neutral view of one Telegram update. Every webhook adapter maps its own model into this
 * record before calling the shared handler.
 */
public record UpdateView(
        long updateId,
        String type,
        Long chatId,
        Long fromId,
        int textLength,
        int entityCount,
        String documentFileId,
        Long documentSize) {

    /** Backwards-compatible constructor for update shapes without a document. */
    public UpdateView(
            long updateId, String type, Long chatId, Long fromId, int textLength, int entityCount) {
        this(updateId, type, chatId, fromId, textLength, entityCount, null, null);
    }

    public UpdateView {
        if (type == null || type.isBlank()) {
            type = "unknown";
        }

        if (textLength < 0) {
            textLength = 0;
        }

        if (entityCount < 0) {
            entityCount = 0;
        }
    }
}
