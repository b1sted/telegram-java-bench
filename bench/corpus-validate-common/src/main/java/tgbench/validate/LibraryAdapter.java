package tgbench.validate;

/**
 * Thin adapter implemented once per Telegram library.
 */
public interface LibraryAdapter {

    Object deserialize(String json) throws Exception;

    int updateId(Object update);

    MessageView message(Object update);

    MessageView editedMessage(Object update);

    CallbackView callbackQuery(Object update);
}
