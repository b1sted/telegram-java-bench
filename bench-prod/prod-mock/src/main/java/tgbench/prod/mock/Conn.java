package tgbench.prod.mock;

/** Per-connection counters kept by the mock. */
public final class Conn {
    volatile int requests;
    volatile String protocol = "HTTP/1.1";
    volatile boolean bot;
}
