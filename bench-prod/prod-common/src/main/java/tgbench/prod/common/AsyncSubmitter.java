package tgbench.prod.common;

import java.util.function.Consumer;

/** Adapter over each library's asynchronous send API. */
@FunctionalInterface
public interface AsyncSubmitter {
    void submit(long chatId, String text, Runnable onSuccess, Consumer<Throwable> onFailure)
            throws Exception;
}
