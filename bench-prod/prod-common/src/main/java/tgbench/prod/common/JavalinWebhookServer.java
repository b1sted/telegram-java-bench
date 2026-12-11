package tgbench.prod.common;

import io.javalin.Javalin;
import org.eclipse.jetty.util.thread.QueuedThreadPool;

/**
 * Javalin/Jetty webhook engine.
 *
 * <p>Jetty owns the HTTP threads. In {@code ACK_MODE=async} the shared executor takes over after
 * the 200 has been produced. Javalin 7 can also run its own handlers on virtual threads via
 * {@code ConcurrencyConfig.useVirtualThreads}.
 */
public final class JavalinWebhookServer implements WebhookServer {
    private final BotConfig config;
    private final WebhookHandler handler;
    private Javalin app;

    public JavalinWebhookServer(BotConfig config, WebhookHandler handler) {
        this.config = config;
        this.handler = handler;
    }

    @Override
    public void start() {
        app =
                Javalin.create(
                        cfg -> {
                            cfg.http.defaultContentType = "application/json";

                            if (config.virtualThreads()) {
                                cfg.concurrency.useVirtualThreads = true;
                            } else if (config.webhookThreads() > 0) {
                                cfg.jetty.threadPool =
                                        new QueuedThreadPool(config.webhookThreads());
                            }
                        });
        app.unsafe.routes.post(
                config.webhookPath(),
                ctx -> {
                    String secret =
                            config.webhookSkipSecretHeader()
                                    ? null
                                    : ctx.header(WebhookEndpoint.secretHeaderName());
                    WebhookResponse response =
                            config.webhookStreamParse()
                                    ? handler.handleStream(secret, ctx.bodyInputStream())
                                    : handler.handle(secret, ctx.bodyAsBytes());
                    ctx.status(response.status());

                    if (response.contentType() != null) {
                        ctx.contentType(response.contentType());
                    }

                    ctx.result(response.body());
                });
        app.start("0.0.0.0", config.webhookPort());
    }

    @Override
    public int port() {
        return config.webhookPort();
    }

    @Override
    public void close() {
        if (app != null) {
            app.stop();
            app = null;
        }
    }
}
