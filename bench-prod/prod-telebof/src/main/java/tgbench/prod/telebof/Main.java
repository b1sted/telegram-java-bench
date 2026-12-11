package tgbench.prod.telebof;

import com.google.gson.Gson;

import io.github.natanimn.telebof.BotClient;
import io.github.natanimn.telebof.BotContext;
import io.github.natanimn.telebof.async.AsyncCallback;
import io.github.natanimn.telebof.exceptions.TelegramApiException;
import io.github.natanimn.telebof.log.BotLog;
import io.github.natanimn.telebof.types.media_and_service.Document;
import io.github.natanimn.telebof.types.media_and_service.File;
import io.github.natanimn.telebof.types.media_and_service.ResponseParameters;
import io.github.natanimn.telebof.types.updates.CallbackQuery;
import io.github.natanimn.telebof.types.updates.Message;
import io.github.natanimn.telebof.types.updates.Update;

import okhttp3.ConnectionPool;
import okhttp3.Dispatcher;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import tgbench.prod.common.AsyncSubmitter;
import tgbench.prod.common.BotConfig;
import tgbench.prod.common.BotLifecycle;
import tgbench.prod.common.Broadcast;
import tgbench.prod.common.ChatDistributor;
import tgbench.prod.common.CommonHandler;
import tgbench.prod.common.FileDownloadResult;
import tgbench.prod.common.FileSupport;
import tgbench.prod.common.Limits;
import tgbench.prod.common.RateLimitHitException;
import tgbench.prod.common.RateLimitWorkload;
import tgbench.prod.common.RateLimitedSender;
import tgbench.prod.common.SendFunction;
import tgbench.prod.common.UpdateSideEffect;
import tgbench.prod.common.UpdateView;
import tgbench.prod.common.WebhookEndpoint;
import tgbench.prod.common.WebhookServer;
import tgbench.prod.common.WebhookServers;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Telebof 2.3.0 adapter for w3, w4 and w5.
 *
 * <p>Telebof builds its OkHttp client inside {@code Api}. The adapter installs a tuned client by
 * reflection when possible; if the runtime forbids it, the library default is used and the request
 * still works. File downloads always go through {@code MOCK_URL/file/bot...} because Telebof's
 * {@code FILE_URL} is hard-coded to {@code api.telegram.org}. Uploads reuse one temporary file
 * created from the shared buffer.
 */
