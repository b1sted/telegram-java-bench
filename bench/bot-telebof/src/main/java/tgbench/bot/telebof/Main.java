package tgbench.bot.telebof;

import io.github.natanimn.telebof.BotClient;
import io.github.natanimn.telebof.async.AsyncCallback;
import io.github.natanimn.telebof.filters.Filter;
import io.github.natanimn.telebof.log.BotLog;
import io.github.natanimn.telebof.types.updates.CallbackQuery;
import io.github.natanimn.telebof.types.updates.Message;
import io.github.natanimn.telebof.types.updates.Update;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import tgbench.bot.common.AsyncSubmitter;
import tgbench.bot.common.BotConfig;
import tgbench.bot.common.BotLifecycle;
import tgbench.bot.common.Broadcast;
import tgbench.bot.common.CommonHandler;
import tgbench.bot.common.Limits;
import tgbench.bot.common.SendFunction;
import tgbench.bot.common.UpdateView;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;

/**
 * Telebof 2.3.0, naive defaults: startPolling() with the library's handler dispatcher and its
 * default numThreads=2.
 *
 * <p>Telebof handlers receive Message/CallbackQuery, not Update, so update_id is not available
 * through the public handler API. A recording filter reads the library's own Filter.update object
 * and associates the id by object identity. This is instrumentation only; polling and dispatch stay
 * native.
 */
