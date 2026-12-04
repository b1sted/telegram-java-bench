package smoke.telebof;

import io.github.natanimn.telebof.BotClient;
import io.github.natanimn.telebof.BotContext;
import io.github.natanimn.telebof.async.AsyncCallback;
import io.github.natanimn.telebof.types.updates.Message;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Telebof 2.3.0 smoke harness.
 *
 * <p>System properties:
 *
 * <pre>
 *   scenario      = startup | handler200 | exception5 | send429 | updates500 | async2000
 *   urlFormat     = format (default) | docs
 *   updates       = number of updates the stub will serve (default depends on scenario)
 *   threads       = fixed pool size (default 2)
 *   virtual       = true | false (useVirtualThread)
 *   skipOldUpdates = true | false
 *   stopAfterMs   = call bot.stop() after this delay (0 = never)
 *   durationMs    = watchdog timeout (default depends on scenario)
 *   lingerMs      = how long to stay alive after the expected work is done (default 1500)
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
        int threads = Integer.getInteger("threads", 2);
        boolean virtual = Boolean.getBoolean("virtual");
        boolean skipOldUpdates =
                Boolean.parseBoolean(System.getProperty("skipOldUpdates", "false"));
        int stopAfterMs = Integer.getInteger("stopAfterMs", 0);
        int durationMs = Integer.getInteger("durationMs", defaultDuration(scenario));
        lingerMs = Integer.getInteger("lingerMs", 1500);
        String urlFormat = System.getProperty("urlFormat", "format");
        String url =
                urlFormat.equals("docs")
                        ? "http://localhost:8080/bot"
                        : "http://localhost:8080/bot%s/%s";

        System.out.printf(
                "APP_START ts=%d pid=%d scenario=%s urlFormat=%s url=%s threads=%d virtual=%s"
                        + " skipOldUpdates=%s tracePinned=%s%n",
                System.currentTimeMillis(),
                ProcessHandle.current().pid(),
                scenario,
                urlFormat,
                url,
                threads,
                virtual,
                skipOldUpdates,
                System.getProperty("jdk.tracePinnedThreads"));
        startWatchdog(durationMs);

        BotClient bot =
                new BotClient.Builder(TOKEN)
                        .localBotApiUrl(url)
                        .limit(100)
                        .timeout(2)
                        .skipOldUpdates(skipOldUpdates)
                        .numThreads(threads)
                        .useVirtualThread(virtual)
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

        // The smoke suite only exercises plain text messages.
        bot.onMessage(
                filter -> filter.text(), (BotContext ctx, Message message) -> handle(ctx, message));
        System.out.printf("HANDLER_REGISTERED ts=%d%n", System.currentTimeMillis());
        bot.startPolling();
        System.out.printf("READY ts=%d polling=started%n", System.currentTimeMillis());

        if (stopAfterMs > 0) {
            Thread.ofPlatform()
                    .daemon(true)
                    .name("stop-trigger")
                    .start(
                            () -> {
                                sleep(stopAfterMs);
                                System.out.printf("CALL_STOP ts=%d%n", System.currentTimeMillis());
                                bot.stop();
                            });
        }
    }

    private static void handle(BotContext ctx, Message message) {
        int id = message.getMessageId() == null ? -1 : message.getMessageId();
        int attempt = handlerAttempts.incrementAndGet();
        int active = activeHandlers.incrementAndGet();
        int max = maxActiveHandlers.accumulateAndGet(active, Math::max);
        Thread thread = Thread.currentThread();
        System.out.printf(
                "HANDLER_START ts=%d messageId=%d attempt=%d thread=%s daemon=%s active=%d"
                        + " max=%d%n",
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
            long chatId = message.getChat().getId();
            String text = message.getText();
            ctx.sendMessage(chatId, text).exec();
            System.out.printf(
                    "SEND_OK ts=%d messageId=%d thread=%s%n",
                    System.currentTimeMillis(), id, thread.getName());
        } catch (Throwable t) {
            System.out.printf(
                    "HANDLER_THROW ts=%d messageId=%d thread=%s ex=%s msg=%s%n",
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
                    "HANDLER_END ts=%d messageId=%d thread=%s%n",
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

    private static void runAsync2000(BotClient bot) throws Exception {
        int n = Integer.getInteger("asyncCount", 2000);
        CountDownLatch latch = new CountDownLatch(n);
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger fail = new AtomicInteger();
        System.out.printf("ASYNC_SUBMIT_START ts=%d n=%d%n", System.currentTimeMillis(), n);

        for (int i = 0; i < n; i++) {
            bot.context
                    .sendMessage(1L, "async-" + i)
                    .await(
                            new AsyncCallback<Message>() {
                                @Override
                                public void onSuccess(Message message) {
                                    ok.incrementAndGet();
                                    latch.countDown();
                                }

                                @Override
                                public void onFailure(Exception exception) {
                                    if (fail.incrementAndGet() <= 5) {
                                        System.out.printf(
                                                "ASYNC_FAIL ts=%d ex=%s msg=%s%n",
                                                System.currentTimeMillis(),
                                                exception.getClass().getName(),
                                                exception.getMessage());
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
