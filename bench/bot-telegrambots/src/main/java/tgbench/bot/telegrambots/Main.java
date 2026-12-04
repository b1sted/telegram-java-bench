package tgbench.bot.telegrambots;

import okhttp3.ConnectionPool;
import okhttp3.Dispatcher;
import okhttp3.OkHttpClient;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.longpolling.util.DefaultGetUpdatesGenerator;
import org.telegram.telegrambots.longpolling.util.DefaultLongPollingUpdateConsumer;
import org.telegram.telegrambots.meta.TelegramUrl;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.MaybeInaccessibleMessage;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import tgbench.bot.common.AsyncSubmitter;
import tgbench.bot.common.BotConfig;
import tgbench.bot.common.BotLifecycle;
import tgbench.bot.common.Broadcast;
import tgbench.bot.common.CommonHandler;
import tgbench.bot.common.Limits;
import tgbench.bot.common.SendFunction;
import tgbench.bot.common.UpdateView;

import java.net.URI;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** TelegramBots 10.4.0, naive defaults: DefaultLongPollingUpdateConsumer + OkHttpTelegramClient. */
public final class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("telegrambots");
        BotLifecycle lifecycle = new BotLifecycle(config);
        boolean tuned = config.mode().equals("tuned");
        Limits limits = new Limits(config);

        try {
            TelegramUrl url = telegramUrl(config);
            boolean direct =
                    Boolean.parseBoolean(
                            System.getenv()
                                    .getOrDefault("TELEGRAMBOTS_DIRECT_DISPATCHER", "false"));
            OkHttpClient sendClient =
                    tuned ? tunedClient(config, direct) : (direct ? directClient() : null);
            TelegramClient client =
                    tuned || direct
                            ? new OkHttpTelegramClient(sendClient, config.token(), url)
                            : new OkHttpTelegramClient(config.token(), url);
            SendFunction sync =
                    limits.sync(
                            (chatId, text) ->
                                    client.execute(new SendMessage(Long.toString(chatId), text)));
            AsyncSubmitter async =
                    limits.async(
                            (chatId, text, ok, fail) ->
                                    client.executeAsync(
                                                    new SendMessage(Long.toString(chatId), text))
                                            .whenComplete(
                                                    (result, error) -> {
                                                        if (error != null) {
                                                            fail.accept(error);
                                                        } else {
                                                            ok.run();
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

            // The tuned application uses our executor; the naive one keeps library defaults.
            TelegramBotsLongPollingApplication app =
                    tuned
                            ? new TelegramBotsLongPollingApplication(
                                    tools.jackson.databind.json.JsonMapper::new,
                                    () -> new OkHttpClient.Builder().build())
                            : new TelegramBotsLongPollingApplication();
            // Tuned mode hands updates to our own executor; naive mode handles them inline.
            LongPollingUpdateConsumer consumer;

            if (tuned) {
                consumer =
                        new ExecutorConsumer(
                                handlerExecutor(config), update -> handler.handle(toView(update)));
            } else {
                consumer =
                        new DefaultLongPollingUpdateConsumer() {
                            @Override
                            public void consume(Update update) {
                                handler.handle(toView(update));
                            }
                        };
            }

            app.registerBot(config.token(), () -> url, new DefaultGetUpdatesGenerator(), consumer);
            log.info("registered bot, waiting for updates (mode={})", config.mode());
        } catch (Throwable t) {
            lifecycle.fatal(t);
        }
    }

    /**
     * Diagnostic only: run OkHttp's async call on the calling thread, so {@code
     * executeAsync().get()} does not hand off to a dispatcher thread. Used to isolate the cost of
     * the dispatcher hop in s3 sync d0.
     */
    private static final ExecutorService DIRECT_EXECUTOR =
            new AbstractExecutorService() {
                @Override
                public void execute(Runnable command) {
                    command.run();
                }

                @Override
                public void shutdown() {}

                @Override
                public List<Runnable> shutdownNow() {
                    return List.of();
                }

                @Override
                public boolean isShutdown() {
                    return false;
                }

                @Override
                public boolean isTerminated() {
                    return false;
                }

                @Override
                public boolean awaitTermination(long timeout, TimeUnit unit) {
                    return true;
                }
            };

    private static OkHttpClient tunedClient(BotConfig config, boolean direct) {
        Dispatcher dispatcher = direct ? new Dispatcher(DIRECT_EXECUTOR) : new Dispatcher();
        int limit = config.concurrency() > 0 ? config.concurrency() : 5;
        dispatcher.setMaxRequests(limit);
        dispatcher.setMaxRequestsPerHost(limit);
        return new OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectionPool(new ConnectionPool(limit, 5, TimeUnit.MINUTES))
                .build();
    }

    /** Default client settings, but async calls run on the calling thread. */
    private static OkHttpClient directClient() {
        Dispatcher dispatcher = new Dispatcher(DIRECT_EXECUTOR);
        dispatcher.setMaxRequests(64);
        dispatcher.setMaxRequestsPerHost(5);
        return new OkHttpClient.Builder().dispatcher(dispatcher).build();
    }

    private static ExecutorService handlerExecutor(BotConfig config) {
        if (config.virtualThreads()) {
            return Executors.newVirtualThreadPerTaskExecutor();
        }

        return Executors.newFixedThreadPool(
                config.threads(), Thread.ofPlatform().name("handler-", 0).factory());
    }

    /**
     * Tuned consumer: the library still owns polling, but updates are handed to our fixed or
     * virtual executor instead of the default single thread. Sync {@code execute()} inside
     * OkHttpTelegramClient uses {@code executeAsync().get()}, so sends still pass through the
     * OkHttp Dispatcher and obey maxRequests/maxRequestsPerHost.
     */
    private static final class ExecutorConsumer implements LongPollingUpdateConsumer {
        private final ExecutorService executor;
        private final Consumer<Update> handler;

        private ExecutorConsumer(ExecutorService executor, Consumer<Update> handler) {
            this.executor = executor;
            this.handler = handler;
        }

        @Override
        public void consume(List<Update> updates) {
            for (Update update : updates) {
                executor.execute(() -> handler.accept(update));
            }
        }

        @Override
        public void close() {
            executor.shutdown();
        }
    }

    private static TelegramUrl telegramUrl(BotConfig config) {
        URI uri = URI.create(config.mockUrl());
        int port = uri.getPort();

        if (port < 0) {
            port = "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
        }

        return TelegramUrl.builder().schema(uri.getScheme()).host(uri.getHost()).port(port).build();
    }

    /** Maps the three update shapes present in the corpus to the shared view. */
    private static UpdateView toView(Update update) {
        int idValue = update.getUpdateId() == null ? -1 : update.getUpdateId();
        long updateId = idValue;

        try {
            if (update.hasMessage()) {
                return messageView(updateId, "message", update.getMessage());
            }

            if (update.hasEditedMessage()) {
                return messageView(updateId, "edited_message", update.getEditedMessage());
            }

            if (update.hasCallbackQuery()) {
                CallbackQuery callback = update.getCallbackQuery();
                MaybeInaccessibleMessage message = callback.getMessage();
                Long chatId =
                        message == null || message.getChat() == null
                                ? null
                                : message.getChat().getId();
                Long fromId = callback.getFrom() == null ? null : callback.getFrom().getId();
                int textLength = 0;
                int entities = 0;

                if (message instanceof Message textMessage) {
                    textLength = textMessage.getText() == null ? 0 : textMessage.getText().length();
                    entities =
                            textMessage.getEntities() == null
                                    ? 0
                                    : textMessage.getEntities().size();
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
        Long chatId =
                message == null || message.getChat() == null ? null : message.getChat().getId();
        Long fromId =
                message == null || message.getFrom() == null ? null : message.getFrom().getId();
        int textLength =
                message == null || message.getText() == null ? 0 : message.getText().length();
        int entities =
                message == null || message.getEntities() == null ? 0 : message.getEntities().size();
        return new UpdateView(updateId, type, chatId, fromId, textLength, entities);
    }
}
