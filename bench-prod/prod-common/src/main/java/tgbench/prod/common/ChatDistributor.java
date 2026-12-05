package tgbench.prod.common;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Wraps a sender and spreads calls over chats {@code 1..50}. Used by the w5 webhook path so the
 * mock's per-chat bucket is exercised even though the corpus chat ids are fixed.
 */
public final class ChatDistributor implements SendFunction {
    private static final int CHATS = 50;

    private final SendFunction delegate;
    private final AtomicInteger counter = new AtomicInteger();

    public ChatDistributor(SendFunction delegate) {
        this.delegate = delegate;
    }

    @Override
    public void send(long ignoredChatId, String text) throws Exception {
        long chatId = 1L + Math.floorMod(counter.getAndIncrement(), CHATS);
        delegate.send(chatId, text);
    }
}
