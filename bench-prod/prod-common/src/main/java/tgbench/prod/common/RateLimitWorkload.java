package tgbench.prod.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** w5 outbound workload: {@code SEND_COUNT} messages spread over chats {@code 1 + (i % 50)}. */
public final class RateLimitWorkload {
    private static final Logger log = LoggerFactory.getLogger(RateLimitWorkload.class);
    private static final int CHATS = 50;

    private RateLimitWorkload() {}

    public static void run(BotConfig config, BotLifecycle lifecycle, RateLimitedSender sender) {
        int total = config.sendCount() > 0 ? config.sendCount() : config.expected();

        if (total <= 0) {
            throw new IllegalArgumentException("w5 needs SEND_COUNT or EXPECTED > 0");
        }

        int ok = 0;
        int errors = 0;

        for (int i = 0; i < total; i++) {
            lifecycle.onEventStart();
            long chatId = 1L + (i % CHATS);

            try {
                sender.send(chatId, "w5-" + i);
                ok++;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                errors++;
                log.warn("w5 send {} interrupted", i);
            } catch (Throwable e) {
                errors++;
                log.warn("w5 send {} failed: {}", i, e.toString());
            }
        }

        lifecycle.finish(ok, errors, "w5-send");
    }
}
