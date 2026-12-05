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
import io.netty.handler.codec.http.HttpVersion;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.util.InsecureTrustManagerFactory;
import io.netty.util.AttributeKey;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Non-blocking webhook load generator. One update is posted per HTTP request from the corpus; the
 * pusher never blocks the server event loop and never sleeps in a request path.
 */
public final class WebhookPusher {

    private static final AttributeKey<Integer> INDEX = AttributeKey.valueOf("prod.webhook.index");
    private static final AttributeKey<Long> START_NS =
            AttributeKey.valueOf("prod.webhook.startNs");
    private static final AttributeKey<Integer> GENERATION =
            AttributeKey.valueOf("prod.webhook.generation");
    private static final AttributeKey<AtomicBoolean> DONE =
            AttributeKey.valueOf("prod.webhook.done");

    private final RunState state;
    private final EventLoopGroup group;
    private final Bootstrap bootstrap;
    private final AtomicInteger generation = new AtomicInteger();

    private volatile boolean running;
    private volatile URI uri;
    private volatile String secretToken = "";
    private volatile int concurrency = 64;
    private volatile int targetRps;
    private volatile int total;
    private volatile ScheduledFuture<?> ticker;
    private final AtomicInteger next = new AtomicInteger();
    private final AtomicInteger inFlight = new AtomicInteger();

