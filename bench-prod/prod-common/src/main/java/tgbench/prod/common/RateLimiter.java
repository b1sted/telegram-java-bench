package tgbench.prod.common;

import java.util.HashMap;
import java.util.Map;

/**
 * Proactive token-spacing limiter used by {@code RATE_LIMIT_MODE=proactive}.
 *
 * <p>Requests are not dropped: the caller waits until the next global or per-chat slot. This is
 * deliberately simple and deterministic; it is a load-shaping tool, not a production rate limiter.
 */
public final class RateLimiter {
    private final int globalPerSec;
    private final int perChatPerSec;
    private final long globalIntervalNs;
    private final long chatIntervalNs;
    private final Object lock = new Object();
    private final Map<Long, Long> nextChatNs = new HashMap<>();
    private long nextGlobalNs;

    public RateLimiter(int globalPerSec, int perChatPerSec) {
        this.globalPerSec = Math.max(0, globalPerSec);
        this.perChatPerSec = Math.max(0, perChatPerSec);
        this.globalIntervalNs = this.globalPerSec == 0 ? 0 : 1_000_000_000L / this.globalPerSec;
        this.chatIntervalNs = this.perChatPerSec == 0 ? 0 : 1_000_000_000L / this.perChatPerSec;
    }

    public void acquire(long chatId) throws InterruptedException {
        if (globalPerSec == 0 && perChatPerSec == 0) {
            return;
        }

        long waitNs;

        synchronized (lock) {
            long now = System.nanoTime();
            long slot = now;

            if (globalPerSec > 0) {
                slot = Math.max(slot, nextGlobalNs);
                nextGlobalNs = slot + globalIntervalNs;
            }

            if (perChatPerSec > 0) {
                long chatNext = nextChatNs.getOrDefault(chatId, 0L);
                slot = Math.max(slot, chatNext);
                nextChatNs.put(chatId, slot + chatIntervalNs);
            }

            waitNs = slot - now;
        }

        if (waitNs > 0) {
            long millis = waitNs / 1_000_000L;
            int nanos = (int) (waitNs % 1_000_000L);
            Thread.sleep(millis, nanos);
        }
    }
}
