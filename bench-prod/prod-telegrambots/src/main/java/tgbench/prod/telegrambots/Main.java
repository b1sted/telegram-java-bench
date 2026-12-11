package tgbench.prod.telegrambots;

import okhttp3.Call;
import okhttp3.ConnectionPool;
import okhttp3.Dispatcher;
import okhttp3.EventListener;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.meta.TelegramUrl;
import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.methods.send.SendDocument;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Document;
import org.telegram.telegrambots.meta.api.objects.File;
import org.telegram.telegrambots.meta.api.objects.InputFile;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.MaybeInaccessibleMessage;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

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

import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * TelegramBots 10.4.0 adapter for w3, w4 and w5.
 *
 * <p>w3 configures the outbound OkHttp client for HTTP/1.1 or HTTP/2. w4 still calls {@code
 * GetFile} through the library, but downloads from the mock's {@code /file/bot} base because the
 * library's {@code File.getFileUrl} is hard-coded to {@code api.telegram.org}. w5 translates
 * {@link TelegramApiRequestException} 429s into {@link RateLimitHitException}.
 */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("prod-telegrambots");
        BotLifecycle lifecycle = new BotLifecycle(config);
        Limits limits = new Limits(config);
        JsonMapper json = new JsonMapper();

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

            TelegramUrl url = telegramUrl(config);
            TelegramClient client =
                    new OkHttpTelegramClient(httpClient, config.token(), url);
            SendFunction rawSync =
                    (chatId, text) -> checkSend(() -> client.execute(
                            new SendMessage(Long.toString(chatId), text)));
            AsyncSubmitter rawAsync =
                    (chatId, text, ok, fail) ->
                            client.executeAsync(
                                            new SendMessage(Long.toString(chatId), text))
                                    .whenComplete(
                                            (result, error) -> {
                                                if (error != null) {
                                                    fail.accept(translate(error));
                                                } else {
                                                    ok.run();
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
                            : new TelegramBotsFileSideEffect(
                                    config, lifecycle, client, httpClient);
            WebhookEndpoint endpoint =
                    new WebhookEndpoint(
                            config,
                            handler,
                            config.newHandlerExecutor(),
                            body -> toView(parse(json, body)),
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

    private static Update parse(JsonMapper json, byte[] body) {
        try {
            return json.readValue(body, Update.class);
        } catch (Throwable t) {
            throw new IllegalArgumentException("cannot parse update", t);
        }
    }

    private static void checkSend(SendAction action) throws Exception {
        try {
            action.run();
        } catch (Throwable t) {
            throw translate(t);
        }
    }

    private static Exception translate(Throwable error) {
        Throwable current = error;

        while (current != null) {
            if (current instanceof TelegramApiRequestException api) {
                if (api.getErrorCode() != null && api.getErrorCode() == 429) {
                    int retryAfter =
                            api.getParameters() != null
                                            && api.getParameters().getRetryAfter() != null
                                    ? api.getParameters().getRetryAfter()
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

    private static TelegramUrl telegramUrl(BotConfig config) {
        URI uri = URI.create(config.mockUrl());
        int port = uri.getPort();

        if (port < 0) {
            port = "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
        }

        return TelegramUrl.builder()
                .schema(uri.getScheme())
                .host(uri.getHost())
                .port(port)
                .build();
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

    private static final class TelegramBotsFileSideEffect implements UpdateSideEffect {
        private final BotConfig config;
        private final BotLifecycle lifecycle;
        private final TelegramClient client;
        private final OkHttpClient httpClient;
        private final byte[] uploadBuffer;

        private TelegramBotsFileSideEffect(
                BotConfig config,
                BotLifecycle lifecycle,
                TelegramClient client,
                OkHttpClient httpClient) {
            this.config = config;
            this.lifecycle = lifecycle;
            this.client = client;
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
            File file = checkSendFile(() -> client.execute(new GetFile(fileId)));

            if (file.getFilePath() == null || file.getFilePath().isBlank()) {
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
            SendDocument request =
                    new SendDocument(
                            Long.toString(chatId),
                            new InputFile(new ByteArrayInputStream(uploadBuffer), "bench.bin"));
            request.setCaption("u" + update.updateId() + ": upload");
            checkSend(() -> client.execute(request));
            lifecycle.addBytesUploaded(uploadBuffer.length);
        }
    }

    @FunctionalInterface
    private interface SendAction {
        void run() throws TelegramApiException;
    }

    @FunctionalInterface
    private interface FileAction {
        File run() throws TelegramApiException;
    }

    private static File checkSendFile(FileAction action) throws Exception {
        try {
            return action.run();
        } catch (Throwable t) {
            throw translate(t);
        }
    }
}
