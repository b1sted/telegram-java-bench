package tgbench.prod.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Control-plane call used by w1 to tell the mock how many updates were handled.
 *
 * <p>The client uses the JVM default SSL context, so {@code https://} works whenever the mock's CA
 * is in the JVM truststore ({@code -Djavax.net.ssl.trustStore=...}). TLS verification is not
 * disabled: the benchmark should fail loudly if the certificate is wrong.
 */
public final class HttpControl {
    private static final Logger log = LoggerFactory.getLogger(HttpControl.class);

    private HttpControl() {}

    public static void postDone(BotConfig config, int handled) {
        try {
            HttpClient client =
                    HttpClient.newBuilder()
                            .version(config.httpClientVersion())
                            .connectTimeout(Duration.ofSeconds(2))
                            .build();
            HttpRequest request =
                    HttpRequest.newBuilder(URI.create(config.controlUrl("done")))
                            .timeout(Duration.ofSeconds(5))
                            .header("Content-Type", "application/json")
                            .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                            "{\"handled\":" + handled + "}"))
                            .build();
            HttpResponse<Void> response =
                    client.send(request, HttpResponse.BodyHandlers.discarding());

            if (response.statusCode() / 100 != 2) {
                log.warn("control done returned HTTP {}", response.statusCode());
            }
        } catch (Exception e) {
            log.warn("control done failed: {}", e.toString());
        }
    }
}
