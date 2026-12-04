package smoke.telegrambots;

import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.longpolling.util.DefaultGetUpdatesGenerator;
import org.telegram.telegrambots.longpolling.util.DefaultLongPollingUpdateConsumer;
import org.telegram.telegrambots.meta.TelegramUrl;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * TelegramBots 10.4.0 smoke harness.
 *
 * <p>System properties:
 *
 * <pre>
 *   scenario   = startup | handler200 | exception5 | send429 | updates500 | async2000 | parallel
 *   mode       = default | custom | virtual | parallel (handler200/exception5/send429)
 *   updates    = number of updates the stub will serve (default depends on scenario)
 *   threads    = fixed pool size for mode=custom (default 2)
 *   durationMs = watchdog timeout (default depends on scenario)
 *   lingerMs   = how long to stay alive after the expected work is done (default 1500)
 * </pre>
 */
public final class Main {

    private static final String TOKEN = "123456:TESTTOKEN";

    private static final AtomicInteger handlerAttempts = new AtomicInteger();
    private static final AtomicInteger handlerCompleted = new AtomicInteger();
    private static final AtomicInteger activeHandlers = new AtomicInteger();
    private static final AtomicInteger maxActiveHandlers = new AtomicInteger();
    private static final AtomicBoolean exitScheduled = new AtomicBoolean();

    private static int expectedUpdates = 200;
    private static int lingerMs = 1500;
    private static boolean throwOnFifth = false;

    private Main() {}

    public static void main(String[] args) throws Exception {
        String scenario = System.getProperty("scenario", "startup");
        String mode = System.getProperty("mode", "default");
        int threads = Integer.getInteger("threads", 2);
        int durationMs = Integer.getInteger("durationMs", defaultDuration(scenario));
        lingerMs = Integer.getInteger("lingerMs", 1500);

        System.out.printf(
                "APP_START ts=%d pid=%d scenario=%s mode=%s tracePinned=%s%n",
                System.currentTimeMillis(),
                ProcessHandle.current().pid(),
                scenario,
                mode,
                System.getProperty("jdk.tracePinnedThreads"));
        startWatchdog(durationMs);

        TelegramUrl url = TelegramUrl.builder().schema("http").host("localhost").port(8080).build();

        // async2000 skips polling and fires N sends directly.
        if (scenario.equals("async2000")) {
            runAsync2000(url);
            return;
        }

        // Choose the expected completion count for this scenario.
        if (scenario.equals("handler200")) {
            expectedUpdates = Integer.getInteger("updates", 200);
        } else if (scenario.equals("exception5")) {
            expectedUpdates = Integer.getInteger("updates", 200);
            throwOnFifth = true;
        } else if (scenario.equals("send429")) {
            expectedUpdates = Integer.getInteger("updates", 5);
        } else if (scenario.equals("updates500")) {
            expectedUpdates = Integer.MAX_VALUE;
        } else if (scenario.equals("startup")) {
            expectedUpdates = Integer.MAX_VALUE;
        } else if (scenario.equals("parallel")) {
            expectedUpdates = Integer.getInteger("updates", 200);
            mode = "parallel";
        }

        TelegramBotsLongPollingApplication app = new TelegramBotsLongPollingApplication();
        // Sending client: deliberately the default constructor -> OkHttp defaults 64/5.
        TelegramClient client = new OkHttpTelegramClient(TOKEN, url);

        // Default mode lets the library dispatch; custom/virtual modes use our own pool.
        LongPollingUpdateConsumer consumer =
                switch (mode) {
                    case "default" ->
                            new DefaultLongPollingUpdateConsumer() {
                                @Override
                                public void consume(Update update) {
                                    handle(client, update);
                                }
                            };
                    case "custom" -> customConsumer(client, false, threads);
                    case "virtual" -> customConsumer(client, true, threads);
                    case "parallel" -> parallelConsumer(client);
                    default -> throw new IllegalArgumentException("unknown mode: " + mode);
                };

        app.registerBot(TOKEN, () -> url, new DefaultGetUpdatesGenerator(), consumer);
        System.out.printf(
                "READY ts=%d registered=true consumer=%s%n",
                System.currentTimeMillis(), consumer.getClass().getName());
    }

    private static LongPollingUpdateConsumer customConsumer(
            TelegramClient client, boolean virtual, int threads) {
        ThreadFactory factory =
                virtual
                        ? Thread.ofVirtual().name("vt-", 0).factory()
                        : Thread.ofPlatform().name("custom-worker-", 0).daemon(false).factory();
        ExecutorService pool =
                virtual
                        ? Executors.newThreadPerTaskExecutor(factory)
                        : Executors.newFixedThreadPool(threads, factory);
        return new LongPollingUpdateConsumer() {
            @Override
            public void consume(List<Update> updates) {
                for (Update update : updates) {
                    pool.submit(() -> handle(client, update));
                }
            }

            @Override
            public void close() {
                pool.shutdownNow();
            }
        };
    }

    private static LongPollingUpdateConsumer parallelConsumer(TelegramClient client) {
        return new LongPollingUpdateConsumer() {
            @Override
            public void consume(List<Update> updates) {
                System.out.printf(
                        "CONSUME ts=%d size=%d callerThread=%s%n",
                        System.currentTimeMillis(),
                        updates.size(),
                        Thread.currentThread().getName());
                updates.parallelStream().forEach(update -> handle(client, update));
            }
        };
    }