public final class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("prod-telebof");
        BotLifecycle lifecycle = new BotLifecycle(config);
        Limits limits = new Limits(config);
        Gson gson = new Gson();

        BotLog.setLogLevel(Level.WARNING);

        try {
            BotClient bot =
                    new BotClient.Builder(config.token())
                            .localBotApiUrl(config.mockUrl() + "/bot%s/%s")
                            .skipOldUpdates(false)
                            .numThreads(config.threads() > 0 ? config.threads() : 1)
                            .useVirtualThread(config.virtualThreads())
                            .build();
            installTunedClient(bot, tunedClient(config));

            SendFunction rawSync =
                    (chatId, text) -> sendSync(bot.context, chatId, text);
            AsyncSubmitter rawAsync =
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
                                                    fail.accept(translate(exception));
                                                }
                                            });
            SendFunction sync = limits.sync(rawSync);

            lifecycle.start();

            if (config.sendCount() > 0 && !config.fileDownload() && !config.fileUpload()) {
                if (config.scenario().equals("w5")) {
                    try (RateLimitedSender sender =
                            new RateLimitedSender(config, lifecycle, rawSync)) {
                        RateLimitWorkload.run(config, lifecycle, sender, rawAsync);
                    }
                } else {
                    AsyncSubmitter async = limits.async(rawAsync);
                    Broadcast.run(config, lifecycle, sync, async);
                }

                return;
            }

            SendFunction reply;
            RateLimitedSender rateLimited = null;

            if (config.scenario().equals("w5")) {
                rateLimited = new RateLimitedSender(config, lifecycle, rawSync);
                reply = new ChatDistributor(rateLimited);
            } else if (config.fileUpload()) {
                reply = (chatId, text) -> {};
            } else {
                reply = sync;
            }

            CommonHandler handler = new CommonHandler(config, reply, lifecycle, limits);
            UpdateSideEffect sideEffect =
                    config.fileOp().equals("none")
                            ? null
                            : new TelebofFileSideEffect(config, lifecycle, bot, tunedClient(config));
            WebhookEndpoint endpoint =
                    new WebhookEndpoint(
                            config,
                            handler,
                            config.newHandlerExecutor(),
                            body ->
                                    toView(
                                            gson.fromJson(
                                                    new String(body, StandardCharsets.UTF_8),
                                                    Update.class)),
                            sideEffect);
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

    private static void sendSync(BotContext context, long chatId, String text) throws Exception {
        try {
            context.sendMessage(chatId, text).exec();
        } catch (Throwable t) {
            throw translate(t);
        }
    }

    private static Exception translate(Throwable error) {
        Throwable current = error;

        while (current != null) {
            if (current instanceof TelegramApiException api) {
                ResponseParameters parameters = api.getParameters();
                boolean rateLimited =
                        (parameters != null && parameters.getRetryAfter() != null)
                                || (api.getMessage() != null
                                        && api.getMessage().contains("Too Many Requests"));
                boolean code429 =
                        api.getErrorCode() != null
                                && (api.getErrorCode() == 429 || api.getErrorCode() == 420);

                if (rateLimited || code429) {
                    int retryAfter =
                            parameters != null && parameters.getRetryAfter() != null
                                    ? parameters.getRetryAfter()
                                    : 1;
                    return new RateLimitHitException(retryAfter);
                }

                return api;
            }

            current = current.getCause();
        }

        if (error instanceof Exception exception) {
            return exception;
        }

        return new IOException(String.valueOf(error));
    }

    private static OkHttpClient tunedClient(BotConfig config) {
        Dispatcher dispatcher = new Dispatcher();
        int limit = config.concurrency() > 0 ? config.concurrency() : 64;
        int perHost = config.maxRequestsPerHost() > 0
                ? config.maxRequestsPerHost()
                : limit;
        dispatcher.setMaxRequests(Math.max(limit, perHost));
        dispatcher.setMaxRequestsPerHost(perHost);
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

    /** Best-effort replacement of Telebof's internal OkHttp client. */
    private static void installTunedClient(BotClient bot, OkHttpClient client) {
        try {
            Field apiField = BotContext.class.getDeclaredField("api");
            apiField.setAccessible(true);
            Object api = apiField.get(bot.context);
            Field clientField = api.getClass().getDeclaredField("client");
            clientField.setAccessible(true);
            clientField.set(api, client);
        } catch (ReflectiveOperationException | RuntimeException e) {
            log.warn("cannot install tuned OkHttp client into Telebof: {}", e.toString());
        }
    }

    /** Maps the three update shapes present in the corpus to the shared view. */
    private static UpdateView toView(Update update) {
        if (update == null) {
            return new UpdateView(-1L, "other", null, null, 0, 0);
        }

        long updateId = update.getUpdateId();

        try {
            if (update.getMessage() != null) {
                return messageView(updateId, "message", update.getMessage());
            }

            if (update.getEditedMessage() != null) {
                return messageView(updateId, "edited_message", update.getEditedMessage());
            }

            if (update.getCallbackQuery() != null) {
                CallbackQuery callback = update.getCallbackQuery();
                Message message = callback.getMessage();
                Long chatId =
                        message == null || message.getChat() == null
                                ? null
                                : message.getChat().getId();
                Long fromId = callback.getFrom() == null ? null : callback.getFrom().getId();
                int textLength =
                        message == null || message.getText() == null
                                ? 0
                                : message.getText().length();
                int entities =
                        message == null || message.getEntities() == null
                                ? 0
                                : message.getEntities().size();
                return new UpdateView(
                        updateId, "callback_query", chatId, fromId, textLength, entities);
            }
        } catch (Throwable t) {
            // Fall through to the "other" view; the shared handler will report the error.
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
        Document document = message == null ? null : message.getDocument();
        String documentFileId = document == null ? null : document.getFileId();
        Long documentSize = document == null ? null : document.getFileSize();
        return new UpdateView(
                updateId,
                type,
                chatId,
                fromId,
                textLength,
                entities,
                documentFileId,
                documentSize);
    }

    private static final class TelebofFileSideEffect implements UpdateSideEffect {
        private final BotConfig config;
        private final BotLifecycle lifecycle;
        private final BotClient bot;
        private final OkHttpClient httpClient;
        private final Path uploadFile;

        private TelebofFileSideEffect(
                BotConfig config,
                BotLifecycle lifecycle,
                BotClient bot,
                OkHttpClient httpClient)
                throws IOException {
            this.config = config;
            this.lifecycle = lifecycle;
            this.bot = bot;
            this.httpClient = httpClient;
            this.uploadFile = Files.createTempFile("prod-telebof-upload-", ".bin");
            this.uploadFile.toFile().deleteOnExit();
            Files.write(uploadFile, FileSupport.buffer(config.fileSizeBytes()));
        }

        @Override
        public void accept(UpdateView update) throws Exception {
            if (config.fileDownload()) {
                download(update);
            } else if (config.fileUpload()) {
                upload(update);
            }
        }

        private void download(UpdateView update) throws Exception {
            String fileId =
                    update.documentFileId() == null
                            ? "prod-file-" + config.fileSizeBytes()
                            : update.documentFileId();
            File file;

            try {
                file = bot.context.getFile(fileId).exec();
            } catch (Throwable t) {
                throw translate(t);
            }

            if (file == null || file.getFilePath() == null || file.getFilePath().isBlank()) {
                throw new IOException("getFile returned no file_path");
            }

            String url =
                    config.mockUrl()
                            + "/file/bot"
                            + config.token()
                            + "/"
                            + file.getFilePath();
            Request request = new Request.Builder().url(url).get().build();
            FileDownloadResult result;

            try (Response http = httpClient.newCall(request).execute()) {
                if (!http.isSuccessful()) {
                    throw new IOException("file download HTTP " + http.code());
                }

                ResponseBody body = http.body();

                if (body == null) {
                    throw new IOException("file download returned an empty body");
                }

                if (config.streamFiles()) {
                    try (InputStream input = body.byteStream()) {
                        result = FileSupport.consume(input, new byte[64 * 1024]);
                    }
                } else {
                    result = FileSupport.digest(body.bytes());
                }
            }

            FileSupport.requireSize(result, config.fileSizeBytes());
            lifecycle.addBytesDownloaded(result.bytes());
        }

        private void upload(UpdateView update) throws Exception {
            long chatId = update.chatId() == null ? 1L : update.chatId();

            try {
                bot.context
                        .sendDocument(chatId, uploadFile.toFile())
                        .caption("u" + update.updateId() + ": upload")
                        .exec();
            } catch (Throwable t) {
                throw translate(t);
            }

            lifecycle.addBytesUploaded(Files.size(uploadFile));
        }
    }
}