    public WebhookPusher(RunState state) {
        this.state = state;
        this.group =
                new NioEventLoopGroup(
                        1,
                        r -> {
                            Thread t = new Thread(r, "prod-webhook");
                            t.setDaemon(true);
                            return t;
                        });
        this.bootstrap =
                new Bootstrap()
                        .group(group)
                        .channel(NioSocketChannel.class)
                        .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5_000)
                        .option(ChannelOption.TCP_NODELAY, true)
                        .handler(
                                new ChannelInitializer<SocketChannel>() {
                                    @Override
                                    protected void initChannel(SocketChannel channel) throws Exception {
                                        URI target = uri;

                                        if (target != null && "https".equals(target.getScheme())) {
                                            SslContext ssl =
                                                    SslContextBuilder.forClient()
                                                            .trustManager(
                                                                    InsecureTrustManagerFactory
                                                                            .INSTANCE)
                                                            .build();
                                            channel.pipeline()
                                                    .addLast(
                                                            ssl.newHandler(
                                                                    channel.alloc(),
                                                                    target.getHost(),
                                                                    port(target)));
                                        }

                                        channel.pipeline().addLast(new HttpClientCodec());
                                        channel.pipeline()
                                                .addLast(new HttpObjectAggregator(1_048_576));
                                        channel.pipeline().addLast(new ResponseHandler());
                                    }
                                });
    }

    /** Starts a new push generation for the scenario. */
    public void start(Scenario scenario, Corpus corpus) {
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

        this.uri = target;
        this.secretToken = scenario.secretToken();
        this.concurrency = scenario.webhookConcurrency();
        this.targetRps = scenario.webhookTargetRps();
        this.total = state.updatesCount();
        this.next.set(0);
        this.inFlight.set(0);

        int gen = generation.incrementAndGet();
        this.running = true;

        if (targetRps > 0) {
            long intervalNs = Math.max(1L, 1_000_000_000L / targetRps);
            ticker =
                    group.next()
                            .scheduleAtFixedRate(
                                    () -> tick(gen),
                                    0,
                                    intervalNs,
                                    TimeUnit.NANOSECONDS);
        } else {
            group.next().execute(() -> pump(gen));
        }
    }

    /** Stops the current generation without shutting down the client event loop. */
    public void stop() {
        running = false;
        generation.incrementAndGet();
        ScheduledFuture<?> current = ticker;

        if (current != null) {
            current.cancel(false);
            ticker = null;
        }
    }

    /** Shuts down the client event loop. */
    public void close() {
        stop();
        group.shutdownGracefully();
    }

    private void tick(int gen) {
        if (!running || gen != generation.get()) {
            return;
        }

        if (inFlight.get() >= concurrency) {
            return;
        }

        int index = next.getAndIncrement();

        if (index >= total) {
            next.decrementAndGet();
            return;
        }

        dispatch(index, gen);
    }

    private void pump(int gen) {
        while (running && gen == generation.get()) {
            if (inFlight.get() >= concurrency) {
                return;
            }

            int index = next.getAndIncrement();

            if (index >= total) {
                next.decrementAndGet();
                return;
            }

            dispatch(index, gen);
        }
    }

    private void dispatch(int index, int gen) {
        URI target = uri;

        if (target == null) {
            return;
        }

        inFlight.incrementAndGet();
        state.recordWebhookSent(index);

        ChannelFuture connect = bootstrap.connect(target.getHost(), port(target));
        connect.addListener(
                (ChannelFutureListener)
                        future -> {
                            if (!future.isSuccess()) {
                                state.recordWebhookError();
                                completeSlot(gen);
                                return;
                            }

                            Channel channel = future.channel();
                            channel.attr(INDEX).set(index);
                            channel.attr(START_NS).set(System.nanoTime());
                            channel.attr(GENERATION).set(gen);
                            channel.attr(DONE).set(new AtomicBoolean());

                            String path = target.getRawPath();

                            if (path == null || path.isEmpty()) {
                                path = "/";
                            }

                            if (target.getRawQuery() != null) {
                                path = path + "?" + target.getRawQuery();
                            }

                            FullHttpRequest request =
                                    new DefaultFullHttpRequest(
                                            HttpVersion.HTTP_1_1,
                                            HttpMethod.POST,
                                            path,
                                            Unpooled.wrappedBuffer(state.corpus().line(index)));
                            request.headers()
                                    .set(HttpHeaderNames.HOST, hostHeader(target))
                                    .set(HttpHeaderNames.CONTENT_TYPE, "application/json")
                                    .set(HttpHeaderNames.CONNECTION, "close")
                                    .setInt(
                                            HttpHeaderNames.CONTENT_LENGTH,
                                            request.content().readableBytes());

                            if (!secretToken.isBlank()) {
                                request.headers()
                                        .set("X-Telegram-Bot-Api-Secret-Token", secretToken);
                            }

                            channel.writeAndFlush(request)
                                    .addListener(
                                            write -> {
                                                if (!write.isSuccess()) {
                                                    state.recordWebhookError();
                                                    finish(channel);
                                                }
                                            });
                        });
    }

    private void completeSlot(int gen) {
        if (gen != generation.get()) {
            return;
        }

        inFlight.decrementAndGet();

        if (targetRps == 0) {
            pump(gen);
        }
    }

    private void finish(Channel channel) {
        AtomicBoolean done = channel.attr(DONE).get();

        if (done != null && !done.compareAndSet(false, true)) {
            return;
        }

        Integer gen = channel.attr(GENERATION).get();
        channel.close();

        if (gen != null) {
            completeSlot(gen);
        }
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

    private final class ResponseHandler extends SimpleChannelInboundHandler<FullHttpResponse> {

        @Override
        protected void channelRead0(ChannelHandlerContext ctx, FullHttpResponse response) {
            Channel channel = ctx.channel();
            Integer index = channel.attr(INDEX).get();
            Long startNs = channel.attr(START_NS).get();
            Integer gen = channel.attr(GENERATION).get();

            if (index == null || startNs == null || gen == null) {
                finish(channel);
                return;
            }

            if (gen != generation.get()) {
                finish(channel);
                return;
            }

            int status = response.status().code();

            if (status == 200) {
                state.recordWebhookAck(System.nanoTime() - startNs);
                handleInlineReply(response, index);
            } else {
                state.recordWebhookNon200();
            }

            finish(channel);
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
            finish(ctx.channel());
            super.channelInactive(ctx);
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            state.recordWebhookError();
            finish(ctx.channel());
        }
    }
}
