package tgbench.bot.common;

/**
 * Library-neutral view of one Telegram update. Every bot maps its own model
 * into this record before calling the shared handler.
 */
public record UpdateView(
        long updateId,
        String type,
        Long chatId,
        Long fromId,
        int textLength,
        int entityCount
) {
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
