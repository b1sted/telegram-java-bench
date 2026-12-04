package smoke.pengrad;

import com.pengrad.telegrambot.Callback;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.GetUpdates;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.SendResponse;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * pengrad/java-telegram-bot-api 10.4.0 smoke harness.
 *
 * <p>System properties:
 *
 * <pre>
 *   scenario   = startup | handler200 | exception5 | send429 | updates500 | async2000
 *   mode       = default | custom | virtual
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

        TelegramBot bot =
                new TelegramBot.Builder(TOKEN)
                        .apiUrl("http://localhost:8080/bot")
                        .fileApiUrl("http://localhost:8080/file/bot")
                        .build();

        // async2000 skips polling and fires N sends directly.
        if (scenario.equals("async2000")) {
            runAsync2000(bot);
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
        } else if (scenario.equals("updates500") || scenario.equals("startup")) {
            expectedUpdates = Integer.MAX_VALUE;
        }

        GetUpdates getUpdates = new GetUpdates().limit(100).timeout(2);

        // Default mode lets the library dispatch; custom/virtual modes use our own pool.
        if (mode.equals("default")) {
            bot.setUpdatesListener(
                    updates -> {
                        System.out.printf(
                                "LISTENER ts=%d size=%d thread=%s daemon=%s%n",
                                System.currentTimeMillis(),
                                updates.size(),
                                Thread.currentThread().getName(),
                                Thread.currentThread().isDaemon());

                        for (Update update : updates) {
                            handle(bot, update);
                        }

                        return UpdatesListener.CONFIRMED_UPDATES_ALL;
                    },
                    e ->
                            System.out.printf(
                                    "UPDATES_EXCEPTION ts=%d ex=%s msg=%s%n",
                                    System.currentTimeMillis(),
                                    e.getClass().getName(),
                                    e.getMessage()),
                    getUpdates);
        } else {
            ExecutorService pool =
                    mode.equals("virtual")
                            ? Executors.newThreadPerTaskExecutor(
                                    Thread.ofVirtual().name("vt-", 0).factory())
                            : Executors.newFixedThreadPool(
                                    threads,
                                    Thread.ofPlatform()
                                            .name("custom-worker-", 0)
                                            .daemon(false)
                                            .factory());
            bot.setUpdatesListener(
                    updates -> {
                        System.out.printf(
                                "LISTENER ts=%d size=%d thread=%s daemon=%s%n",
                                System.currentTimeMillis(),
                                updates.size(),
                                Thread.currentThread().getName(),
                                Thread.currentThread().isDaemon());

                        for (Update update : updates) {
                            pool.submit(() -> handle(bot, update));
                        }

                        return UpdatesListener.CONFIRMED_UPDATES_ALL;
                    },
                    e ->
                            System.out.printf(
                                    "UPDATES_EXCEPTION ts=%d ex=%s msg=%s%n",
                                    System.currentTimeMillis(),
                                    e.getClass().getName(),
                                    e.getMessage()),
                    getUpdates);
        }

        System.out.printf("READY ts=%d listener=installed%n", System.currentTimeMillis());
    }

    private static void handle(TelegramBot bot, Update update) {
        int id = update.updateId();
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

            if (update.message() == null || update.message().text() == null) {
                System.out.printf(
                        "HANDLER_SKIP ts=%d update=%d reason=no-text%n",
                        System.currentTimeMillis(), id);
                return;
            }

            long chatId = update.message().chat().id();
            String text = update.message().text();
            SendResponse response = bot.execute(new SendMessage(chatId, text));
            System.out.printf(
                    "SEND_RESULT ts=%d update=%d thread=%s ok=%s errorCode=%d description=%s%n",
                    System.currentTimeMillis(),
                    id,
                    thread.getName(),
                    response.isOk(),
                    response.errorCode(),
                    response.description());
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

    private static void runAsync2000(TelegramBot bot) throws Exception {
        int n = Integer.getInteger("asyncCount", 2000);
        CountDownLatch latch = new CountDownLatch(n);
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger fail = new AtomicInteger();
        System.out.printf("ASYNC_SUBMIT_START ts=%d n=%d%n", System.currentTimeMillis(), n);

        for (int i = 0; i < n; i++) {
            bot.execute(
                    new SendMessage(1L, "async-" + i),
                    new Callback<SendMessage, SendResponse>() {
                        @Override
                        public void onResponse(SendMessage request, SendResponse response) {
                            if (response.isOk()) {
                                ok.incrementAndGet();
                            } else {
                                if (fail.incrementAndGet() <= 5) {
                                    System.out.printf(
                                            "ASYNC_FAIL ts=%d errorCode=%d description=%s%n",
                                            System.currentTimeMillis(),
                                            response.errorCode(),
                                            response.description());
                                }
                            }

                            latch.countDown();
                        }

                        @Override
                        public void onFailure(SendMessage request, IOException e) {
                            if (fail.incrementAndGet() <= 5) {
                                System.out.printf(
                                        "ASYNC_FAIL ts=%d ex=%s msg=%s%n",
                                        System.currentTimeMillis(),
                                        e.getClass().getName(),
                                        e.getMessage());
                            }

                            latch.countDown();
                        }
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
