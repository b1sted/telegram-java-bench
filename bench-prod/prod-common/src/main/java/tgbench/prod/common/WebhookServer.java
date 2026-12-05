package tgbench.prod.common;

/** A started webhook server. Implementations keep non-daemon threads alive until close/halt. */
public interface WebhookServer extends AutoCloseable {
    void start();

    int port();

    @Override
    void close();
}
