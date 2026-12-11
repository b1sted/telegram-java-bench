package tgbench.prod.common;

import java.io.IOException;
import java.io.InputStream;

/** Engine-neutral webhook entry point. */
@FunctionalInterface
public interface WebhookHandler {
    WebhookResponse handle(String secretTokenHeader, byte[] body);

    /**
     * Streaming variant. The default materialises the body and delegates to {@link #handle}, so
     * existing handlers keep working unchanged.
     */
    default WebhookResponse handleStream(String secretTokenHeader, InputStream bodyStream)
            throws IOException {
        return handle(secretTokenHeader, bodyStream.readAllBytes());
    }
}
