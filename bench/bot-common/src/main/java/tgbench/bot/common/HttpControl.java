package tgbench.bot.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Control-plane call used by s1a to tell the mock how many updates were handled. */
public final class HttpControl {
    private static final Logger log = LoggerFactory.getLogger(HttpControl.class);

    private HttpControl() {}

    public static void postDone(BotConfig config, int handled) {
        try {
            HttpClient client =
                    HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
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
