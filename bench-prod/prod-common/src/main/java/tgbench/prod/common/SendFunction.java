package tgbench.prod.common;

/** Synchronous send primitive supplied by each bot implementation. */
@FunctionalInterface
public interface SendFunction {
    void send(long chatId, String text) throws Exception;
}
