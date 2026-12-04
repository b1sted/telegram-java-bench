package tgbench.bot.common;

/** One update goes through exactly this code path for every library. */
public final class CommonHandler {
    private final BotConfig config;
    private final SendFunction send;
    private final BotLifecycle lifecycle;
    private final Limits limits;

    public CommonHandler(BotConfig config, SendFunction send, BotLifecycle lifecycle) {
        this(config, send, lifecycle, new Limits(config));
    }

    public CommonHandler(BotConfig config, SendFunction send, BotLifecycle lifecycle,
                         Limits limits) {
        this.config = config;
        this.send = send;
        this.lifecycle = lifecycle;
        this.limits = limits;
    }

    public void handle(UpdateView update) {
        lifecycle.onEventStart();
        try {
            limits.dbDelay();
            if (!config.s1a() && !config.s3()) {
                Long chatId = update.chatId();
                if (chatId == null) {
                    throw new IllegalStateException("update has no chat id");
                }
                send.send(chatId, config.replyText(update.updateId()));
            }
            lifecycle.onHandled(update.updateId());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            lifecycle.onError(update.updateId(), e);
        } catch (Throwable e) {
            lifecycle.onError(update.updateId(), e);
        }
    }
}
