package tgbench.prod.pengrad;

import com.pengrad.telegrambot.Callback;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.model.CallbackQuery;
import com.pengrad.telegrambot.model.Document;
import com.pengrad.telegrambot.model.File;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.model.message.MaybeInaccessibleMessage;
import com.pengrad.telegrambot.request.GetFile;
import com.pengrad.telegrambot.request.SendDocument;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.GetFileResponse;
import com.pengrad.telegrambot.response.SendResponse;
import com.pengrad.telegrambot.utility.BotUtils;

import okhttp3.Call;
import okhttp3.ConnectionPool;
import okhttp3.Dispatcher;
import okhttp3.EventListener;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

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
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * pengrad/java-telegram-bot-api 10.4.0 adapter for w3, w4 and w5.
 *
 * <p>w3 forces HTTP/1.1 or advertises HTTP/2 through a tuned {@link OkHttpClient}. w4 uses
 * {@code getFileContent} in bytes mode, {@code getFullFilePath} + a streaming OkHttp read in
 * stream mode, and the patched {@code getFileStream} API in stream-api mode; uploads reuse one
 * buffer. w5 translates {@link SendResponse} 429s into {@link RateLimitHitException} and
 * delegates to {@link RateLimitedSender}.
 */
public final class Main {
    /**
     * The adapter is compiled against pengrad 10.4.0 so it can also run the baseline
     * distribution. The fixed build adds {@code getFileStream(File)}; look it up lazily so the
     * {@code stream-api} file mode works without a second source tree.
     */
    private static final Method GET_FILE_STREAM = findGetFileStream();

    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("prod-pengrad");
        BotLifecycle lifecycle = new BotLifecycle(config);
        Limits limits = new Limits(config);

