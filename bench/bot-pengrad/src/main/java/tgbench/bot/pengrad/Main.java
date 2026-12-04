package tgbench.bot.pengrad;

import com.pengrad.telegrambot.Callback;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.model.CallbackQuery;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.model.message.MaybeInaccessibleMessage;
import com.pengrad.telegrambot.request.GetUpdates;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.SendResponse;

import okhttp3.ConnectionPool;
import okhttp3.Dispatcher;
import okhttp3.OkHttpClient;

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

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** pengrad/java-telegram-bot-api 10.4.0, naive defaults: setUpdatesListener. */
public final class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("pengrad");
        BotLifecycle lifecycle = new BotLifecycle(config);
        boolean tuned = config.mode().equals("tuned");
        Limits limits = new Limits(config);

        try {
            TelegramBot.Builder builder =
                    new TelegramBot.Builder(config.token())
                            .apiUrl(config.mockUrl() + "/bot")
                            .fileApiUrl(config.mockUrl() + "/file/bot");

            if (tuned) {
                builder.okHttpClient(tunedClient(config));
            }

            TelegramBot bot = builder.build();

            SendFunction sync =
                    limits.sync(
                            (chatId, text) -> {
                                SendResponse response = bot.execute(new SendMessage(chatId, text));

                                if (!response.isOk()) {
                                    throw new IOException(
                                            "sendMessage ok=false: " + response.description());
                                }
                            });
            AsyncSubmitter async =
                    limits.async(
                            (chatId, text, ok, fail) ->
                                    bot.execute(
                                            new SendMessage(chatId, text),
                                            new Callback<SendMessage, SendResponse>() {
                                                @Override
                                                public void onResponse(
                                                        SendMessage request,
                                                        SendResponse response) {
                                                    if (response.isOk()) {
                                                        ok.run();
                                                    } else {
                                                        fail.accept(
                                                                new IOException(
                                                                        "sendMessage ok=false: "
                                                                                + response
                                                                                        .description()));
                                                    }
                                                }

                                                @Override
                                                public void onFailure(
                                                        SendMessage request, IOException e) {
                                                    fail.accept(e);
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
            GetUpdates getUpdates = new GetUpdates().limit(100).timeout(config.pollTimeoutSec());

            if (tuned) {
                ExecutorService handlers = handlerExecutor(config);
                bot.setUpdatesListener(
                        updates -> {
                            // The listener only hands updates off; polling must not wait
                            // for the 50 ms DB delay of the handler.
                            for (Update update : updates) {
                                handlers.execute(() -> handler.handle(toView(update)));
                            }

                            return UpdatesListener.CONFIRMED_UPDATES_ALL;
                        },
                        e -> log.warn("updates listener error: {}", e.toString()),
                        getUpdates);
            } else {
                bot.setUpdatesListener(
                        updates -> {
                            for (Update update : updates) {
                                handler.handle(toView(update));
                            }

                            return UpdatesListener.CONFIRMED_UPDATES_ALL;
                        },
                        e -> log.warn("updates listener error: {}", e.toString()),
                        getUpdates);
            }

            log.info("listener installed, waiting for updates (mode={})", config.mode());
        } catch (Throwable t) {
            lifecycle.fatal(t);
        }
    }

    private static OkHttpClient tunedClient(BotConfig config) {
        Dispatcher dispatcher = new Dispatcher();
        int limit = config.concurrency() > 0 ? config.concurrency() : 5;
        dispatcher.setMaxRequests(limit);
        dispatcher.setMaxRequestsPerHost(limit);
        return new OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectionPool(new ConnectionPool(limit, 5, TimeUnit.MINUTES))
                .build();
    }

    private static ExecutorService handlerExecutor(BotConfig config) {
        if (config.virtualThreads()) {
            return Executors.newVirtualThreadPerTaskExecutor();
        }

        return Executors.newFixedThreadPool(
                config.threads(), Thread.ofPlatform().name("handler-", 0).factory());
    }

    /** Maps the three update shapes present in the corpus to the shared view. */
    private static UpdateView toView(Update update) {
        int idValue = update.updateId() == null ? -1 : update.updateId();
        long updateId = idValue;

        try {
            if (update.message() != null) {
                return messageView(updateId, "message", update.message());
            }

            if (update.editedMessage() != null) {
                return messageView(updateId, "edited_message", update.editedMessage());
            }

            if (update.callbackQuery() != null) {
                CallbackQuery callback = update.callbackQuery();
                MaybeInaccessibleMessage message = callback.maybeInaccessibleMessage();
                Long chatId =
                        message == null || message.chat() == null ? null : message.chat().id();
                Long fromId = callback.from() == null ? null : callback.from().id();
                int textLength = 0;
                int entities = 0;

                if (message instanceof Message textMessage) {
                    textLength = textMessage.text() == null ? 0 : textMessage.text().length();
                    entities = textMessage.entities() == null ? 0 : textMessage.entities().length;
                }

                return new UpdateView(
                        updateId, "callback_query", chatId, fromId, textLength, entities);
            }
        } catch (Throwable t) {
            log.warn("cannot map update {}: {}", updateId, t.toString());
        }

        return new UpdateView(updateId, "other", null, null, 0, 0);
    }

    private static UpdateView messageView(long updateId, String type, Message message) {
        Long chatId = message == null || message.chat() == null ? null : message.chat().id();
        Long fromId = message == null || message.from() == null ? null : message.from().id();
        int textLength = message == null || message.text() == null ? 0 : message.text().length();
        int entities =
                message == null || message.entities() == null ? 0 : message.entities().length;
        return new UpdateView(updateId, type, chatId, fromId, textLength, entities);
    }
}
