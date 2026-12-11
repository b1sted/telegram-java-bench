package tgbench.prod.webhook.pengrad;

import com.pengrad.telegrambot.Callback;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.model.CallbackQuery;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.model.message.MaybeInaccessibleMessage;
import com.pengrad.telegrambot.request.GetFile;
import com.pengrad.telegrambot.request.SendDocument;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.GetFileResponse;
import com.pengrad.telegrambot.response.SendResponse;
import com.pengrad.telegrambot.utility.BotUtils;

import okhttp3.ConnectionPool;
import okhttp3.Dispatcher;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;

import tgbench.prod.common.AsyncSubmitter;
import tgbench.prod.common.BotConfig;
import tgbench.prod.common.BotLifecycle;
import tgbench.prod.common.CommonHandler;
import tgbench.prod.common.Limits;
import tgbench.prod.common.RateLimitedException;
import tgbench.prod.common.RetrySupport;
import tgbench.prod.common.SendFunction;
import tgbench.prod.common.UpdateSideEffect;
import tgbench.prod.common.UpdateView;
import tgbench.prod.common.WebhookEndpoint;
import tgbench.prod.common.WebhookServer;
import tgbench.prod.common.WebhookServers;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * pengrad/java-telegram-bot-api 10.4.0 webhook adapter.
 *
 * <p>The library has no webhook server, so all four engines from prod-common are usable:
 * {@code javalin}, {@code tomcat} (fixed platform pool), {@code tomcat-vt} (virtual threads) and
 * {@code netty} (pure Netty). The synchronous and asynchronous send paths both take a
 * {@link Semaphore} sized by {@code CONCURRENCY} around {@code bot.execute}; this is the
 * library-specific back-pressure required by the benchmark.
 */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("webhook-pengrad");
        BotLifecycle lifecycle = new BotLifecycle(config);
        Limits limits = new Limits(config);
        Semaphore sendSemaphore =
                config.concurrency() > 0 ? new Semaphore(config.concurrency(), true) : null;

        try {
            TelegramBot bot =
                    new TelegramBot.Builder(config.token())
                            .apiUrl(config.mockUrl() + "/bot")
                            .fileApiUrl(config.mockUrl() + "/file/bot")
                            .okHttpClient(tunedClient(config))
                            .build();

            SendFunction rawSync =
                    (chatId, text) -> {
                        acquire(sendSemaphore);

                        try {
                            checkSend(bot.execute(new SendMessage(chatId, text)));
                        } finally {
                            release(sendSemaphore);
                        }
                    };
            SendFunction sync = limits.sync(RetrySupport.wrap(config, lifecycle, rawSync));
            AsyncSubmitter rawAsync =
                    (chatId, text, ok, fail) -> {
                        acquire(sendSemaphore);
                        boolean handedOff = false;

                        try {
                            bot.execute(
                                    new SendMessage(chatId, text),
                                    new Callback<SendMessage, SendResponse>() {
                                        @Override
                                        public void onResponse(
                                                SendMessage request, SendResponse response) {
                                            try {
                                                checkSend(response);
                                                ok.run();
                                            } catch (Throwable t) {
                                                recordRateLimit(lifecycle, t);
                                                fail.accept(t);
                                            } finally {
                                                release(sendSemaphore);
                                            }
                                        }

                                        @Override
                                        public void onFailure(SendMessage request, IOException e) {
                                            try {
                                                fail.accept(e);
                                            } finally {
                                                release(sendSemaphore);
                                            }
                                        }
                                    });
                            handedOff = true;
                        } finally {
                            if (!handedOff) {
                                release(sendSemaphore);
                            }
                        }
                    };
            AsyncSubmitter async = limits.async(rawAsync);
            CommonHandler handler = new CommonHandler(config, sync, lifecycle, limits);
            UpdateSideEffect sideEffect =
                    config.fileOp().equals("none")
                            ? null
                            : new PengradFileSideEffect(config, lifecycle, bot);

            lifecycle.start();
            WebhookEndpoint endpoint =
                    new WebhookEndpoint(
                            config,
                            handler,
                            config.newHandlerExecutor(),
                            body ->
                                    toView(
                                            BotUtils.parseUpdate(
                                                    new String(body, StandardCharsets.UTF_8))),
                            sideEffect,
                            stream ->
                                    toView(
                                            BotUtils.GSON.fromJson(
                                                    new InputStreamReader(
                                                            stream, StandardCharsets.UTF_8),
                                                    Update.class)));
            WebhookServer server = WebhookServers.create(config, endpoint);
            server.start();

            System.out.printf(
                    "WEBHOOK_READY bot=%s engine=%s port=%d path=%s ack=%s scenario=%s%n",
                    config.botName(),
                    config.webhookEngine(),
                    config.webhookPort(),
                    config.webhookPath(),
                    config.webhookAckMode(),
                    config.scenario());
            System.out.flush();
        } catch (Throwable t) {
            lifecycle.fatal(t);
        }
    }

    private static void checkSend(SendResponse response)
            throws IOException, RateLimitedException {
        if (!response.isOk()) {
            if (response.errorCode() == 429) {
                int retryAfter =
                        response.parameters() != null
                                        && response.parameters().retryAfter() != null
                                ? response.parameters().retryAfter()
                                : 1;
                throw new RateLimitedException(retryAfter);
            }

            throw new IOException(
                    "sendMessage ok=false: " + response.errorCode() + " " + response.description());
        }
    }

    private static void recordRateLimit(BotLifecycle lifecycle, Throwable error) {
        if (RetrySupport.isRateLimit(error)) {
            lifecycle.recordRateLimited();
        }
    }

    private static void acquire(Semaphore semaphore) throws InterruptedException {
        if (semaphore != null) {
            semaphore.acquire();
        }
    }

    private static void release(Semaphore semaphore) {
        if (semaphore != null) {
            semaphore.release();
        }
    }

    private static OkHttpClient tunedClient(BotConfig config) {
        Dispatcher dispatcher = new Dispatcher();
        int limit = config.concurrency() > 0 ? config.concurrency() : 64;
        dispatcher.setMaxRequests(limit);
        dispatcher.setMaxRequestsPerHost(limit);
        OkHttpClient.Builder builder =
                new OkHttpClient.Builder()
                        .dispatcher(dispatcher)
                        .connectionPool(new ConnectionPool(limit, 5, TimeUnit.MINUTES));

        if (config.httpProtocol().equals("h1")) {
            builder.protocols(List.of(Protocol.HTTP_1_1));
        } else {
            builder.protocols(List.of(Protocol.HTTP_2, Protocol.HTTP_1_1));
        }

        return builder.build();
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
            // Fall through to the "other" view; the shared handler will report the error.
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

    /**
     * pengrad can override both the method and file base URLs, so both file directions work.
     * {@code FILE_MODE=stream} uses the URL returned by {@code getFullFilePath}; the default
     * {@code bytes} path uses {@code getFileContent}.
     */
    private static final class PengradFileSideEffect implements UpdateSideEffect {
        private final BotConfig config;
        private final BotLifecycle lifecycle;
        private final TelegramBot bot;

        private PengradFileSideEffect(
                BotConfig config, BotLifecycle lifecycle, TelegramBot bot) {
            this.config = config;
            this.lifecycle = lifecycle;
            this.bot = bot;
        }

        @Override
        public void accept(UpdateView update) throws Exception {
            if (config.fileDownload()) {
                download();
            } else if (config.fileUpload()) {
                upload(update.chatId() == null ? 1L : update.chatId());
            }
        }

        private void download() throws Exception {
            GetFileResponse response =
                    bot.execute(new GetFile("prod-file-" + config.fileSizeBytes()));

            if (!response.isOk() || response.file() == null) {
                throw new IOException("getFile failed: " + response.description());
            }

            if (config.streamFiles()) {
                URLConnection connection =
                        java.net.URI.create(bot.getFullFilePath(response.file()))
                                .toURL()
                                .openConnection();
                long total = 0L;

                try (InputStream input = connection.getInputStream()) {
                    byte[] buffer = new byte[64 * 1024];
                    int read;

                    while ((read = input.read(buffer)) >= 0) {
                        total += read;
                    }
                }

                lifecycle.addBytesDownloaded(total);
            } else {
                byte[] content = bot.getFileContent(response.file());
                lifecycle.addBytesDownloaded(content.length);
            }
        }

        private void upload(long chatId) throws Exception {
            long size = config.fileSizeBytes();

            if (size > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("FILE_SIZE_BYTES is too large for pengrad");
            }

            byte[] file = new byte[(int) size];
            SendResponse response = bot.execute(new SendDocument(chatId, file));

            if (!response.isOk()) {
                throw new IOException("sendDocument failed: " + response.description());
            }

            lifecycle.addBytesUploaded(file.length);
        }
    }
}
