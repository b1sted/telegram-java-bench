package tgbench.bot.common;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Hands updates from a polling thread to handler threads while applying optional back-pressure.
 *
 * <p>Three orthogonal knobs come from {@link BotConfig}:
 *
 * <ul>
 *   <li>{@code queueCapacity}/{@code queuePolicy} shape the bounded queue. The default
 *       ({@code unbounded}) keeps the old unbounded executor.
 *   <li>{@code caller_runs} uses an {@link ArrayBlockingQueue} plus {@link
 *       ThreadPoolExecutor.CallerRunsPolicy}: when the queue is full the polling thread runs the
 *       task itself, which stops it from reading more updates.
 *   <li>{@code semaphore} acquires a permit in the polling thread before the task is enqueued and
 *       releases it when the task finishes. This caps both queued and running tasks, including
 *       with virtual threads and the keyed ({@code orderByChat}) executor.
 *   <li>{@code orderByChat} routes every chat to one of {@code threads} single-threaded workers, so
 *       updates of one chat are handled strictly in submission order.
 * </ul>
 */
public final class HandlerDispatcher implements AutoCloseable {

    private final ExecutorService pool;
    private final ExecutorService[] workers;
    private final Semaphore permits;

    private HandlerDispatcher(
            ExecutorService pool, ExecutorService[] workers, Semaphore permits) {
        this.pool = pool;
        this.workers = workers;
        this.permits = permits;
    }

    public static HandlerDispatcher fromConfig(BotConfig config) {
        boolean callerRuns =
                config.queueCapacity() > 0 && config.queuePolicy().equals("caller_runs");
        boolean semaphore =
                config.queueCapacity() > 0 && config.queuePolicy().equals("semaphore");
        Semaphore permits = semaphore ? new Semaphore(config.queueCapacity(), true) : null;

        if (config.orderByChat()) {
            int shards =
                    config.threads() > 0
                            ? config.threads()
                            : Math.max(1, Runtime.getRuntime().availableProcessors());
            ExecutorService[] workers = new ExecutorService[shards];

            for (int i = 0; i < shards; i++) {
                workers[i] = singleWorker(config, callerRuns, i);
            }

            return new HandlerDispatcher(null, workers, permits);
        }

        return new HandlerDispatcher(normalPool(config, callerRuns), null, permits);
    }

    /**
     * Enqueues one update. When semaphore back-pressure is enabled this call blocks the polling
     * thread until a permit is available, then releases it from the executing task.
     */
    public void submit(Long chatId, Runnable task) {
        Runnable wrapped = task;

        if (permits != null) {
            try {
                permits.acquire();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RejectedExecutionException(
                        "interrupted while waiting for handler capacity", e);
            }

            wrapped =
                    () -> {
                        try {
                            task.run();
                        } finally {
                            permits.release();
                        }
                    };
        }

        ExecutorService target = pool;

        if (workers != null) {
            long key = chatId != null ? chatId : 0L;
            target = workers[Math.floorMod(key, workers.length)];
        }

        try {
            target.execute(wrapped);
        } catch (RuntimeException e) {
            if (permits != null) {
                permits.release();
            }

            throw e;
        }
    }

    private static ExecutorService normalPool(BotConfig config, boolean callerRuns) {
        if (callerRuns) {
            int threads = handlerThreads(config);
            return new ThreadPoolExecutor(
                    threads,
                    threads,
                    0L,
                    TimeUnit.MILLISECONDS,
                    new ArrayBlockingQueue<>(config.queueCapacity()),
                    Thread.ofPlatform().name("handler-", 0).factory(),
                    new ThreadPoolExecutor.CallerRunsPolicy());
        }

        if (config.virtualThreads()) {
            return Executors.newVirtualThreadPerTaskExecutor();
        }

        return Executors.newFixedThreadPool(
                config.threads(), Thread.ofPlatform().name("handler-", 0).factory());
    }

    private static ExecutorService singleWorker(
            BotConfig config, boolean callerRuns, int index) {
        if (callerRuns) {
            String prefix = "handler-" + index + "-";
            return new ThreadPoolExecutor(
                    1,
                    1,
                    0L,
                    TimeUnit.MILLISECONDS,
                    new ArrayBlockingQueue<>(config.queueCapacity()),
                    Thread.ofPlatform().name(prefix, 0).factory(),
                    new ThreadPoolExecutor.CallerRunsPolicy());
        }

        if (config.virtualThreads()) {
            return Executors.newSingleThreadExecutor(
                    Thread.ofVirtual().name("handler-" + index + "-", 0).factory());
        }

        return Executors.newSingleThreadExecutor(
                Thread.ofPlatform().name("handler-" + index + "-", 0).factory());
    }

    private static int handlerThreads(BotConfig config) {
        return config.threads() > 0
                ? config.threads()
                : Math.max(1, Runtime.getRuntime().availableProcessors());
    }

    @Override
    public void close() {
        if (pool != null) {
            pool.shutdown();
        }

        if (workers != null) {
            for (ExecutorService worker : workers) {
                worker.shutdown();
            }
        }
    }
}