public final class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);
    private static final Field FILTER_UPDATE = filterUpdateField();
    private static final Map<Object, UpdateMeta> META =
            Collections.synchronizedMap(new IdentityHashMap<>());

    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("telebof");
        BotLifecycle lifecycle = new BotLifecycle(config);
        boolean tuned = config.mode().equals("tuned");
        Limits limits = new Limits(config);

        if (tuned) {
            // There is no safe tuned mode: numThreads>1 hits the shared
            // Request.Builder race, virtual threads hang in OkHttp 5.0.0-alpha.12.
            log.warn("MODE=tuned for Telebof is numThreads=1 (tuned_supported=false)");
        }

        // BotLog logs request/response bodies at INFO. WARNING keeps them out.
        BotLog.setLogLevel(Level.WARNING);

        try {
            int numThreads = tuned ? 1 : config.telebofNumThreads();
            boolean useVirtual =
                    !tuned
                            && Boolean.parseBoolean(
                                    System.getenv().getOrDefault("TELEBOF_VIRTUAL", "false"));
            BotClient bot =
                    new BotClient.Builder(config.token())
                            .localBotApiUrl(config.mockUrl() + "/bot%s/%s")
                            .limit(100)
                            .timeout(config.pollTimeoutSec())
                            .skipOldUpdates(false)
                            .numThreads(numThreads)
                            .useVirtualThread(useVirtual)
                            .build();

            SendFunction sync =
                    limits.sync((chatId, text) -> bot.context.sendMessage(chatId, text).exec());
            AsyncSubmitter async =
                    limits.async(
                            (chatId, text, ok, fail) ->
                                    bot.context
                                            .sendMessage(chatId, text)
                                            .await(
                                                    new AsyncCallback<Message>() {
                                                        @Override
                                                        public void onSuccess(Message message) {
                                                            ok.run();
                                                        }

                                                        @Override
                                                        public void onFailure(Exception exception) {
                                                            fail.accept(exception);
                                                        }
                                                    }));

            // s3 bypasses polling entirely.
            if (config.s3()) {
                lifecycle.start();
                Broadcast.run(config, lifecycle, sync, async);
                return;
            }

            CommonHandler handler = new CommonHandler(config, sync, lifecycle, limits);
            lifecycle.start();
            boolean useFilter = useRecordingFilter(config);

            if (useFilter) {
                bot.onMessage(Main::record, (ctx, message) -> handleMessage(handler, message));
                bot.onEditedMessage(
                        Main::record, (ctx, message) -> handleMessage(handler, message));
                bot.onCallback(Main::record, (ctx, callback) -> handleCallback(handler, callback));
            } else {
                // s1a needs no update_id for correlation: register trivial
                // filters and use a local ordinal, so the recording map and
                // reflection are not on the hot path at all.
                AtomicLong ordinal = new AtomicLong();
                bot.onMessage(
                        filter -> true,
                        (ctx, message) ->
                                handleMessage(
                                        handler,
                                        new UpdateMeta(ordinal.incrementAndGet(), "message"),
                                        message));
                bot.onEditedMessage(
                        filter -> true,
                        (ctx, message) ->
                                handleMessage(
                                        handler,
                                        new UpdateMeta(ordinal.incrementAndGet(), "edited_message"),
                                        message));
                bot.onCallback(
                        filter -> true,
                        (ctx, callback) ->
                                handleCallback(
                                        handler,
                                        new UpdateMeta(ordinal.incrementAndGet(), "callback_query"),
                                        callback));
            }

            bot.startPolling();
            log.info(
                    "polling started (mode={}, filter={}, numThreads={}, virtual={})",
                    config.mode(),
                    useFilter,
                    numThreads,
                    useVirtual);
        } catch (Throwable t) {
            lifecycle.fatal(t);
        }
    }

    private static boolean record(Filter filter) {
        Update update = updateOf(filter);

        if (update == null) {
            return true;
        }

        long id = update.getUpdateId();

        if (update.getMessage() != null) {
            META.put(update.getMessage(), new UpdateMeta(id, "message"));
        }

        if (update.getEditedMessage() != null) {
            META.put(update.getEditedMessage(), new UpdateMeta(id, "edited_message"));
        }

        if (update.getCallbackQuery() != null) {
            META.put(update.getCallbackQuery(), new UpdateMeta(id, "callback_query"));
        }

        return true;
    }

    private static void handleMessage(CommonHandler handler, Message message) {
        handleMessage(handler, takeMeta(message), message);
    }

    private static void handleMessage(CommonHandler handler, UpdateMeta meta, Message message) {
        handler.handle(messageView(meta, message));
    }

    private static void handleCallback(CommonHandler handler, CallbackQuery callback) {
        handleCallback(handler, takeMeta(callback), callback);
    }

    private static void handleCallback(
            CommonHandler handler, UpdateMeta meta, CallbackQuery callback) {
        handler.handle(callbackView(meta, callback));
    }

    /**
     * auto (default): recording filter is off for s1a and on for s1b/s2/s3. on/off force it; the
     * microbenchmark in docs/BOTS_REPORT.md uses this to measure the instrumentation overhead.
     */
    private static boolean useRecordingFilter(BotConfig config) {
        String value =
                System.getenv()
                        .getOrDefault("TELEBOF_FILTER", "auto")
                        .trim()
                        .toLowerCase(Locale.ROOT);
        return switch (value) {
            case "on", "true", "1" -> true;
            case "off", "false", "0" -> false;
            default -> !config.s1a();
        };
    }

    private static UpdateView messageView(UpdateMeta meta, Message message) {
        Long chatId =
                message == null || message.getChat() == null ? null : message.getChat().getId();
        Long fromId =
                message == null || message.getFrom() == null ? null : message.getFrom().getId();
        int textLength =
                message == null || message.getText() == null ? 0 : message.getText().length();
        int entities =
                message == null || message.getEntities() == null ? 0 : message.getEntities().size();
        return new UpdateView(meta.id(), meta.type(), chatId, fromId, textLength, entities);
    }

    private static UpdateView callbackView(UpdateMeta meta, CallbackQuery callback) {
        Message message = callback == null ? null : callback.getMessage();
        Long chatId =
                message == null || message.getChat() == null ? null : message.getChat().getId();
        Long fromId =
                callback == null || callback.getFrom() == null ? null : callback.getFrom().getId();
        int textLength =
                message == null || message.getText() == null ? 0 : message.getText().length();
        int entities =
                message == null || message.getEntities() == null ? 0 : message.getEntities().size();
        return new UpdateView(meta.id(), meta.type(), chatId, fromId, textLength, entities);
    }

    private static UpdateMeta takeMeta(Object key) {
        UpdateMeta meta = META.remove(key);
        return meta == null ? new UpdateMeta(-1L, "other") : meta;
    }

    private static Update updateOf(Filter filter) {
        if (FILTER_UPDATE == null) {
            return null;
        }

        try {
            return (Update) FILTER_UPDATE.get(filter);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    private static Field filterUpdateField() {
        try {
            Field field = Filter.class.getDeclaredField("update");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException e) {
            log.warn("cannot access Filter.update: {}", e.toString());
            return null;
        }
    }

    private record UpdateMeta(long id, String type) {}
}
