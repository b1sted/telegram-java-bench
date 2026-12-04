package tgbench.bot.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Scenario s3: no polling, just N sends in sync or async mode. */
public final class Broadcast {
    private static final Logger log = LoggerFactory.getLogger(Broadcast.class);
    private static final long CHAT_ID = 1L;

    private Broadcast() {}

    /** Runs s3 in the configured sync or async mode. */
    public static void run(
            BotConfig config,
            BotLifecycle lifecycle,
            SendFunction syncSend,
            AsyncSubmitter asyncSubmitter) {
        if (config.sendMode().equals("async")) {
            runAsync(config, lifecycle, asyncSubmitter);
        } else {
            runSync(config, lifecycle, syncSend);
        }
    }

    private static void runSync(BotConfig config, BotLifecycle lifecycle, SendFunction send) {
        int total = config.sendCount();
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();

        for (int i = 0; i < total; i++) {
            lifecycle.onEventStart();

            try {
                send.send(CHAT_ID, "s3-" + i);
                ok.incrementAndGet();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                errors.incrementAndGet();
                log.warn("send {} failed: {}", i, e.toString());
            } catch (Throwable e) {
                errors.incrementAndGet();
                log.warn("send {} failed: {}", i, e.toString());
            }
        }

        lifecycle.finish(ok.get(), errors.get(), "s3-sync");
    }

    private static void runAsync(
            BotConfig config, BotLifecycle lifecycle, AsyncSubmitter submitter) {
        int total = config.sendCount();
        CountDownLatch latch = new CountDownLatch(total);
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        // Submit all sends, then wait once for the callbacks to drain.
        for (int i = 0; i < total; i++) {
            final int index = i;
            lifecycle.onEventStart();

            try {
                submitter.submit(
                        CHAT_ID,
                        "s3-" + i,
                        () -> {
                            ok.incrementAndGet();
                            latch.countDown();
                        },
                        error -> {
                            errors.incrementAndGet();
                            log.warn("send {} failed: {}", index, error.toString());
                            latch.countDown();
                        });
            } catch (Throwable e) {
                errors.incrementAndGet();
                log.warn("submit {} failed: {}", index, e.toString());
                latch.countDown();
            }
        }

        boolean complete;

        try {
            complete = latch.await(300, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            complete = false;
        }

        if (!complete) {
            log.warn("s3 async did not complete: remaining={}", latch.getCount());
        }

        lifecycle.finish(ok.get(), errors.get(), complete ? "s3-async" : "s3-async-timeout");
    }
}
