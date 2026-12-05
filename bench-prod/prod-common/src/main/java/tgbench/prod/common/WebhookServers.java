package tgbench.prod.common;

/** Creates the webhook server selected by {@code WEBHOOK_ENGINE}. */
public final class WebhookServers {
    private WebhookServers() {}

    public static WebhookServer create(BotConfig config, WebhookHandler handler) {
        String engine = config.webhookEngine();

        return switch (engine) {
            case "javalin" -> new JavalinWebhookServer(config, handler);
            case "tomcat" -> new TomcatWebhookServer(config, handler, config.virtualThreads());
            case "tomcat-vt" -> new TomcatWebhookServer(config, handler, true);
            case "netty" -> new NettyWebhookServer(config, handler);
            default -> throw new IllegalArgumentException("unknown WEBHOOK_ENGINE=" + engine);
        };
    }
}
