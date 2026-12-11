package tgbench.prod.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Shared completion gate. The first caller that reaches the expected count writes metrics,
 * optionally reports {@code /_control/done} (w1), and halts.
 *
 * <p>The halt is delayed briefly so the webhook server can flush the final HTTP response. This is
 * especially important for {@code ACK_MODE=reply}, where the response body itself carries the
 * {@code sendMessage} that the mock has to correlate.
 */
public final class BotLifecycle {
    private static final Logger log = LoggerFactory.getLogger(BotLifecycle.class);
    private static final long HALT_DELAY_MS = 250L;

    private final BotConfig config;
    private final Metrics metrics;
    private final AtomicInteger handled = new AtomicInteger();
    private final AtomicInteger errors = new AtomicInteger();
    private final AtomicInteger events = new AtomicInteger();
    private final AtomicBoolean finished = new AtomicBoolean();
    private final List<Runnable> finishHooks = new CopyOnWriteArrayList<>();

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

    public Metrics metrics() {
        return metrics;
    }

    /**
     * Registers a hook that runs inside {@link #doFinish} just before the JVM is halted. This is
     * the last reliable place to print diagnostics because {@code Runtime.halt()} skips shutdown
     * hooks.
     */
    public void addFinishHook(Runnable hook) {
        if (hook != null) {
            finishHooks.add(hook);
        }
    }

    /**
     * Called before processing every update. The first event whose 1-based ordinal is greater than
     * {@code WARMUP} opens the metrics window; earlier events are warm-up.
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

    public void recordRateLimited() {
        metrics.recordRateLimited();
    }

    public void recordRetry() {
        metrics.recordRetry();
    }

    public void addBytesDownloaded(long bytes) {
        metrics.addBytesDownloaded(bytes);
    }

    public void addBytesUploaded(long bytes) {
        metrics.addBytesUploaded(bytes);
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

        if (reason.equals("fatal") || config.sendCount() > 0) {
            // Outbound-only workloads have no webhook response to flush, and their main
            // thread may be the last non-daemon thread.
            doFinish(handledCount, errorCount, reason);
            return;
        }

        // Let the last webhook response leave the socket before halt().
        Thread.ofPlatform()
                .daemon(true)
                .name("finish-delay")
                .start(
                        () -> {
                            try {
                                Thread.sleep(HALT_DELAY_MS);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }

                            doFinish(handledCount, errorCount, reason);
                        });
    }

    private void doFinish(int handledCount, int errorCount, String reason) {
        for (Runnable hook : finishHooks) {
            try {
                hook.run();
            } catch (Throwable t) {
                log.warn("finish hook failed: {}", t.toString());
            }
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

        if (config.isW1()) {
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
