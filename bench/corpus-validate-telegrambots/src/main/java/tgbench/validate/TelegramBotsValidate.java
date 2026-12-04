package tgbench.validate;

import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;

/**
 * TelegramBots 10.4.0 / Jackson 3 validation entry point.
 */
public final class TelegramBotsValidate {

    private TelegramBotsValidate() {
    }

    public static void main(String[] args) throws Exception {
        Path corpus = null;
        int sample = 1_000;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--corpus" -> corpus = Path.of(args[++i]);
                case "--sample" -> sample = Integer.parseInt(args[++i]);
                default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
        }
        if (corpus == null) {
            throw new IllegalArgumentException("--corpus is required");
        }

        LibraryAdapter adapter = new TelegramBotsAdapter();
        CorpusValidator.Result result = CorpusValidator.validate(
                corpus, sample, "TelegramBots 10.4.0", adapter);
        if (result.errors() > 0 || result.sampleErrors() > 0) {
            System.exit(1);
        }
    }

    private static final class TelegramBotsAdapter implements LibraryAdapter {
        private final JsonMapper mapper = new JsonMapper();

        @Override
        public Object deserialize(String json) {
            return mapper.readValue(json, Update.class);
        }

        @Override
        public int updateId(Object update) {
            return ((Update) update).getUpdateId();
        }

        @Override
        public MessageView message(Object update) {
            return view(((Update) update).getMessage());
        }

        @Override
        public MessageView editedMessage(Object update) {
            return view(((Update) update).getEditedMessage());
        }

        @Override
        public CallbackView callbackQuery(Object update) {
            CallbackQuery callback = ((Update) update).getCallbackQuery();
            if (callback == null) {
                return null;
            }
            Message message = callback.getMessage() instanceof Message m ? m : null;
            return new CallbackView(
                    callback.getData(),
                    callback.getChatInstance(),
                    callback.getFrom() == null ? 0L : callback.getFrom().getId(),
                    callback.getMessage() == null ? 0 : callback.getMessage().getMessageId(),
                    view(message));
        }

        private static MessageView view(Message message) {
            if (message == null) {
                return null;
            }
            String text = message.getText();
            int entities = message.getEntities() == null ? 0 : message.getEntities().size();
            return new MessageView(text == null ? -1 : text.length(), entities,
                    view(message.getReplyToMessage()));
        }
    }
}