    private static void handle(TelegramClient client, Update update) {
        int id = update.getUpdateId();
        int attempt = handlerAttempts.incrementAndGet();
        int active = activeHandlers.incrementAndGet();
        int max = maxActiveHandlers.accumulateAndGet(active, Math::max);
        Thread thread = Thread.currentThread();
        System.out.printf(
                "HANDLER_START ts=%d update=%d attempt=%d thread=%s daemon=%s active=%d max=%d%n",
                System.currentTimeMillis(),
                id,
                attempt,
                thread.getName(),
                thread.isDaemon(),
                active,
                max);

        try {
            if (throwOnFifth && id == 5) {
                throw new RuntimeException("intentional-handler-exception-update-5");
            }

            sleep(50);
            String text = update.getMessage().getText();
            long chatId = update.getMessage().getChatId();

            try {
                client.execute(new SendMessage(Long.toString(chatId), text));
                System.out.printf(
                        "SEND_OK ts=%d update=%d thread=%s%n",
                        System.currentTimeMillis(), id, thread.getName());
            } catch (Throwable t) {
                System.out.printf(
                        "SEND_ERROR ts=%d update=%d thread=%s ex=%s msg=%s%n",
                        System.currentTimeMillis(),
                        id,
                        thread.getName(),
                        t.getClass().getName(),
                        t.getMessage());
                rethrow(t);
            }
        } catch (Throwable t) {
            System.out.printf(
                    "HANDLER_THROW ts=%d update=%d thread=%s ex=%s msg=%s%n",
                    System.currentTimeMillis(),
                    id,
                    thread.getName(),
                    t.getClass().getName(),
                    t.getMessage());
            rethrow(t);
        } finally {
            activeHandlers.decrementAndGet();
            handlerCompleted.incrementAndGet();
            System.out.printf(
                    "HANDLER_END ts=%d update=%d thread=%s%n",
                    System.currentTimeMillis(), id, thread.getName());
            maybeDone();
        }
    }

    private static void maybeDone() {
        if (handlerCompleted.get() >= expectedUpdates && exitScheduled.compareAndSet(false, true)) {
            System.out.printf(
                    "ALL_HANDLED ts=%d attempts=%d completed=%d maxActive=%d%n",
                    System.currentTimeMillis(),
                    handlerAttempts.get(),
                    handlerCompleted.get(),
                    maxActiveHandlers.get());
            Thread.ofPlatform()
                    .daemon(true)
                    .start(
                            () -> {
                                sleep(lingerMs);
                                System.out.printf(
                                        "EXIT ts=%d reason=done%n", System.currentTimeMillis());
                                System.exit(0);
                            });
        }
    }

    private static void runAsync2000(TelegramUrl url) throws Exception {
        int n = Integer.getInteger("asyncCount", 2000);
        TelegramClient client = new OkHttpTelegramClient(TOKEN, url);
        CountDownLatch latch = new CountDownLatch(n);
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger fail = new AtomicInteger();
        System.out.printf("ASYNC_SUBMIT_START ts=%d n=%d%n", System.currentTimeMillis(), n);

        for (int i = 0; i < n; i++) {
            CompletableFuture<?> future = client.executeAsync(new SendMessage("1", "async-" + i));
            future.whenComplete(
                    (result, throwable) -> {
                        if (throwable == null) {
                            ok.incrementAndGet();
                        } else {
                            if (fail.incrementAndGet() <= 5) {
                                System.out.printf(
                                        "ASYNC_FAIL ts=%d ex=%s msg=%s%n",
                                        System.currentTimeMillis(),
                                        throwable.getClass().getName(),
                                        throwable.getMessage());
                            }
                        }

                        latch.countDown();
                    });
        }

        System.out.printf("ASYNC_SUBMITTED ts=%d n=%d%n", System.currentTimeMillis(), n);
        boolean finished = latch.await(180, TimeUnit.SECONDS);
        System.out.printf(
                "ASYNC_DONE ts=%d finished=%s ok=%d fail=%d remaining=%d%n",
                System.currentTimeMillis(), finished, ok.get(), fail.get(), latch.getCount());
        sleep(lingerMs);
        System.exit(finished ? 0 : 125);
    }

    private static void startWatchdog(int durationMs) {
        Thread.ofPlatform()
                .daemon(true)
                .name("watchdog")
                .start(
                        () -> {
                            sleep(durationMs);
                            System.out.printf(
                                    "WATCHDOG ts=%d durationMs=%d attempts=%d completed=%d"
                                            + " maxActive=%d%n",
                                    System.currentTimeMillis(),
                                    durationMs,
                                    handlerAttempts.get(),
                                    handlerCompleted.get(),
                                    maxActiveHandlers.get());
                            System.out.printf(
                                    "EXIT ts=%d reason=watchdog%n", System.currentTimeMillis());
                            System.exit(124);
                        });
    }

    private static int defaultDuration(String scenario) {
        return switch (scenario) {
            case "handler200" -> 30_000;
            case "exception5" -> 30_000;
            case "send429" -> 20_000;
            case "updates500" -> 12_000;
            case "async2000" -> 180_000;
            case "parallel" -> 30_000;
            default -> 8_000;
        };
    }

    private static void rethrow(Throwable t) {
        if (t instanceof RuntimeException runtimeException) {
            throw runtimeException;
        }

        if (t instanceof Error error) {
            throw error;
        }

        throw new RuntimeException(t);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