        try {
            TunedClient tuned = tunedClient(config);
            OkHttpClient httpClient = tuned.client();

            if (tuned.diagnostics() != null) {
                OkHttpDiagnostics diagnostics = tuned.diagnostics();
                lifecycle.addFinishHook(
                        () -> {
                            System.out.println(diagnostics.report(config.botName()));
                            System.out.flush();
                        });
            }

            TelegramBot bot =
                    new TelegramBot.Builder(config.token())
                            .apiUrl(config.mockUrl() + "/bot")
                            .fileApiUrl(config.mockUrl() + "/file/bot")
                            .okHttpClient(httpClient)
                            .build();

            SendFunction rawSync =
                    (chatId, text) -> checkSend(bot.execute(new SendMessage(chatId, text)));
            AsyncSubmitter rawAsync =
                    (chatId, text, ok, fail) ->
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
                                                fail.accept(t);
                                            }
                                        }

                                        @Override
                                        public void onFailure(SendMessage request, IOException e) {
                                            fail.accept(e);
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
                            : new PengradFileSideEffect(config, lifecycle, bot, httpClient);
            WebhookEndpoint endpoint =
                    new WebhookEndpoint(
                            config,
                            handler,
                            config.newHandlerExecutor(),
                            body ->
                                    toView(
                                            BotUtils.parseUpdate(
                                                    new String(body, StandardCharsets.UTF_8))),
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

    private static void checkSend(SendResponse response) throws Exception {
        if (response.isOk()) {
            return;
        }

        if (response.errorCode() == 429) {
            int retryAfter =
                    response.parameters() != null
                                    && response.parameters().retryAfter() != null
                            ? response.parameters().retryAfter()
                            : 1;
            throw new RateLimitHitException(retryAfter);
        }

        throw new IOException(
                "sendMessage ok=false: " + response.errorCode() + " " + response.description());
    }

    private static TunedClient tunedClient(BotConfig config) {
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

        OkHttpDiagnostics diagnostics = null;

        if (config.okhttpEventListener()) {
            diagnostics = new OkHttpDiagnostics(dispatcher);
            builder.eventListener(diagnostics);
        }

        return new TunedClient(builder.build(), diagnostics);
    }

    private record TunedClient(OkHttpClient client, OkHttpDiagnostics diagnostics) {}

    /**
     * EventListener that records how many OkHttp calls and HTTP streams are actually in flight.
     * The counts are independent of the application-level {@code Limits} semaphore, which makes it
     * possible to tell an OkHttp slot leak apart from a permit held until the callback fires.
     */
    private static final class OkHttpDiagnostics extends EventListener {
        private final Dispatcher dispatcher;
        private final AtomicInteger callsInFlight = new AtomicInteger();
        private final AtomicInteger maxCallsInFlight = new AtomicInteger();
        private final AtomicInteger streamsInFlight = new AtomicInteger();
        private final AtomicInteger maxStreamsInFlight = new AtomicInteger();
        private final AtomicInteger maxDispatcherRunning = new AtomicInteger();
        private final AtomicInteger maxDispatcherQueued = new AtomicInteger();
        private final Set<Call> activeCalls = ConcurrentHashMap.newKeySet();
        private final Set<Call> activeStreams = ConcurrentHashMap.newKeySet();

        private OkHttpDiagnostics(Dispatcher dispatcher) {
            this.dispatcher = dispatcher;
        }

        @Override
        public void callStart(Call call) {
            if (activeCalls.add(call)) {
                updateMax(maxCallsInFlight, callsInFlight.incrementAndGet());
            }

            updateMax(maxDispatcherRunning, dispatcher.runningCallsCount());
            updateMax(maxDispatcherQueued, dispatcher.queuedCallsCount());
        }

        @Override
        public void callEnd(Call call) {
            endCall(call);
        }

        @Override
        public void callFailed(Call call, IOException ioe) {
            endCall(call);
        }

        private void endCall(Call call) {
            if (activeStreams.remove(call)) {
                streamsInFlight.decrementAndGet();
            }

            if (activeCalls.remove(call)) {
                callsInFlight.decrementAndGet();
            }
        }

        @Override
        public void requestHeadersStart(Call call) {
            if (activeStreams.add(call)) {
                updateMax(maxStreamsInFlight, streamsInFlight.incrementAndGet());
            }
        }

        @Override
        public void responseBodyEnd(Call call, long byteCount) {
            if (activeStreams.remove(call)) {
                streamsInFlight.decrementAndGet();
            }
        }

        private String report(String botName) {
            return "OKHTTP_DIAG bot="
                    + botName
                    + " maxCallsInFlight="
                    + maxCallsInFlight.get()
                    + " maxStreamsInFlight="
                    + maxStreamsInFlight.get()
                    + " maxDispatcherRunning="
                    + maxDispatcherRunning.get()
                    + " maxDispatcherQueued="
                    + maxDispatcherQueued.get();
        }

        private static void updateMax(AtomicInteger max, int value) {
            int previous;

            while (value > (previous = max.get()) && !max.compareAndSet(previous, value)) {
                // retry
            }
        }
    }

    private static Method findGetFileStream() {
        try {
            return TelegramBot.class.getMethod("getFileStream", File.class);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static InputStream openFileStream(TelegramBot bot, File file) throws IOException {
        if (GET_FILE_STREAM == null) {
            throw new IOException(
                    "pengrad build has no getFileStream(File); "
                            + "use the fixed jar for FILE_MODE=stream-api");
        }
        try {
            return (InputStream) GET_FILE_STREAM.invoke(bot, file);
        } catch (IllegalAccessException e) {
            throw new IOException("cannot call getFileStream(File)", e);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof IOException) throw (IOException) cause;
            if (cause instanceof RuntimeException) throw (RuntimeException) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw new IOException(cause);
        }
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
        Document document = message == null ? null : message.document();
        String documentFileId = document == null ? null : document.fileId();
        Long documentSize = document == null ? null : document.fileSize();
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

    private static final class PengradFileSideEffect implements UpdateSideEffect {
        private final BotConfig config;
        private final BotLifecycle lifecycle;
        private final TelegramBot bot;
        private final OkHttpClient httpClient;
        private final byte[] uploadBuffer;

        private PengradFileSideEffect(
                BotConfig config,
                BotLifecycle lifecycle,
                TelegramBot bot,
                OkHttpClient httpClient) {
            this.config = config;
            this.lifecycle = lifecycle;
            this.bot = bot;
            this.httpClient = httpClient;
            this.uploadBuffer = FileSupport.buffer(config.fileSizeBytes());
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
            GetFileResponse response = bot.execute(new GetFile(fileId));

            if (!response.isOk() || response.file() == null) {
                throw new IOException("getFile failed: " + response.description());
            }

            FileDownloadResult result;

            if (config.streamFiles()) {
                String url = bot.getFullFilePath(response.file());
                Request request = new Request.Builder().url(url).get().build();

                try (Response http = httpClient.newCall(request).execute()) {
                    if (!http.isSuccessful()) {
                        throw new IOException("file download HTTP " + http.code());
                    }

                    ResponseBody body = http.body();

                    if (body == null) {
                        throw new IOException("file download returned an empty body");
                    }

                    try (InputStream input = body.byteStream()) {
                        result = FileSupport.consume(input, new byte[64 * 1024]);
                    }
                }
            } else if (config.streamApiFiles()) {
                try (InputStream input = openFileStream(bot, response.file())) {
                    result = FileSupport.consume(input, new byte[64 * 1024]);
                }
            } else {
                result = FileSupport.digest(bot.getFileContent(response.file()));
            }

            FileSupport.requireSize(result, config.fileSizeBytes());
            lifecycle.addBytesDownloaded(result.bytes());
        }

        private void upload(UpdateView update) throws Exception {
            long chatId = update.chatId() == null ? 1L : update.chatId();
            SendDocument request =
                    new SendDocument(chatId, uploadBuffer)
                            .caption("u" + update.updateId() + ": upload");
            SendResponse response = bot.execute(request);

            if (!response.isOk()) {
                if (response.errorCode() == 429) {
                    int retryAfter =
                            response.parameters() != null
                                            && response.parameters().retryAfter() != null
                                    ? response.parameters().retryAfter()
                                    : 1;
                    throw new RateLimitHitException(retryAfter);
                }

                throw new IOException("sendDocument failed: " + response.description());
            }

            lifecycle.addBytesUploaded(uploadBuffer.length);
        }
    }
}
