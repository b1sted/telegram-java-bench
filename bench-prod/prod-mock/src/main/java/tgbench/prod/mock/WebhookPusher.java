package tgbench.prod.mock;

import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.codec.http.DefaultFullHttpRequest;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpClientCodec;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpUtil;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.util.InsecureTrustManagerFactory;
import io.netty.util.AttributeKey;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Non-blocking webhook load generator.
 *
 * <p>The pusher keeps a fixed pool of HTTP/1.1 keep-alive connections (one request in flight per
 * connection) and reuses them for the whole scenario. A new {@code Bootstrap} or TLS context is
 * built once per scenario, never per request. All work happens on Netty event loops: there is no
 * {@code sync()}, {@code get()} or sleeping on the request path.
 */
public final class WebhookPusher {

    private static final AttributeKey<Integer> INDEX = AttributeKey.valueOf("prod.webhook.index");
    private static final AttributeKey<Long> START_NS =
            AttributeKey.valueOf("prod.webhook.startNs");
    private static final String SECRET_HEADER = "X-Telegram-Bot-Api-Secret-Token";
    private static final int MAX_RESPONSE_BYTES = 1_048_576;

    private final RunState state;
    private final EventLoopGroup group;
    private final AtomicInteger generation = new AtomicInteger();

    private volatile Generation current;

