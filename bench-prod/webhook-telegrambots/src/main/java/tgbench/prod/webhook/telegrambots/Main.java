package tgbench.prod.webhook.telegrambots;

import okhttp3.ConnectionPool;
import okhttp3.Dispatcher;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;

import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.meta.TelegramUrl;
import org.telegram.telegrambots.meta.api.methods.botapimethods.BotApiMethod;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.MaybeInaccessibleMessage;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import org.telegram.telegrambots.webhook.TelegramBotsWebhookApplication;
import org.telegram.telegrambots.webhook.WebhookOptions;

import tgbench.prod.common.AsyncSubmitter;
import tgbench.prod.common.BotConfig;
import tgbench.prod.common.BotLifecycle;
import tgbench.prod.common.CommonHandler;
import tgbench.prod.common.Limits;
import tgbench.prod.common.RetrySupport;
import tgbench.prod.common.SendFunction;
import tgbench.prod.common.UpdateView;

import java.net.URI;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * TelegramBots 10.4.0 webhook adapter.
 *
 * <p>Real library constraints, kept explicit here:
 *
 * <ul>
 *   <li>{@code TelegramBotsWebhookApplication} owns a Javalin/Jetty server. {@link WebhookOptions}
 *       exposes only the port and the TLS keystore, so the Jetty thread pool cannot be sized from
 *       this benchmark. {@code ACK_MODE=async} therefore hands work to our executor; sync mode uses
 *       whatever Jetty provides.
 *   <li>{@code ACK_MODE=reply} is the library's native path: {@code consumeUpdate} returns a
 *       {@link BotApiMethod} and the library serializes it into the 200 response. This is the only
 *       mode where the library produces an inline reply body.
 *   <li>The webhook application has no hook for {@code X-Telegram-Bot-Api-Secret-Token}, so this
 *       adapter cannot reject a wrong secret the way the baseline does.
 *   <li>File downloads are not usable against the mock: {@code File.getFileUrl} hard-codes
 *       {@code https://api.telegram.org/file/...}. Uploads go through the normal client and are
 *       possible, but the webhook scenarios w1/w2 do not need them.
 * </ul>
 */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("webhook-telegrambots");
        BotLifecycle lifecycle = new BotLifecycle(config);
        Limits limits = new Limits(config);

        try {
            TelegramUrl url = telegramUrl(config);
            TelegramClient client =
                    new OkHttpTelegramClient(tunedClient(config), config.token(), url);
            SendFunction rawSync =
                    (chatId, text) ->
                            client.execute(new SendMessage(Long.toString(chatId), text));
            SendFunction sync = limits.sync(RetrySupport.wrap(config, lifecycle, rawSync));
            AsyncSubmitter rawAsync =
                    (chatId, text, ok, fail) ->
                            client.executeAsync(
                                            new SendMessage(Long.toString(chatId), text))
                                    .whenComplete(
                                            (result, error) -> {
                                                if (error != null) {
                                                    if (RetrySupport.isRateLimit(error)) {
                                                        lifecycle.recordRateLimited();
                                                    }

                                                    fail.accept(error);
                                                } else {
                                                    ok.run();
                                                }
                                            });
            AsyncSubmitter async = limits.async(rawAsync);
            CommonHandler handler = new CommonHandler(config, sync, lifecycle, limits);
            ExecutorService executor = config.newHandlerExecutor();

            Function<Update, BotApiMethod<?>> updateHandler;

            if (config.webhookReply()) {
                updateHandler =
                        update -> {
                            CommonHandler.Reply reply = handler.handleInline(toView(update));

                            if (reply == null) {
                                return null;
                            }

                            return new SendMessage(
                                    Long.toString(reply.chatId()), reply.text());
                        };
            } else if (config.webhookAsync()) {
                updateHandler =
                        update -> {
                            executor.execute(() -> handler.handle(toView(update)));
                            return null;
                        };
            } else {
                updateHandler =
                        update -> {
                            handler.handle(toView(update));
                            return null;
                        };
            }

            lifecycle.start();
            TelegramBotsWebhookApplication app =
                    new TelegramBotsWebhookApplication(
                            WebhookOptions.builder().port(config.webhookPort()).build());
            app.registerBot(config.webhookPath(), updateHandler, null, null);

            System.out.printf(
                    "WEBHOOK_READY bot=%s engine=telegrambots-javalin port=%d path=%s ack=%s"
                            + " scenario=%s%n",
                    config.botName(),
                    config.webhookPort(),
                    config.webhookPath(),
                    config.webhookAckMode(),
                    config.scenario());
            System.out.flush();
        } catch (Throwable t) {
            lifecycle.fatal(t);
        }
    }

    /**
     * The library's webhook server is Javalin and its pool is not configurable through
     * WebhookOptions. The outbound client is fully configurable, so the send side still respects
     * CONCURRENCY and the requested HTTP protocol.
     */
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
        return new UpdateView(updateId, type, chatId, fromId, textLength, entities);
    }
}
