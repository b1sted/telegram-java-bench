package tgbench.bot.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Tests for the bounded and chat-sharded handler dispatchers. */
class HandlerDispatcherTest {

    @Test
    void orderByChatPreservesFifoPerChat() throws Exception {
        int shards = 8;
        int chats = 24;
        int perChat = 100;
        HandlerDispatcher dispatcher =
                HandlerDispatcher.fromConfig(config(shards, 0, "unbounded", true));
        Map<Long, List<Integer>> seen = new ConcurrentHashMap<>();
        CountDownLatch done = new CountDownLatch(chats * perChat);

        try {
            for (int seq = 0; seq < perChat; seq++) {
                for (long chat = 1; chat <= chats; chat++) {
                    long chatId = chat;
                    int order = seq;
                    dispatcher.submit(
                            chatId,
                            () -> {
                                seen.computeIfAbsent(
                                                chatId,
                                                ignored ->
                                                        Collections.synchronizedList(
                                                                new ArrayList<>()))
                                        .add(order);
                                done.countDown();
                            });
                }
            }

            assertTrue(done.await(20, TimeUnit.SECONDS), "handlers did not finish");
        } finally {
            dispatcher.close();
        }

        assertEquals(chats, seen.size());

        for (long chat = 1; chat <= chats; chat++) {
            List<Integer> orders = seen.get(chat);
            assertEquals(perChat, orders.size());
            List<Integer> expected = new ArrayList<>(perChat);

            for (int i = 0; i < perChat; i++) {
                expected.add(i);
            }

            assertEquals(expected, orders, "chat " + chat + " was reordered");
        }
    }

    @Test
    void semaphoreBackPressureBoundsOutstandingTasks() throws Exception {
        HandlerDispatcher dispatcher =
                HandlerDispatcher.fromConfig(config(8, 4, "semaphore", false));
        CountDownLatch fourStarted = new CountDownLatch(4);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch completed = new CountDownLatch(5);
        CountDownLatch fifthReturned = new CountDownLatch(1);
        AtomicInteger running = new AtomicInteger();
        AtomicInteger maxRunning = new AtomicInteger();

        try {
            for (int i = 0; i < 4; i++) {
                dispatcher.submit(
                        1L,
                        () -> {
                            int now = running.incrementAndGet();
                            maxRunning.accumulateAndGet(now, Math::max);
                            fourStarted.countDown();

                            try {
                                release.await();
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }

                            running.decrementAndGet();
                            completed.countDown();
                        });
            }

            assertTrue(fourStarted.await(5, TimeUnit.SECONDS), "four tasks should start");

            Thread fifth =
                    new Thread(
                            () -> {
                                dispatcher.submit(
                                        1L,
                                        () -> {
                                            int now = running.incrementAndGet();
                                            maxRunning.accumulateAndGet(now, Math::max);
                                            running.decrementAndGet();
                                            completed.countDown();
                                        });
                                fifthReturned.countDown();
                            },
                            "fifth-submit");
            fifth.start();

            assertFalse(
                    fifthReturned.await(200, TimeUnit.MILLISECONDS),
                    "submit must block while all permits are held");

            release.countDown();
            assertTrue(fifthReturned.await(5, TimeUnit.SECONDS), "fifth submit did not unblock");
            assertTrue(completed.await(5, TimeUnit.SECONDS), "tasks did not complete");
            fifth.join(5_000);

            assertTrue(
                    maxRunning.get() <= 4,
                    "more than QUEUE_CAPACITY tasks ran at once: " + maxRunning.get());
        } finally {
            release.countDown();
            dispatcher.close();
        }
    }

    private static BotConfig config(
            int threads, int queueCapacity, String queuePolicy, boolean orderByChat) {
        return new BotConfig(
                "test",
                "http://127.0.0.1:1",
                "123456:TESTTOKEN",
                "s1b",
                0,
                0,
                0,
                "sync",
                "tuned",
                "metrics.json",
                threads,
                "platform",
                2,
                2,
                0,
                0,
                0,
                queueCapacity,
                queuePolicy,
                orderByChat,
                0,
                0,
                0);
    }
}
