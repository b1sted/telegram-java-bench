package tgbench.prod.mock;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.CompositeByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.DefaultHttpContent;
import io.netty.handler.codec.http.DefaultHttpResponse;
import io.netty.handler.codec.http.DefaultLastHttpContent;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpResponse;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpUtil;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.handler.codec.http.LastHttpContent;
import io.netty.handler.codec.http.QueryStringDecoder;
import io.netty.handler.codec.http.multipart.Attribute;
import io.netty.handler.codec.http.multipart.DefaultHttpDataFactory;
import io.netty.handler.codec.http.multipart.FileUpload;
import io.netty.handler.codec.http.multipart.HttpPostRequestDecoder;
import io.netty.handler.codec.http.multipart.InterfaceHttpData;
import io.netty.handler.codec.http2.Http2StreamFrameToHttpObjectCodec;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Netty HTTP handler for the Telegram Bot API surface and the runner control API. */
public final class MockHandler extends SimpleChannelInboundHandler<FullHttpRequest> {

    private static final byte[] GET_ME =
            ("{\"ok\":true,\"result\":{\"id\":1,\"is_bot\":true,"
                            + "\"first_name\":\"Bench\",\"username\":\"bench_bot\"}}")
                    .getBytes(StandardCharsets.UTF_8);
    private static final byte[] RESULT_TRUE =
            "{\"ok\":true,\"result\":true}".getBytes(StandardCharsets.UTF_8);
    private static final byte[] EMPTY_UPDATES =
            "{\"ok\":true,\"result\":[]}".getBytes(StandardCharsets.UTF_8);
    private static final byte[] NOT_FOUND =
            "{\"ok\":false,\"error_code\":404,"
                    .concat("\"description\":\"Not Found\"}")
                    .getBytes(StandardCharsets.UTF_8);
    private static final byte[] BAD_REQUEST =
            "{\"ok\":false,\"error_code\":400,"
                    .concat("\"description\":\"Bad Request\"}")
                    .getBytes(StandardCharsets.UTF_8);
    private static final byte[] UPDATES_PREFIX =
            "{\"ok\":true,\"result\":[".getBytes(StandardCharsets.UTF_8);
    private static final byte[] UPDATES_SUFFIX = "]}".getBytes(StandardCharsets.UTF_8);
    private static final byte[] COMMA = ",".getBytes(StandardCharsets.UTF_8);
    private static final byte[] STREAM_BYTES = new byte[64 * 1024];

    private static final boolean DEBUG = System.getenv("MOCK_DEBUG") != null;

    private final RunState state;
    private final boolean countConnections;
    private boolean opened;

    public MockHandler(RunState state) {
        this(state, true);
    }

