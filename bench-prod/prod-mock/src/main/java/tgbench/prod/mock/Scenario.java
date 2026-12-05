package tgbench.prod.mock;

/** One benchmark scenario served by the mock. */
public record Scenario(
        String name,
        int updates,
        int sendMessageDelayMs,
        double retryAfterRatio,
        int expectedSends,
        int holdMaxSeconds,
        int warmupUpdates) {

    public static final Scenario NONE = new Scenario("none", 0, 0, 0.0, 0, 0, 0);

    public Scenario {
        if (name == null || name.isBlank()) {
            name = "none";
        }

        if (sendMessageDelayMs < 0) {
            sendMessageDelayMs = 0;
        }

        if (retryAfterRatio < 0) {
            retryAfterRatio = 0;
        }

        if (retryAfterRatio > 1) {
            retryAfterRatio = 1;
        }

        if (expectedSends < 0) {
            expectedSends = 0;
        }

        if (holdMaxSeconds < 0) {
            holdMaxSeconds = 0;
        }

        if (warmupUpdates < 0) {
            warmupUpdates = 0;
        }
    }
}
