package tgbench.bot.common;

import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Optional back-pressure shared by every bot implementation.
 *
 * <p>{@code CONCURRENCY} limits the number of in-flight {@code sendMessage} calls (0 = unlimited).
 * {@code DB_POOL} limits the number of handlers that may sit in the simulated database delay at the
 * same time (0 = unlimited). For asynchronous sends the permit is held until the callback fires.
 *
 * <p>{@code DB_STALL_AT} / {@code DB_STALL_MS} / {@code DB_STALL_COUNT} simulate a short database
 * freeze: calls with {@code dbStallAt <= seq < dbStallAt + count} sleep {@code dbStallMs}, which
 * lets a run observe handler back-pressure on a small heap.
 */
public final class Limits {
    private final Semaphore sendPermits;
    private final Semaphore dbPermits;
    private final long dbDelayMs;
    private final AtomicInteger dbCallSeq = new AtomicInteger();
    private final int dbStallAt;
    private final long dbStallMs;
    private final int dbStallCount;

    public Limits(BotConfig config) {
        this.sendPermits =
                config.concurrency() > 0 ? new Semaphore(config.concurrency(), true) : null;
        this.dbPermits = config.dbPool() > 0 ? new Semaphore(config.dbPool(), true) : null;
        this.dbDelayMs = config.dbDelayMs();
        this.dbStallAt = config.dbStallAt();
        this.dbStallMs = config.dbStallMs();
        this.dbStallCount =
                config.dbStallCount() > 0
                        ? config.dbStallCount()
                        : Math.max(1, config.threads());
    }

    public SendFunction sync(SendFunction raw) {
        if (sendPermits == null) {
            return raw;
        }

        return (chatId, text) -> {
            sendPermits.acquire();

            try {
                raw.send(chatId, text);
            } finally {
                sendPermits.release();
            }
        };
    }

    public AsyncSubmitter async(AsyncSubmitter raw) {
        if (sendPermits == null) {
            return raw;
        }

        return (chatId, text, ok, fail) -> {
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

    /** Runs the simulated DB delay (or a configured stall) under the optional DB pool permit. */
    public void dbDelay() throws InterruptedException {
        int seq = dbCallSeq.getAndIncrement();
        boolean stall =
                dbStallAt > 0
                        && dbStallMs > 0
                        && seq >= dbStallAt
                        && seq < dbStallAt + dbStallCount;
        long delayMs = stall ? Math.max(dbDelayMs, dbStallMs) : dbDelayMs;

        if (delayMs <= 0) {
            return;
        }

        if (dbPermits != null) {
            dbPermits.acquire();
        }

        try {
            Thread.sleep(delayMs);
        } finally {
            if (dbPermits != null) {
                dbPermits.release();
            }
        }
    }
}
