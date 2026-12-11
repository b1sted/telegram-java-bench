package tgbench.prod.mock;

/** One benchmark scenario served by the production-like mock. */
public record Scenario(
        String name,
        int updates,
        int sendMessageDelayMs,
        double retryAfterRatio,
        int expectedSends,
        int holdMaxSeconds,
        int warmupUpdates,
        String mode,
        String webhookUrl,
        String secretToken,
        int webhookConcurrency,
        int webhookTargetRps,
        long fileSizeBytes,
        int rateLimitGlobalPerSec,
        int rateLimitPerChatPerSec,
        int rateLimitBurst,
        int rateLimitBurstGlobal,
        int rateLimitBurstPerChat,
        int retryAfterSec) {

    public static final Scenario NONE =
            new Scenario(
                    "none", 0, 0, 0.0, 0, 0, 0, "polling", "", "", 64, 0, 0, 0, 0, 0, 0, 0, 1);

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

        if (mode == null || mode.isBlank()) {
            mode = "polling";
        }

        mode = mode.toLowerCase(java.util.Locale.ROOT);

        if (!mode.equals("polling") && !mode.equals("webhook")) {
            mode = "polling";
        }

        if (webhookUrl == null) {
            webhookUrl = "";
        }

        if (secretToken == null) {
            secretToken = "";
        }

        if (webhookConcurrency <= 0) {
            webhookConcurrency = 64;
        }

        if (webhookTargetRps < 0) {
            webhookTargetRps = 0;
        }

        if (fileSizeBytes < 0) {
            fileSizeBytes = 0;
        }

        if (rateLimitGlobalPerSec < 0) {
            rateLimitGlobalPerSec = 0;
        }

        if (rateLimitPerChatPerSec < 0) {
            rateLimitPerChatPerSec = 0;
        }

        if (rateLimitBurst < 0) {
            rateLimitBurst = 0;
        }

        if (rateLimitBurstGlobal < 0) {
            rateLimitBurstGlobal = 0;
        }

        if (rateLimitBurstPerChat < 0) {
            rateLimitBurstPerChat = 0;
        }

        if (retryAfterSec <= 0) {
            retryAfterSec = 1;
        }
    }

    public boolean isWebhook() {
        return mode.equals("webhook");
    }

    public boolean hasRateLimit() {
        return rateLimitGlobalPerSec > 0 || rateLimitPerChatPerSec > 0;
    }
}