    public MockHandler(RunState state, boolean countConnections) {
        this.state = state;
        this.countConnections = countConnections;
    }

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) throws Exception {
        // HTTP/1.1 over TLS installs this handler after ALPN, i.e. after the
        // channel became active. Count that connection too, but only once.
        if (countConnections && ctx.channel().isActive()) {
            open(ctx);
        }

        super.handlerAdded(ctx);
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        if (countConnections) {
            open(ctx);
        }

        super.channelActive(ctx);
    }

    private void open(ChannelHandlerContext ctx) {
        if (!opened) {
            opened = true;
            state.onConnectionOpen(ctx.channel());
        }
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        if (countConnections && opened) {
            opened = false;
            state.onConnectionClose(ctx.channel());
        }

        super.channelInactive(ctx);
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest request) {
        state.inFlightStart();
        boolean keepAlive = HttpUtil.isKeepAlive(request);

        if (!request.decoderResult().isSuccess()) {
            state.recordProtocolError();
            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
            return;
        }

        try {
            QueryStringDecoder decoder = new QueryStringDecoder(request.uri());
            String path = decoder.path();
            String protocol = protocol(ctx, request);

            // Control-plane requests never touch the Bot API counters.
            if (path.startsWith("/_control/")) {
                handleControl(ctx, request, decoder, keepAlive);
                return;
            }

            if (path.startsWith("/file/")) {
                handleFileDownload(ctx, keepAlive, protocol);
                return;
            }

            if (!path.startsWith("/bot")) {
                respondBytes(ctx, keepAlive, 404, NOT_FOUND);
                return;
            }

            BotPath botPath = parseBotPath(path);

            if (botPath == null) {
                state.recordBotRequest(
                        ctx.channel(), "none", "none", protocol, request.content().readableBytes());
                respondBytes(ctx, keepAlive, 404, NOT_FOUND);
                return;
            }

            state.recordBotRequest(
                    ctx.channel(),
                    botPath.methodLower(),
                    botPath.pathCase(),
                    protocol,
                    request.content().readableBytes());

            if (DEBUG && botPath.methodLower().equals("getupdates")) {
                System.out.println(
                        "DBG body=" + request.content().toString(StandardCharsets.UTF_8));
            }

            switch (botPath.methodLower()) {
                case "getme" -> respondBytes(ctx, keepAlive, 200, GET_ME);
                case "deletewebhook",
                        "setwebhook",
                        "setmycommands",
                        "deletemycommands",
                        "setmydescription",
                        "setmyname",
                        "setmyprofilephoto",
                        "setchatmenubutton",
                        "logout" ->
                        respondBytes(ctx, keepAlive, 200, RESULT_TRUE);
                case "getupdates" -> handleGetUpdates(ctx, request, keepAlive, true);
                case "sendmessage" -> handleSendMessage(ctx, request, keepAlive);
                case "getfile" -> handleGetFile(ctx, keepAlive);
                case "senddocument" -> handleSendDocument(ctx, request, keepAlive);
                default -> respondBytes(ctx, keepAlive, 404, NOT_FOUND);
            }
        } catch (Throwable t) {
            state.recordProtocolError();

            if (DEBUG) {
                System.out.println("DBG request parse error: " + t);
            }

            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        if (!(cause instanceof java.io.IOException)) {
            state.recordProtocolError();
        }

        if (DEBUG) {
            System.out.println("DBG channel exception: " + cause);
        }

        FullHttpResponse response =
                new DefaultFullHttpResponse(
                        HttpVersion.HTTP_1_1,
                        HttpResponseStatus.BAD_REQUEST,
                        Unpooled.wrappedBuffer(BAD_REQUEST));
        response.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=utf-8");
        HttpUtil.setContentLength(response, BAD_REQUEST.length);
        HttpUtil.setKeepAlive(response, false);
        ctx.writeAndFlush(response).addListener(ChannelFutureListener.CLOSE);
    }

    // ---- Bot API ---------------------------------------------------------

    private void handleGetUpdates(
            ChannelHandlerContext ctx,
            FullHttpRequest request,
            boolean keepAlive,
            boolean allowHold) {
        BodyParser.Params params;

        try {
            params =
                    BodyParser.parse(
                            request.content(), request.headers().get(HttpHeaderNames.CONTENT_TYPE));
        } catch (Throwable t) {
            state.recordProtocolError();
            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
            return;
        }

        serveGetUpdates(ctx, params, keepAlive, allowHold);
    }

    private void serveGetUpdates(
            ChannelHandlerContext ctx,
            BodyParser.Params params,
            boolean keepAlive,
            boolean allowHold) {
        long offset = params.hasOffset() ? params.offset() : Long.MIN_VALUE;

        if (offset == -1) {
            // Telebof's skipOldUpdates probe: return empty, change nothing.
            if (DEBUG) {
                System.out.println("DBG getUpdates offset=-1 -> empty (state unchanged)");
            }

            respondBytes(ctx, keepAlive, 200, EMPTY_UPDATES);
            return;
        }

        state.ack(offset);
        int start = state.availableStart(offset);

        if (DEBUG) {
            System.out.printf(
                    "DBG getUpdates offset=%d hasTimeout=%s timeout=%d start=%d "
                            + "updates=%d completed=%s scenario=%s%n",
                    offset,
                    params.hasTimeout(),
                    params.timeout(),
                    start,
                    state.updatesCount(),
                    state.isCompleted(),
                    state.scenario().name());
        }

        if (start >= state.updatesCount()) {
            boolean canHold =
                    allowHold
                            && !state.isCompleted()
                            && params.hasTimeout()
                            && params.timeout() > 0;

            if (canHold) {
                long holdMs = params.timeout() * 1_000L;
                long capSeconds = state.effectiveHoldMaxSeconds();

                if (capSeconds > 0) {
                    holdMs = Math.min(holdMs, capSeconds * 1_000L);
                }

                if (holdMs > 0) {
                    new PendingPollImpl(ctx, params, keepAlive, holdMs);
                    return;
                }
            }

            respondBytes(ctx, keepAlive, 200, EMPTY_UPDATES);
            return;
        }

        int end = state.availableEnd(start, params.hasLimit() ? params.limit() : 100);
        state.recordDeliveries(start, end);
        respondBuf(ctx, keepAlive, 200, buildUpdates(ctx, start, end));
    }

    private ByteBuf buildUpdates(ChannelHandlerContext ctx, int start, int end) {
        CompositeByteBuf composite = ctx.alloc().compositeBuffer((end - start) * 2 + 2);
        composite.addComponent(true, Unpooled.wrappedBuffer(UPDATES_PREFIX));

        for (int i = start; i < end; i++) {
            if (i > start) {
                composite.addComponent(true, Unpooled.wrappedBuffer(COMMA));
            }

            composite.addComponent(true, Unpooled.wrappedBuffer(state.corpusLine(i)));
        }

        composite.addComponent(true, Unpooled.wrappedBuffer(UPDATES_SUFFIX));
        return composite;
    }

    private void handleSendMessage(
            ChannelHandlerContext ctx, FullHttpRequest request, boolean keepAlive) {
        BodyParser.Params params;

        try {
            params =
                    BodyParser.parse(
                            request.content(), request.headers().get(HttpHeaderNames.CONTENT_TYPE));
        } catch (Throwable t) {
            state.recordProtocolError();
            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
            return;
        }

        if (!params.hasChatId() || !params.hasText()) {
            state.recordProtocolError();
            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
            return;
        }

        state.recordSendAttempt();
        int retryAfter = state.tryAcquireRateLimit(params.chatId());

        if (retryAfter > 0) {
            respondRateLimited(ctx, keepAlive, retryAfter);
            return;
        }

        // Optionally inject a 429 so the bot's retry path is exercised.
        double retryRatio = state.retryAfterRatio();

        if (retryRatio > 0 && ThreadLocalRandom.current().nextDouble() < retryRatio) {
            respondRateLimited(ctx, keepAlive, state.scenario().retryAfterSec());
            return;
        }

        // Count only accepted sendMessage requests, from acceptance until the
        // response is written. Control-plane and rate-limited requests must not
        // inflate this gauge.
        state.sendInFlightStart();
        int index = state.correlate(params.text());

        if (DEBUG) {
            System.out.println("DBG send corr=" + index + " text=" + abbreviate(params.text()));
        }

        state.recordReply(index);
        int messageId = state.nextMessageId();
        byte[] body = sendMessageResult(messageId, params);
        int delayMs = state.sendMessageDelayMs();

        if (delayMs > 0) {
            ctx.executor()
                    .schedule(
                            () -> {
                                state.sendInFlightEnd();
                                respondBytes(ctx, keepAlive, 200, body);
                            },
                            delayMs,
                            TimeUnit.MILLISECONDS);
        } else {
            state.sendInFlightEnd();
            respondBytes(ctx, keepAlive, 200, body);
        }
    }

    private void handleGetFile(ChannelHandlerContext ctx, boolean keepAlive) {
        long size = state.fileSizeBytes();
        String id = "prod-file-" + size;
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"ok\":true,\"result\":{");
        Json.key(sb, "file_id");
        Json.string(sb, id);
        sb.append(',');
        Json.key(sb, "file_unique_id");
        Json.string(sb, "prod-unique-" + size);
        sb.append(',');
        Json.key(sb, "file_size");
        sb.append(size);
        sb.append(',');
        Json.key(sb, "file_path");
        Json.string(sb, "documents/bench-" + size + ".bin");
        sb.append("}}");
        respondBytes(ctx, keepAlive, 200, sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private void handleFileDownload(
            ChannelHandlerContext ctx, boolean keepAlive, String protocol) {
        state.recordBotRequest(ctx.channel(), "file", "none", protocol, 0);
        long total = state.fileSizeBytes();
        HttpResponse response =
                new DefaultHttpResponse(HttpVersion.HTTP_1_1, HttpResponseStatus.OK);
        response.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/octet-stream");
        response.headers().set(HttpHeaderNames.CONTENT_LENGTH, total);
        HttpUtil.setKeepAlive(response, keepAlive);
        ctx.write(response);

        long remaining = total;

        if (remaining == 0) {
            ChannelFuture future = ctx.writeAndFlush(LastHttpContent.EMPTY_LAST_CONTENT);
            state.inFlightEnd();

            if (!keepAlive) {
                future.addListener(ChannelFutureListener.CLOSE);
            }

            return;
        }

        while (remaining > 0) {
            int chunkSize = (int) Math.min(remaining, STREAM_BYTES.length);
            ByteBuf chunk = Unpooled.wrappedBuffer(STREAM_BYTES, 0, chunkSize);
            state.addBytesOut(chunkSize);
            remaining -= chunkSize;

            if (remaining == 0) {
                ChannelFuture future =
                        ctx.writeAndFlush(new DefaultLastHttpContent(chunk));
                state.inFlightEnd();

                if (!keepAlive) {
                    future.addListener(ChannelFutureListener.CLOSE);
                }
            } else {
                ctx.writeAndFlush(new DefaultHttpContent(chunk));
            }
        }
    }

    private void handleSendDocument(
            ChannelHandlerContext ctx, FullHttpRequest request, boolean keepAlive) {
        HttpPostRequestDecoder decoder;

        try {
            decoder =
                    new HttpPostRequestDecoder(
                            new DefaultHttpDataFactory(DefaultHttpDataFactory.MINSIZE), request);
        } catch (Throwable t) {
            state.recordProtocolError();
            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
            return;
        }

        long chatId = Long.MIN_VALUE;
        String caption = null;
        long fileSize = 0;

        try {
            List<InterfaceHttpData> parts = decoder.getBodyHttpDatas();

            for (InterfaceHttpData part : parts) {
                if (part.getHttpDataType() == InterfaceHttpData.HttpDataType.Attribute) {
                    Attribute attribute = (Attribute) part;
                    String name = attribute.getName();

                    if (name.equals("chat_id")) {
                        chatId = Long.parseLong(attribute.getValue().trim());
                    } else if (name.equals("caption")) {
                        caption = attribute.getValue();
                    }
                } else if (part.getHttpDataType() == InterfaceHttpData.HttpDataType.FileUpload) {
                    FileUpload upload = (FileUpload) part;
                    fileSize = upload.length();
                }
            }
        } catch (Throwable t) {
            state.recordProtocolError();
            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
            return;
        } finally {
            decoder.destroy();
        }

        if (chatId == Long.MIN_VALUE) {
            state.recordProtocolError();
            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
            return;
        }

        state.recordSendAttempt();
        int retryAfter = state.tryAcquireRateLimit(chatId);

        if (retryAfter > 0) {
            respondRateLimited(ctx, keepAlive, retryAfter);
            return;
        }

        int index = state.correlate(caption);
        state.recordReply(index);
        int messageId = state.nextMessageId();
        byte[] body = sendDocumentResult(messageId, chatId, caption, fileSize);
        respondBytes(ctx, keepAlive, 200, body);
    }

    private static byte[] sendMessageResult(int messageId, BodyParser.Params params) {
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"ok\":true,\"result\":{\"message_id\":").append(messageId);
        sb.append(
                ",\"from\":{\"id\":1,\"is_bot\":true,\"first_name\":\"Bench\","
                        + "\"username\":\"bench_bot\"}");
        sb.append(",\"date\":").append(System.currentTimeMillis() / 1_000L);
        sb.append(",\"chat\":{\"id\":")
                .append(params.chatId())
                .append(",\"type\":\"")
                .append(params.chatId() < 0 ? "group" : "private")
                .append("\"}");
        sb.append(",\"text\":");

        if (params.textJsonLiteral() != null) {
            sb.append(params.textJsonLiteral());
        } else {
            Json.string(sb, params.text());
        }

        sb.append("}}");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] sendDocumentResult(
            int messageId, long chatId, String caption, long fileSize) {
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"ok\":true,\"result\":{\"message_id\":").append(messageId);
        sb.append(",\"date\":").append(System.currentTimeMillis() / 1_000L);
        sb.append(",\"chat\":{\"id\":")
                .append(chatId)
                .append(",\"type\":\"")
                .append(chatId < 0 ? "group" : "private")
                .append("\"}");

        if (caption != null) {
            sb.append(",\"caption\":");
            Json.string(sb, caption);
        }

        sb.append(",\"document\":{");
        Json.key(sb, "file_id");
        Json.string(sb, "upload-" + fileSize);
        sb.append(',');
        Json.key(sb, "file_unique_id");
        Json.string(sb, "upload-unique-" + fileSize);
        sb.append(',');
        Json.key(sb, "file_name");
        Json.string(sb, "bench-upload.bin");
        sb.append(',');
        Json.key(sb, "file_size");
        sb.append(fileSize);
        sb.append("}}}");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    // ---- control API -----------------------------------------------------

    private void handleControl(
            ChannelHandlerContext ctx,
            FullHttpRequest request,
            QueryStringDecoder decoder,
            boolean keepAlive) {
        state.addBytesIn(request.content().readableBytes());
        String action = decoder.path().substring("/_control/".length());

        switch (action) {
            case "reset" -> {
                state.reset(true);
                respondBytes(ctx, keepAlive, 200, "{\"ok\":true}".getBytes(StandardCharsets.UTF_8));
            }
            case "scenario" -> handleScenario(ctx, request, keepAlive);
            case "done" -> {
                int handled = BodyParser.parseHandled(request.content());
                state.done(handled);
                respondBytes(
                        ctx,
                        keepAlive,
                        200,
                        state.statsJson(state.isCompleted()).getBytes(StandardCharsets.UTF_8));
            }
            case "await" -> handleAwait(ctx, decoder, keepAlive);
            case "stats" ->
                    respondBytes(
                            ctx,
                            keepAlive,
                            200,
                            state.statsJson(state.isCompleted()).getBytes(StandardCharsets.UTF_8));
            case "dump" -> handleDump(ctx, decoder, keepAlive);
            default -> respondBytes(ctx, keepAlive, 404, NOT_FOUND);
        }
    }

    private void handleScenario(
            ChannelHandlerContext ctx, FullHttpRequest request, boolean keepAlive) {
        BodyParser.ScenarioParams params;

        try {
            params = BodyParser.parseScenario(request.content());
        } catch (Throwable t) {
            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
            return;
        }

        String name = params.name().toLowerCase(Locale.ROOT);

        if (!name.equals("s1")
                && !name.equals("s2")
                && !name.equals("s3")
                && !name.equals("w1")
                && !name.equals("w2")
                && !name.equals("w3")
                && !name.equals("w4")
                && !name.equals("w5")) {
            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
            return;
        }

        int updates = name.equals("s3") ? 0 : params.updates();
        Scenario scenario =
                new Scenario(
                        name,
                        updates,
                        params.sendMessageDelayMs(),
                        params.retryAfterRatio(),
                        params.expectedSends(),
                        params.holdMaxSeconds(),
                        params.warmupUpdates(),
                        params.mode(),
                        params.webhookUrl(),
                        params.secretToken(),
                        params.webhookConcurrency(),
                        params.webhookTargetRps(),
                        params.fileSizeBytes(),
                        params.rateLimitGlobalPerSec(),
                        params.rateLimitPerChatPerSec(),
                        params.rateLimitBurst(),
                        params.rateLimitBurstGlobal(),
                        params.rateLimitBurstPerChat(),
                        params.retryAfterSec());
        state.applyScenario(scenario);

        StringBuilder sb = new StringBuilder(512);
        sb.append("{\"ok\":true,\"scenario\":{");
        Json.key(sb, "name");
        Json.string(sb, scenario.name());
        sb.append(',');
        Json.key(sb, "updates");
        sb.append(scenario.updates());
        sb.append(',');
        Json.key(sb, "effective_updates");
        sb.append(state.updatesCount());
        sb.append(',');
        Json.key(sb, "expectedSends");
        sb.append(scenario.expectedSends());
        sb.append(',');
        Json.key(sb, "sendMessageDelayMs");
        sb.append(scenario.sendMessageDelayMs());
        sb.append(',');
        Json.key(sb, "retryAfterRatio");
        Json.number(sb, scenario.retryAfterRatio());
        sb.append(',');
        Json.key(sb, "holdMaxSeconds");
        sb.append(state.effectiveHoldMaxSeconds());
        sb.append(',');
        Json.key(sb, "warmupUpdates");
        sb.append(scenario.warmupUpdates());
        sb.append(',');
        Json.key(sb, "mode");
        Json.string(sb, scenario.mode());
        sb.append(',');
        Json.key(sb, "webhookUrl");
        Json.string(sb, scenario.webhookUrl());
        sb.append(',');
        Json.key(sb, "fileSizeBytes");
        sb.append(scenario.fileSizeBytes());
        sb.append(',');
        Json.key(sb, "rateLimitGlobalPerSec");
        sb.append(scenario.rateLimitGlobalPerSec());
        sb.append(',');
        Json.key(sb, "rateLimitPerChatPerSec");
        sb.append(scenario.rateLimitPerChatPerSec());
        sb.append(',');
        Json.key(sb, "rateLimitBurst");
        sb.append(scenario.rateLimitBurst());
        sb.append(',');
        Json.key(sb, "rateLimitBurstGlobal");
        sb.append(scenario.rateLimitBurstGlobal());
        sb.append(',');
        Json.key(sb, "rateLimitBurstPerChat");
        sb.append(scenario.rateLimitBurstPerChat());
        sb.append(',');
        Json.key(sb, "retryAfterSec");
        sb.append(scenario.retryAfterSec());
        sb.append("}}");
        respondBytes(ctx, keepAlive, 200, sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private void handleAwait(
            ChannelHandlerContext ctx, QueryStringDecoder decoder, boolean keepAlive) {
        double timeoutSec = 30.0;
        String value =
                decoder.parameters().getOrDefault("timeoutSec", List.of()).stream()
                        .findFirst()
                        .orElse(null);

        if (value != null && !value.isBlank()) {
            try {
                timeoutSec = Double.parseDouble(value);
            } catch (NumberFormatException e) {
                respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
                return;
            }
        }

        AtomicBoolean responded = new AtomicBoolean();
        Runnable reply =
                () -> {
                    if (responded.compareAndSet(false, true)) {
                        respondBytes(
                                ctx,
                                keepAlive,
                                200,
                                state.statsJson(state.isCompleted())
                                        .getBytes(StandardCharsets.UTF_8));
                    }
                };

        if (state.isCompleted() || timeoutSec <= 0) {
            reply.run();
            return;
        }

        CompletableFuture<Void> completion = state.completionFuture();
        completion.whenComplete((ignored, error) -> ctx.executor().execute(reply));
        long timeoutMs = (long) (timeoutSec * 1_000.0);
        ctx.executor().schedule(reply, timeoutMs, TimeUnit.MILLISECONDS);
    }

    private void handleDump(
            ChannelHandlerContext ctx, QueryStringDecoder decoder, boolean keepAlive) {
        String value =
                decoder.parameters().getOrDefault("path", List.of()).stream()
                        .findFirst()
                        .orElse(null);

        if (value == null || value.isBlank()) {
            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
            return;
        }

        Path path;

        try {
            path = Path.of(value);
        } catch (Throwable t) {
            respondBytes(ctx, keepAlive, 400, BAD_REQUEST);
            return;
        }

        CompletableFuture.runAsync(
                () -> {
                    try {
                        int rows = state.dumpCsv(path);
                        String json =
                                "{\"ok\":true,\"path\":"
                                        + Json.quote(path.toAbsolutePath().toString())
                                        + ",\"rows\":"
                                        + rows
                                        + "}";
                        ctx.executor()
                                .execute(
                                        () ->
                                                respondBytes(
                                                        ctx,
                                                        keepAlive,
                                                        200,
                                                        json.getBytes(StandardCharsets.UTF_8)));
                    } catch (Throwable t) {
                        String json =
                                "{\"ok\":false,\"error_code\":400,\"description\":"
                                        + Json.quote(String.valueOf(t.getMessage()))
                                        + "}";
                        ctx.executor()
                                .execute(
                                        () ->
                                                respondBytes(
                                                        ctx,
                                                        keepAlive,
                                                        400,
                                                        json.getBytes(StandardCharsets.UTF_8)));
                    }
                },
                state.ioExecutor());
    }

    // ---- HTTP plumbing ---------------------------------------------------

    private void respondRateLimited(
            ChannelHandlerContext ctx, boolean keepAlive, int retryAfterSec) {
        String body =
                "{\"ok\":false,\"error_code\":429,"
                        + "\"description\":\"Too Many Requests: retry after "
                        + retryAfterSec
                        + "\","
                        + "\"parameters\":{\"retry_after\":"
                        + retryAfterSec
                        + "}}";
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        FullHttpResponse response =
                new DefaultFullHttpResponse(
                        HttpVersion.HTTP_1_1,
                        HttpResponseStatus.TOO_MANY_REQUESTS,
                        Unpooled.wrappedBuffer(bytes));
        response.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=utf-8");
        response.headers().set(HttpHeaderNames.RETRY_AFTER, retryAfterSec);
        HttpUtil.setContentLength(response, bytes.length);
        HttpUtil.setKeepAlive(response, keepAlive);
        state.addBytesOut(bytes.length);
        state.inFlightEnd();
        ChannelFuture future = ctx.writeAndFlush(response);

        if (!keepAlive) {
            future.addListener(ChannelFutureListener.CLOSE);
        }
    }

    private void respondBytes(
            ChannelHandlerContext ctx, boolean keepAlive, int status, byte[] body) {
        respondBuf(ctx, keepAlive, status, Unpooled.wrappedBuffer(body));
    }

    private void respondBuf(
            ChannelHandlerContext ctx, boolean keepAlive, int status, ByteBuf body) {
        FullHttpResponse response =
                new DefaultFullHttpResponse(
                        HttpVersion.HTTP_1_1, HttpResponseStatus.valueOf(status), body);
        response.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=utf-8");
        HttpUtil.setContentLength(response, body.readableBytes());
        HttpUtil.setKeepAlive(response, keepAlive);
        state.addBytesOut(body.readableBytes());
        state.inFlightEnd();
        ChannelFuture future = ctx.writeAndFlush(response);

        if (!keepAlive) {
            future.addListener(ChannelFutureListener.CLOSE);
        }
    }

    private static String protocol(ChannelHandlerContext ctx, FullHttpRequest request) {
        if (ctx.pipeline().get(Http2StreamFrameToHttpObjectCodec.class) != null) {
            return "HTTP/2";
        }

        return request.protocolVersion().text();
    }

    private static String abbreviate(String value) {
        if (value == null) {
            return "null";
        }

        String oneLine = value.replace('\n', ' ').replace('\r', ' ');
        return oneLine.length() <= 80 ? oneLine : oneLine.substring(0, 80) + "...";
    }

    private static BotPath parseBotPath(String path) {
        String[] segments = path.split("/", -1);

        if (segments.length < 3 || !segments[1].toLowerCase(Locale.ROOT).startsWith("bot")) {
            return null;
        }

        String method = segments[2];

        if (method.isEmpty()) {
            return null;
        }

        String lower = method.toLowerCase(Locale.ROOT);
        String pathCase;

        if (method.equals(lower)) {
            pathCase = "lower";
        } else if (method.equals(method.toUpperCase(Locale.ROOT))) {
            pathCase = "upper";
        } else {
            pathCase = "mixed";
        }

        return new BotPath(lower, pathCase);
    }

    private record BotPath(String methodLower, String pathCase) {}

    /** A parked long poll; either the timer fires, or new data flushes it early. */
    private final class PendingPollImpl implements PendingPoll {
        private final ChannelHandlerContext ctx;
        private final BodyParser.Params params;
        private final boolean keepAlive;
        private final AtomicBoolean done = new AtomicBoolean();
        private final ScheduledFuture<?> timer;

        private PendingPollImpl(
                ChannelHandlerContext ctx,
                BodyParser.Params params,
                boolean keepAlive,
                long holdMs) {
            this.ctx = ctx;
            this.params = params;
            this.keepAlive = keepAlive;
            this.timer =
                    ctx.executor()
                            .schedule(
                                    () -> {
                                        if (done.compareAndSet(false, true)) {
                                            state.removePending(this);
                                            respondBytes(ctx, keepAlive, 200, EMPTY_UPDATES);
                                        }
                                    },
                                    holdMs,
                                    TimeUnit.MILLISECONDS);
            state.addPending(this);
        }

        @Override
        public void flush() {
            if (done.compareAndSet(false, true)) {
                timer.cancel(false);
                state.removePending(this);
                ctx.executor().execute(() -> serveGetUpdates(ctx, params, keepAlive, false));
            }
        }

        @Override
        public void cancelEmpty() {
            if (done.compareAndSet(false, true)) {
                timer.cancel(false);
                state.removePending(this);
                ctx.executor().execute(() -> respondBytes(ctx, keepAlive, 200, EMPTY_UPDATES));
            }
        }
    }
}
