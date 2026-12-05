package tgbench.prod.common;

import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Optional back-pressure shared by every bot implementation.
 *
 * <p>{@code CONCURRENCY} limits the number of in-flight {@code sendMessage} calls (0 = unlimited).
 * {@code DB_POOL} limits the number of handlers that may sit in the simulated database delay at the
 * same time (0 = unlimited). For asynchronous sends the permit is held until the callback fires.
 * {@code RATE_LIMIT_MODE=proactive} spaces requests before they reach the network.
 */
public final class Limits {
    private final Semaphore sendPermits;
    private final Semaphore dbPermits;
    private final long dbDelayMs;
    private final RateLimiter rateLimiter;

    public Limits(BotConfig config) {
        this.sendPermits =
                config.concurrency() > 0 ? new Semaphore(config.concurrency(), true) : null;
        this.dbPermits = config.dbPool() > 0 ? new Semaphore(config.dbPool(), true) : null;
        this.dbDelayMs = config.dbDelayMs();
        this.rateLimiter =
                config.proactiveRateLimit()
                        ? new RateLimiter(config.rateGlobal(), config.ratePerChat())
                        : null;
    }

    public SendFunction sync(SendFunction raw) {
        return (chatId, text) -> {
            if (rateLimiter != null) {
                rateLimiter.acquire(chatId);
            }

            if (sendPermits == null) {
                raw.send(chatId, text);
                return;
            }

            sendPermits.acquire();

            try {
                raw.send(chatId, text);
            } finally {
                sendPermits.release();
            }
        };
    }

    public AsyncSubmitter async(AsyncSubmitter raw) {
        return (chatId, text, ok, fail) -> {
            if (rateLimiter != null) {
                rateLimiter.acquire(chatId);
            }

            if (sendPermits == null) {
                raw.submit(chatId, text, ok, fail);
                return;
            }

            sendPermits.acquire();

            // The library may call back more than once (or throw after handing off);
            // release the permit exactly once.
            AtomicBoolean released = new AtomicBoolean();
            Runnable release =
                    () -> {
                        if (released.compareAndSet(false, true)) {
                            sendPermits.release();
                        }
                    };
            boolean handedOff = false;

            try {
                raw.submit(
                        chatId,
                        text,
                        () -> {
                            try {
                                ok.run();
                            } finally {
                                release.run();
                            }
                        },
                        error -> {
                            try {
                                fail.accept(error);
                            } finally {
                                release.run();
                            }
                        });
                handedOff = true;
            } finally {
                if (!handedOff) {
                    release.run();
                }
            }
        };
    }

    /** Runs the simulated DB delay under the optional DB pool permit. */
    public void dbDelay() throws InterruptedException {
        if (dbDelayMs <= 0) {
            return;
        }

        if (dbPermits != null) {
            dbPermits.acquire();
        }

        try {
            Thread.sleep(dbDelayMs);
        } finally {
            if (dbPermits != null) {
                dbPermits.release();
            }
        }
    }
}
