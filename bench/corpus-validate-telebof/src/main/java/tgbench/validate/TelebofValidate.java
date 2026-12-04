package tgbench.validate;

import com.google.gson.Gson;
import io.github.natanimn.telebof.types.updates.CallbackQuery;
import io.github.natanimn.telebof.types.updates.Message;
import io.github.natanimn.telebof.types.updates.Update;

import java.nio.file.Path;

/**
 * Telebof 2.3.0 / Gson validation entry point.
 */
public final class TelebofValidate {

    private TelebofValidate() {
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

        LibraryAdapter adapter = new TelebofAdapter();
        CorpusValidator.Result result = CorpusValidator.validate(
                corpus, sample, "Telebof 2.3.0", adapter);
        if (result.errors() > 0 || result.sampleErrors() > 0) {
            System.exit(1);
        }
    }

    private static final class TelebofAdapter implements LibraryAdapter {
        private final Gson gson = new Gson();

        @Override
        public Object deserialize(String json) {
            return gson.fromJson(json, Update.class);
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
            Message message = callback.getMessage();
            return new CallbackView(
                    callback.getData(),
                    callback.getChatInstance(),
                    callback.getFrom() == null || callback.getFrom().getId() == null
                            ? 0L : callback.getFrom().getId(),
                    message == null || message.getMessageId() == null
                            ? 0 : message.getMessageId(),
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
