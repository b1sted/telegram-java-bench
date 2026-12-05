package tgbench.prod.common;

import java.nio.charset.StandardCharsets;

/** Minimal HTTP response returned by a webhook adapter. */
public record WebhookResponse(int status, String contentType, byte[] body) {
    private static final byte[] EMPTY = new byte[0];

    public static WebhookResponse ok() {
        return new WebhookResponse(200, "text/plain; charset=utf-8", EMPTY);
    }

    public static WebhookResponse json(String json) {
        return new WebhookResponse(
                200, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
    }

    public static WebhookResponse forbidden() {
        return new WebhookResponse(
                403, "text/plain; charset=utf-8", "forbidden".getBytes(StandardCharsets.UTF_8));
    }

    public static WebhookResponse badRequest() {
        return new WebhookResponse(
                400, "text/plain; charset=utf-8", "bad request".getBytes(StandardCharsets.UTF_8));
    }

    public static WebhookResponse serverError() {
        return new WebhookResponse(
                500,
                "text/plain; charset=utf-8",
                "internal server error".getBytes(StandardCharsets.UTF_8));
    }
}