    public WebhookPusher(RunState state) {
        this.state = state;
        int loops =
                Integer.getInteger(
                        "prod.webhook.eventLoops",
                        Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors())));
        this.group =
                new NioEventLoopGroup(
                        Math.max(1, loops),
                        r -> {
                            Thread t = new Thread(r, "prod-webhook");
                            t.setDaemon(true);
                            return t;
                        });
    }

    /** Starts a new push generation for the scenario. */
    public void start(Scenario scenario) {
        stop();

        URI target;

        try {
            target = URI.create(scenario.webhookUrl());
        } catch (IllegalArgumentException e) {
            state.recordWebhookError();
            return;
        }

        String scheme = target.getScheme();

        if (scheme == null
                || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                || target.getHost() == null) {
            state.recordWebhookError();
            return;
        }

        int total = state.updatesCount();

        if (total <= 0) {
            return;
        }

        Generation gen =
                new Generation(
                        generation.incrementAndGet(),
                        target,
                        scenario.secretToken(),
                        scenario.webhookConcurrency(),
                        scenario.webhookTargetRps(),
                        total);
        current = gen;
        gen.start();
    }

    /** Stops the current generation without shutting down the client event loops. */
    public void stop() {
        Generation gen = current;
        current = null;
        generation.incrementAndGet();

        if (gen != null) {
            gen.stop();
        }
    }

    /** Shuts down the client event loop. */
    public void close() {
        stop();
        group.shutdownGracefully();
    }

    private static int port(URI uri) {
        if (uri.getPort() > 0) {
            return uri.getPort();
        }

        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private static String hostHeader(URI uri) {
        String host = uri.getHost();
        int port = port(uri);

        if ((port == 80 && "http".equalsIgnoreCase(uri.getScheme()))
                || (port == 443 && "https".equalsIgnoreCase(uri.getScheme()))) {
            return host;
        }

        return host + ":" + port;
    }

    private static String path(URI uri) {
        String path = uri.getRawPath();

        if (path == null || path.isEmpty()) {
            path = "/";
        }

        if (uri.getRawQuery() != null) {
            path = path + "?" + uri.getRawQuery();
        }

        return path;
    }

    /** One scenario run: its target, connection pool and request counter. */
    private final class Generation {
        private final int id;
        private final URI target;
        private final String secretToken;
        private final int concurrency;
        private final int targetRps;
        private final int total;
        private final String requestPath;
        private final String host;
        private final SslContext sslContext;
        private final Bootstrap bootstrap;
        private final Queue<Channel> idle = new ConcurrentLinkedQueue<>();
        private final Queue<Integer> retry = new ConcurrentLinkedQueue<>();
        private final Set<Channel> channels = ConcurrentHashMap.newKeySet();
        private final AtomicInteger next = new AtomicInteger();
        private final AtomicInteger connected = new AtomicInteger();
        private final AtomicInteger connecting = new AtomicInteger();
        private final AtomicBoolean running = new AtomicBoolean(true);

        private volatile ScheduledFuture<?> ticker;

        private Generation(
                int id,
                URI target,
                String secretToken,
                int concurrency,
                int targetRps,
                int total) {
            this.id = id;
            this.target = target;
            this.secretToken = secretToken == null ? "" : secretToken;
            this.concurrency = Math.max(1, concurrency);
            this.targetRps = targetRps;
            this.total = total;
            this.requestPath = path(target);
            this.host = hostHeader(target);
            this.sslContext = buildSslContext(target);
            this.bootstrap =
                    new Bootstrap()
                            .group(group)
                            .channel(NioSocketChannel.class)
                            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5_000)
                            .option(ChannelOption.TCP_NODELAY, true)
                            .option(ChannelOption.SO_KEEPALIVE, true)
                            .handler(
                                    new ChannelInitializer<SocketChannel>() {
                                        @Override
                                        protected void initChannel(SocketChannel channel) {
                                            if (sslContext != null) {
                                                channel.pipeline()
                                                        .addLast(
                                                                sslContext.newHandler(
                                                                        channel.alloc(),
                                                                        target.getHost(),
                                                                        port(target)));
                                            }

                                            channel.pipeline().addLast(new HttpClientCodec());
                                            channel.pipeline()
                                                    .addLast(
                                                            new HttpObjectAggregator(
                                                                    MAX_RESPONSE_BYTES));
                                            channel.pipeline()
                                                    .addLast(new ResponseHandler(Generation.this));
                                        }
                                    });
        }

        private void start() {
            for (int i = 0; i < concurrency; i++) {
                connect();
            }

            if (targetRps > 0) {
                long intervalNs = Math.max(1L, 1_000_000_000L / targetRps);
                ticker =
                        group.next()
                                .scheduleAtFixedRate(
                                        this::tick,
                                        0,
                                        intervalNs,
                                        TimeUnit.NANOSECONDS);
            } else {
                pump();
            }
        }

        private void stop() {
            if (!running.compareAndSet(true, false)) {
                return;
            }

            ScheduledFuture<?> currentTicker = ticker;

            if (currentTicker != null) {
                currentTicker.cancel(false);
                ticker = null;
            }

            for (Channel channel : channels) {
                channel.close();
            }

            channels.clear();
            idle.clear();
            retry.clear();
        }

        private boolean hasWork() {
            return next.get() < total || !retry.isEmpty();
        }

        private void connect() {
            if (!running.get() || !hasWork()) {
                return;
            }

            if (connected.get() + connecting.get() >= concurrency) {
                return;
            }

            connecting.incrementAndGet();
            ChannelFuture connect = bootstrap.connect(target.getHost(), port(target));
            connect.addListener(
                    (ChannelFutureListener)
                            future -> {
                                connecting.decrementAndGet();

                                if (!running.get()) {
                                    if (future.isSuccess()) {
                                        future.channel().close();
                                    }

                                    return;
                                }

                                if (!future.isSuccess()) {
                                    state.recordWebhookError();

                                    if (hasWork()) {
                                        group.next()
                                                .schedule(
                                                        this::connect,
                                                        50,
                                                        TimeUnit.MILLISECONDS);
                                    }

                                    return;
                                }

                                Channel channel = future.channel();
                                channels.add(channel);
                                connected.incrementAndGet();
                                idle.add(channel);
                                pump();
                            });
        }

        private void tick() {
            if (!running.get()) {
                return;
            }

            Channel channel = idle.poll();

            if (channel == null) {
                return;
            }

            Integer retryIndex = retry.poll();
            int index = retryIndex != null ? retryIndex : next.getAndIncrement();

            if (index >= total) {
                if (retryIndex == null) {
                    next.decrementAndGet();
                }

                idle.add(channel);
                return;
            }

            dispatch(channel, index);
        }

        private void pump() {
            if (!running.get() || targetRps > 0) {
                return;
            }

            while (true) {
                Channel channel = idle.poll();

                if (channel == null) {
                    return;
                }

                Integer retryIndex = retry.poll();
                int index = retryIndex != null ? retryIndex : next.getAndIncrement();

                if (index >= total) {
                    if (retryIndex == null) {
                        next.decrementAndGet();
                    }

                    idle.add(channel);
                    return;
                }

                dispatch(channel, index);
            }
        }

        private void dispatch(Channel channel, int index) {
            if (!running.get()) {
                retry.add(index);
                return;
            }

            if (!channel.isActive()) {
                retry.add(index);
                channel.close();
                return;
            }

            long startNs = System.nanoTime();
            channel.attr(INDEX).set(index);
            channel.attr(START_NS).set(startNs);
            state.recordWebhookSent(index);

            FullHttpRequest request =
                    new DefaultFullHttpRequest(
                            HttpVersion.HTTP_1_1,
                            HttpMethod.POST,
                            requestPath,
                            Unpooled.wrappedBuffer(state.corpusLine(index)));
            request.headers()
                    .set(HttpHeaderNames.HOST, host)
                    .set(HttpHeaderNames.CONTENT_TYPE, "application/json");
            HttpUtil.setContentLength(request, request.content().readableBytes());
            HttpUtil.setKeepAlive(request, true);

            if (!secretToken.isBlank()) {
                request.headers().set(SECRET_HEADER, secretToken);
            }

            channel.writeAndFlush(request)
                    .addListener(
                            write -> {
                                if (!write.isSuccess()) {
                                    state.recordWebhookError();
                                    channel.attr(INDEX).set(null);
                                    retry.add(index);
                                    channel.close();
                                }
                            });
        }

        private void release(Channel channel) {
            if (!running.get()) {
                channel.close();
                return;
            }

            idle.add(channel);
            pump();
        }

        private void channelLost(Channel channel) {
            channels.remove(channel);
            idle.remove(channel);
            connected.decrementAndGet();

            Integer index = channel.attr(INDEX).getAndSet(null);

            if (index != null) {
                retry.add(index);
            }

            if (running.get() && hasWork()) {
                group.next().schedule(this::connect, 10, TimeUnit.MILLISECONDS);
            }
        }

        private SslContext buildSslContext(URI target) {
            if (!"https".equalsIgnoreCase(target.getScheme())) {
                return null;
            }

            try {
                return SslContextBuilder.forClient()
                        .trustManager(InsecureTrustManagerFactory.INSTANCE)
                        .build();
            } catch (Exception e) {
                state.recordWebhookError();
                return null;
            }
        }
    }

    private final class ResponseHandler extends SimpleChannelInboundHandler<FullHttpResponse> {

        private final Generation generation;

        private ResponseHandler(Generation generation) {
            this.generation = generation;
        }

        @Override
        protected void channelRead0(ChannelHandlerContext ctx, FullHttpResponse response) {
            Channel channel = ctx.channel();
            Integer index = channel.attr(INDEX).getAndSet(null);
            Long startNs = channel.attr(START_NS).getAndSet(null);

            if (index == null || startNs == null) {
                generation.release(channel);
                return;
            }

            int status = response.status().code();

            if (status == 200) {
                state.recordWebhookAck(System.nanoTime() - startNs);
                handleInlineReply(response, index);
            } else {
                state.recordWebhookNon200();
            }

            generation.release(channel);
        }

        private void handleInlineReply(FullHttpResponse response, int pushedIndex) {
            if (response.content().readableBytes() == 0) {
                return;
            }

            String body =
                    response.content().toString(StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);

            if (!body.contains("\"method\"") || !body.contains("\"sendmessage\"")) {
                return;
            }

            try {
                BodyParser.Params params =
                        BodyParser.parse(response.content(), "application/json");
                int index = state.correlate(params.text());

                if (index < 0) {
                    index = pushedIndex;
                }

                state.recordWebhookInlineReply(index);
            } catch (Throwable ignored) {
                // A malformed inline reply must not break the push loop.
            }
        }

        @Override
        public void channelInactive(ChannelHandlerContext ctx) throws Exception {
            generation.channelLost(ctx.channel());
            super.channelInactive(ctx);
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            state.recordWebhookError();
            ctx.close();
        }
    }
}
