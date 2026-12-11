package tgbench.prod.common;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.function.Function;

/**
 * Shared webhook semantics: secret check, update parsing, ACK mode selection and inline replies.
 *
 * <p>{@code ACK_MODE=reply} returns a {@code sendMessage} JSON object in the 200 response body. The
 * mock records that as an inline reply; no outbound Bot API call is made for the reply itself.
 */
public final class WebhookEndpoint implements WebhookHandler {
    private static final String SECRET_HEADER = "X-Telegram-Bot-Api-Secret-Token";

    private final BotConfig config;
    private final CommonHandler handler;
    private final ExecutorService executor;
    private final Function<byte[], UpdateView> parser;
    private final UpdateSideEffect sideEffect;
    private final Function<InputStream, UpdateView> streamParser;

    public WebhookEndpoint(
            BotConfig config,
            CommonHandler handler,
            ExecutorService executor,
            Function<byte[], UpdateView> parser) {
        this(config, handler, executor, parser, null);
    }

    public WebhookEndpoint(
            BotConfig config,
            CommonHandler handler,
            ExecutorService executor,
            Function<byte[], UpdateView> parser,
            UpdateSideEffect sideEffect) {
        this(config, handler, executor, parser, sideEffect, null);
    }

    /**
     * @param streamParser optional parser that consumes the request body directly. When it is
     *     {@code null} the streaming path falls back to {@code bodyStream.readAllBytes()} and the
     *     byte-array parser.
     */
    public WebhookEndpoint(
            BotConfig config,
            CommonHandler handler,
            ExecutorService executor,
            Function<byte[], UpdateView> parser,
            UpdateSideEffect sideEffect,
            Function<InputStream, UpdateView> streamParser) {
        this.config = config;
        this.handler = handler;
        this.executor = executor;
        this.parser = parser;
        this.sideEffect = sideEffect;
        this.streamParser = streamParser;
    }

    @Override
    public WebhookResponse handle(String secretTokenHeader, byte[] body) {
        if (!config.webhookSkipSecretHeader() && !secretMatches(secretTokenHeader)) {
            return WebhookResponse.forbidden();
        }

        UpdateView update;

        try {
            update = parser.apply(body);
        } catch (Throwable e) {
            return WebhookResponse.badRequest();
        }

        return dispatch(update);
    }

    /**
     * Streaming path. Parsing always happens on the calling (HTTP) thread, even in
     * {@code ACK_MODE=async}: Jetty may close the request stream as soon as the handler returns,
     * so only the already parsed {@link UpdateView} is handed to the background executor.
     */
    @Override
    public WebhookResponse handleStream(String secretTokenHeader, InputStream bodyStream)
            throws IOException {
        if (!config.webhookSkipSecretHeader() && !secretMatches(secretTokenHeader)) {
            return WebhookResponse.forbidden();
        }

        UpdateView update;

        try {
            if (streamParser != null) {
                update = streamParser.apply(bodyStream);
            } else {
                update = parser.apply(bodyStream.readAllBytes());
            }
        } catch (Throwable e) {
            return WebhookResponse.badRequest();
        }

        return dispatch(update);
    }

    private WebhookResponse dispatch(UpdateView update) {
        if (config.webhookReply()) {
            runSideEffect(update);
            CommonHandler.Reply reply = handler.handleInline(update);

            if (reply == null) {
                return WebhookResponse.ok();
            }

            return WebhookResponse.json(replyJson(reply));
        }

        Runnable work =
                () -> {
                    runSideEffect(update);
                    handler.handle(update);
                };

        if (config.webhookAsync()) {
            executor.execute(work);
            return WebhookResponse.ok();
        }

        work.run();
        return WebhookResponse.ok();
    }

    private void runSideEffect(UpdateView update) {
        if (sideEffect == null) {
            return;
        }

        try {
            sideEffect.accept(update);
        } catch (Throwable e) {
            handler.fail(update, e);
        }
    }

    private boolean secretMatches(String header) {
        String expected = config.webhookSecret();

        if (expected == null || expected.isBlank()) {
            return true;
        }

        if (header == null) {
            return false;
        }

        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), header.getBytes(StandardCharsets.UTF_8));
    }

    private String replyJson(CommonHandler.Reply reply) {
        StringBuilder sb = new StringBuilder(160);
        sb.append('{');
        Json.key(sb, "method");
        Json.string(sb, "sendMessage");
        sb.append(',');
        Json.key(sb, "chat_id");
        sb.append(reply.chatId());
        sb.append(',');
        Json.key(sb, "text");
        Json.string(sb, reply.text());
        sb.append('}');
        return sb.toString();
    }

    public static String secretHeaderName() {
        return SECRET_HEADER;
    }
}
