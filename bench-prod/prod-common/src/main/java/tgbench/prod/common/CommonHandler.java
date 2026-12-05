package tgbench.prod.common;

/** One update goes through exactly this code path for every library. */
public final class CommonHandler {
    private final BotConfig config;
    private final SendFunction send;
    private final BotLifecycle lifecycle;
    private final Limits limits;

    public CommonHandler(BotConfig config, SendFunction send, BotLifecycle lifecycle) {
        this(config, send, lifecycle, new Limits(config));
    }

    public CommonHandler(
            BotConfig config, SendFunction send, BotLifecycle lifecycle, Limits limits) {
        this.config = config;
        this.send = send;
        this.lifecycle = lifecycle;
        this.limits = limits;
    }

    /** Normal webhook path: run the shared work and send a reply through the library. */
    public void handle(UpdateView update) {
        lifecycle.onEventStart();

        try {
            limits.dbDelay();
            Long chatId = update.chatId();

            if (chatId == null) {
                throw new IllegalStateException("update has no chat id");
            }

            send.send(chatId, config.replyText(update.updateId()));
            lifecycle.onHandled(update.updateId());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            lifecycle.onError(update.updateId(), e);
        } catch (Throwable e) {
            lifecycle.onError(update.updateId(), e);
        }
    }

    /**
     * Inline-reply path: the webhook response itself carries the {@code sendMessage}. No outbound
     * Bot API call is made, so the mock's inline-reply accounting is exercised.
     */
    public Reply handleInline(UpdateView update) {
        lifecycle.onEventStart();

        try {
            limits.dbDelay();
            Long chatId = update.chatId();

            if (chatId == null) {
                throw new IllegalStateException("update has no chat id");
            }

            Reply reply = new Reply(chatId, config.replyText(update.updateId()));
            lifecycle.onHandled(update.updateId());
            return reply;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            lifecycle.onError(update.updateId(), e);
            return null;
        } catch (Throwable e) {
            lifecycle.onError(update.updateId(), e);
            return null;
        }
    }

    public void fail(UpdateView update, Throwable error) {
        lifecycle.onError(update.updateId(), error);
    }

    public record Reply(long chatId, String text) {}
}
