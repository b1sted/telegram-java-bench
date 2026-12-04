package tgbench.validate;

import com.pengrad.telegrambot.model.CallbackQuery;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.model.message.MaybeInaccessibleMessage;
import com.pengrad.telegrambot.utility.BotUtils;

import java.nio.file.Path;

/**
 * pengrad/java-telegram-bot-api 10.4.0 / Gson validation entry point.
 */
public final class PengradValidate {

    private PengradValidate() {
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

        LibraryAdapter adapter = new PengradAdapter();
        CorpusValidator.Result result = CorpusValidator.validate(
                corpus, sample, "pengrad 10.4.0", adapter);
        if (result.errors() > 0 || result.sampleErrors() > 0) {
            System.exit(1);
        }
    }

    private static final class PengradAdapter implements LibraryAdapter {

        @Override
        public Object deserialize(String json) {
            return BotUtils.GSON.fromJson(json, Update.class);
        }

        @Override
        public int updateId(Object update) {
            return ((Update) update).updateId();
        }

        @Override
        public MessageView message(Object update) {
            return view(((Update) update).message());
        }

        @Override
        public MessageView editedMessage(Object update) {
            return view(((Update) update).editedMessage());
        }

        @Override
        public CallbackView callbackQuery(Object update) {
            CallbackQuery callback = ((Update) update).callbackQuery();
            if (callback == null) {
                return null;
            }
            MaybeInaccessibleMessage maybe = callback.maybeInaccessibleMessage();
            Message message = maybe instanceof Message m ? m : null;
            return new CallbackView(
                    callback.data(),
                    callback.chatInstance(),
                    callback.from() == null ? 0L : callback.from().id(),
                    maybe == null ? 0 : maybe.messageId(),
                    view(message));
        }

        private static MessageView view(Message message) {
            if (message == null) {
                return null;
            }
            String text = message.text();
            int entities = message.entities() == null ? 0 : message.entities().length;
            return new MessageView(text == null ? -1 : text.length(), entities,
                    view(message.replyToMessage()));
        }
    }
}
