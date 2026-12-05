package tgbench.prod.common;

/** Engine-neutral webhook entry point. */
@FunctionalInterface
public interface WebhookHandler {
    WebhookResponse handle(String secretTokenHeader, byte[] body);
}
