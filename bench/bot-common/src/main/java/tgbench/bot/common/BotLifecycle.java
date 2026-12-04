package tgbench.bot.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Shared completion gate. The first caller that reaches the expected count writes metrics,
 * optionally reports {@code /_control/done}, and halts.
 */
public final class BotLifecycle {
    private static final Logger log = LoggerFactory.getLogger(BotLifecycle.class);

    private final BotConfig config;
    private final Metrics metrics;
    private final AtomicInteger handled = new AtomicInteger();
    private final AtomicInteger errors = new AtomicInteger();
    private final AtomicInteger events = new AtomicInteger();
    private final AtomicBoolean finished = new AtomicBoolean();

    public BotLifecycle(BotConfig config) {
        this.config = config;
        this.metrics = new Metrics(config);
    }

    public void start() {
        metrics.start();
    }

    public boolean isFinished() {
        return finished.get();
    }

    /**
     * Called before processing every update (or every s3 message). The first event whose 1-based
     * ordinal is greater than {@code WARMUP} opens the metrics window; earlier events are warm-up.
     */
    public void onEventStart() {
        int ordinal = events.incrementAndGet();

        if (ordinal > config.warmup()) {
            metrics.windowStart();
        }
    }

    public void onHandled(long updateId) {
        handled.incrementAndGet();
        maybeFinish();
    }

    public void onError(long updateId, Throwable error) {
        errors.incrementAndGet();
        log.warn("update {} failed: {}", updateId, error.toString());
        maybeFinish();
    }

    public void onError(Throwable error) {
        errors.incrementAndGet();
        log.warn("send failed: {}", error.toString());
    }

    private void maybeFinish() {
        int expected = config.expected();

        if (expected > 0 && handled.get() + errors.get() >= expected) {
            finishNow("expected");
        }
    }

    public void finishNow(String reason) {
        finish(handled.get(), errors.get(), reason);
    }

    public void finish(int handledCount, int errorCount, String reason) {
        if (!finished.compareAndSet(false, true)) {
            return;
        }

        String json = metrics.stopAndJson(handledCount, errorCount, reason, events.get());
        Path out = Path.of(config.metricsOut());

        try {
            Path parent = out.toAbsolutePath().getParent();

            if (parent != null) {
                Files.createDirectories(parent);
            }

            Files.writeString(out, json + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.warn("cannot write metrics to {}: {}", out, e.toString());
        }

        System.out.println("METRICS " + json);
        System.out.printf(
                "BOT_DONE bot=%s scenario=%s handled=%d errors=%d reason=%s%n",
                config.botName(), config.scenario(), handledCount, errorCount, reason);

        if (config.s1a()) {
            HttpControl.postDone(config, handledCount);
        }

        System.out.flush();
        System.err.flush();
        // halt() avoids waiting for non-daemon library threads to finish.
        Runtime.getRuntime().halt(0);
    }

    public void fatal(Throwable error) {
        log.error("fatal: {}", error.toString(), error);
        finish(handled.get(), Math.max(1, errors.get()), "fatal");
    }
}
