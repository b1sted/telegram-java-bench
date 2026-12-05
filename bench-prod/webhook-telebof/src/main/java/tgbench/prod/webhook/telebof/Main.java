package tgbench.prod.webhook.telebof;

import com.google.gson.Gson;

import io.github.natanimn.telebof.BotClient;
import io.github.natanimn.telebof.async.AsyncCallback;
import io.github.natanimn.telebof.log.BotLog;
import io.github.natanimn.telebof.types.updates.CallbackQuery;
import io.github.natanimn.telebof.types.updates.Message;
import io.github.natanimn.telebof.types.updates.Update;

import tgbench.prod.common.AsyncSubmitter;
import tgbench.prod.common.BotConfig;
import tgbench.prod.common.BotLifecycle;
import tgbench.prod.common.CommonHandler;
import tgbench.prod.common.Limits;
import tgbench.prod.common.RetrySupport;
import tgbench.prod.common.SendFunction;
import tgbench.prod.common.UpdateView;
import tgbench.prod.common.WebhookEndpoint;
import tgbench.prod.common.WebhookServer;
import tgbench.prod.common.WebhookServers;

import java.nio.charset.StandardCharsets;
import java.util.logging.Level;

/**
 * Minimal Telebof 2.3.0 webhook adapter on Javalin.
 *
 * <p>Telebof has no webhook server, so the shared Javalin engine is used. The point of this module
 * is the library's {@code Api}: it keeps one shared {@code Request.Builder} field and mutates it for
 * every request. Long polling is single-threaded, so the race is hidden; a multithreaded webhook
 * makes it visible. That is exactly what this adapter is for.
 *
 * <p>Limitations kept explicit: file downloads use a hard-coded
 * {@code https://api.telegram.org/file/...} URL, and {@code BotClient.stop()} calls
 * {@code System.exit(1)}, so this adapter never starts polling and never calls stop().
 */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        BotConfig config = BotConfig.load("webhook-telebof");

        if (!config.webhookEngine().equals("javalin")) {
            throw new IllegalArgumentException(
                    "webhook-telebof is a minimal Javalin adapter; use WEBHOOK_ENGINE=javalin");
        }

        BotLifecycle lifecycle = new BotLifecycle(config);
        Limits limits = new Limits(config);
        Gson gson = new Gson();

        // BotLog logs request/response bodies at INFO. WARNING keeps them out of the run log.
        BotLog.setLogLevel(Level.WARNING);

        try {
            BotClient bot =
                    new BotClient.Builder(config.token())
                            .localBotApiUrl(config.mockUrl() + "/bot%s/%s")
                            .skipOldUpdates(false)
                            .numThreads(config.threads())
                            .useVirtualThread(config.virtualThreads())
                            .build();

            SendFunction rawSync =
                    (chatId, text) -> bot.context.sendMessage(chatId, text).exec();
            SendFunction sync = limits.sync(RetrySupport.wrap(config, lifecycle, rawSync));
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
                                                    if (RetrySupport.isRateLimit(exception)) {
                                                        lifecycle.recordRateLimited();
                                                    }

                                                    fail.accept(exception);
                                                }
                                            });
            AsyncSubmitter async = limits.async(rawAsync);
            CommonHandler handler = new CommonHandler(config, sync, lifecycle, limits);

            lifecycle.start();
            WebhookEndpoint endpoint =
                    new WebhookEndpoint(
                            config,
                            handler,
                            config.newHandlerExecutor(),
                            body ->
                                    toView(
                                            gson.fromJson(
                                                    new String(body, StandardCharsets.UTF_8),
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
                message == null || message.getEntities() == null
                        ? 0
                        : message.getEntities().size();
        return new UpdateView(updateId, type, chatId, fromId, textLength, entities);
    }
}
