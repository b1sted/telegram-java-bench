package tgbench.prod.common;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.catalina.Context;
import org.apache.catalina.connector.Connector;
import org.apache.catalina.startup.Tomcat;

import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Embedded Tomcat engine.
 *
 * <p>{@code tomcat} uses a fixed platform pool of {@code THREADS}; {@code tomcat-vt} installs a
 * virtual-thread-per-task executor on the connector. Tomcat 10.1 accepts any
 * {@link java.util.concurrent.Executor} on the protocol handler, which is how the virtual variant
 * is wired without a special protocol class.
 */
public final class TomcatWebhookServer implements WebhookServer {
    private final BotConfig config;
    private final WebhookHandler handler;
    private final boolean virtualThreads;
    private Tomcat tomcat;
    private ExecutorService executor;

    public TomcatWebhookServer(
            BotConfig config, WebhookHandler handler, boolean virtualThreads) {
        this.config = config;
        this.handler = handler;
        this.virtualThreads = virtualThreads;
    }

    @Override
    public void start() {
        try {
            tomcat = new Tomcat();
            tomcat.setBaseDir(Files.createTempDirectory("prod-webhook-tomcat").toString());
            tomcat.setPort(config.webhookPort());
            Connector connector = tomcat.getConnector();

            executor =
                    virtualThreads
                            ? Executors.newVirtualThreadPerTaskExecutor()
                            : Executors.newFixedThreadPool(
                                    config.threads() > 0
                                            ? config.threads()
                                            : Math.max(
                                                    1,
                                                    Runtime.getRuntime()
                                                            .availableProcessors()),
                                    Thread.ofPlatform().name("tomcat-webhook-", 0).factory());
            connector.getProtocolHandler().setExecutor(executor);

            Context context = tomcat.addContext("", null);
            Tomcat.addServlet(context, "webhook", new WebhookServlet());
            context.addServletMappingDecoded(config.webhookPath(), "webhook");
            tomcat.start();
        } catch (Exception e) {
            throw new IllegalStateException("cannot start Tomcat webhook server", e);
        }
    }

    @Override
    public int port() {
        return config.webhookPort();
    }

    @Override
    public void close() {
        if (tomcat != null) {
            try {
                tomcat.stop();
                tomcat.destroy();
            } catch (Exception ignored) {
                // halt() is the normal shutdown path for the benchmark.
            } finally {
                tomcat = null;
            }
        }

        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    private final class WebhookServlet extends HttpServlet {
        @Override
        protected void doPost(HttpServletRequest request, HttpServletResponse response)
                throws IOException {
            byte[] body = request.getInputStream().readAllBytes();
            WebhookResponse result;

            try {
                result =
                        handler.handle(
                                request.getHeader(WebhookEndpoint.secretHeaderName()), body);
            } catch (Throwable t) {
                result = WebhookResponse.serverError();
            }

            response.setStatus(result.status());

            if (result.contentType() != null) {
                response.setContentType(result.contentType());
            }

            response.setContentLength(result.body().length);
            response.getOutputStream().write(result.body());
        }

        @Override
        protected void doGet(HttpServletRequest request, HttpServletResponse response) {
            response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }
}
