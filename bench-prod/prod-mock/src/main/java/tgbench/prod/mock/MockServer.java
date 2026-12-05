package tgbench.prod.mock;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.epoll.Epoll;
import io.netty.channel.epoll.EpollEventLoopGroup;
import io.netty.channel.epoll.EpollServerSocketChannel;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http2.Http2FrameCodecBuilder;
import io.netty.handler.codec.http2.Http2MultiplexHandler;
import io.netty.handler.codec.http2.Http2Settings;
import io.netty.handler.codec.http2.Http2StreamFrameToHttpObjectCodec;
import io.netty.handler.ssl.ApplicationProtocolConfig;
import io.netty.handler.ssl.ApplicationProtocolNames;
import io.netty.handler.ssl.ApplicationProtocolNegotiationHandler;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;

import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/** Netty-based production-like Telegram Bot API mock and benchmark control server. */
public final class MockServer {

    private static final int MAX_CONTENT_LENGTH = 64 * 1024 * 1024;

    private MockServer() {}

    public static void main(String[] args) throws Exception {
        MockConfig config = MockConfig.parse(args);
        Running running = start(config);

        System.out.printf(
                Locale.ROOT,
                "PROD_MOCK_READY ts=%d transport=%s %s corpusUpdates=%d baseUpdateId=%d"
                        + " boundPort=%d%n",
                System.currentTimeMillis(),
                running.state().config().tls() ? "tls" : "plain",
                config.describe(),
                running.state().corpus().size(),
                running.state().corpus().baseId(),
                running.port());
        System.out.flush();

        Runtime.getRuntime()
                .addShutdownHook(
                        new Thread(
                                () -> {
                                    System.out.printf(
                                            Locale.ROOT,
                                            "PROD_MOCK_STOP ts=%d%n",
                                            System.currentTimeMillis());
                                    running.close();
                                },
                                "prod-mock-shutdown"));

        try {
            running.channel().closeFuture().sync();
        } finally {
            running.close();
        }
    }

    /** Starts the mock and returns a handle that owns all event loops. */
    public static Running start(MockConfig config) throws Exception {
        if (config.tls()) {
            if (!Files.exists(config.certPath())) {
                throw new IllegalArgumentException(
                        "TLS certificate not found: " + config.certPath().toAbsolutePath());
            }

            if (!Files.exists(config.keyPath())) {
                throw new IllegalArgumentException(
                        "TLS key not found: " + config.keyPath().toAbsolutePath());
            }
        }

        Corpus corpus = Corpus.load(config.corpusPath());
        RunState state = new RunState(corpus, config);

        boolean epoll = Epoll.isAvailable();
        String transport = epoll ? "epoll" : "nio";
        state.setServerInfo(transport, config.eventLoops());

        EventLoopGroup boss = epoll ? new EpollEventLoopGroup(1) : new NioEventLoopGroup(1);
        EventLoopGroup worker =
                epoll
                        ? new EpollEventLoopGroup(config.eventLoops())
                        : new NioEventLoopGroup(config.eventLoops());
        SslContext sslContext = config.tls() ? buildSslContext(config) : null;

        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap
                    .group(boss, worker)
                    .channel(epoll ? EpollServerSocketChannel.class : NioServerSocketChannel.class)
                    .option(ChannelOption.SO_BACKLOG, 1_024)
                    .option(ChannelOption.SO_REUSEADDR, true)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
                    .childHandler(
                            new ChannelInitializer<SocketChannel>() {
                                @Override
                                protected void initChannel(SocketChannel channel) {
                                    ChannelPipeline pipeline = channel.pipeline();

                                    if (sslContext == null) {
                                        configureHttp1(pipeline, state);
                                        return;
                                    }

                                    pipeline.addLast(sslContext.newHandler(channel.alloc()));
                                    pipeline.addLast(new AlpnHandler(state, config));
                                }
                            });

            Channel channel = bootstrap.bind(config.host(), config.port()).sync().channel();
            int boundPort = ((InetSocketAddress) channel.localAddress()).getPort();
            state.setBoundPort(boundPort);
            return new Running(state, channel, boss, worker, boundPort);
        } catch (Throwable t) {
            boss.shutdownGracefully();
            worker.shutdownGracefully();
            state.shutdown();
            throw t;
        }
    }

    private static SslContext buildSslContext(MockConfig config) throws Exception {
        List<String> protocols =
                config.alpn().equals("h2")
                        ? List.of(ApplicationProtocolNames.HTTP_2)
                        : List.of(ApplicationProtocolNames.HTTP_1_1);
        ApplicationProtocolConfig alpn =
                new ApplicationProtocolConfig(
                        ApplicationProtocolConfig.Protocol.ALPN,
                        ApplicationProtocolConfig.SelectorFailureBehavior.NO_ADVERTISE,
                        ApplicationProtocolConfig.SelectedListenerFailureBehavior.ACCEPT,
                        protocols);

        // SslContextBuilder builds a JdkSslContext by default; keep the explicit ALPN order.
        return SslContextBuilder.forServer(config.certPath().toFile(), config.keyPath().toFile())
                .applicationProtocolConfig(alpn)
                .build();
    }

    private static void configureHttp1(ChannelPipeline pipeline, RunState state) {
        pipeline.addLast(new HttpServerCodec());
        pipeline.addLast(new HttpObjectAggregator(MAX_CONTENT_LENGTH));
        pipeline.addLast(new MockHandler(state, true));
    }

    private static void configureHttp2(ChannelHandlerContext ctx, RunState state) {
        ChannelPipeline pipeline = ctx.pipeline();
        pipeline.addLast(new ConnectionCounter(state));
        // The benchmark uses many small, concurrent streams. Netty's default
        // 64 KiB initial window is unnecessarily tight for this workload and
        // makes the HTTP/2 server look slower than it is. Advertise a larger
        // per-stream window and a high stream limit so the client (OkHttp or
        // java.net.http) can multiplex the same concurrency as HTTP/1.1.
        Http2Settings settings =
                new Http2Settings()
                        .initialWindowSize(1 << 20)
                        .maxConcurrentStreams(1_024)
                        .maxHeaderListSize(64 * 1024);
        pipeline.addLast(Http2FrameCodecBuilder.forServer().initialSettings(settings).build());
        pipeline.addLast(
                new Http2MultiplexHandler(
                        new ChannelInitializer<Channel>() {
                            @Override
                            protected void initChannel(Channel channel) {
                                channel.pipeline()
                                        .addLast(new Http2StreamFrameToHttpObjectCodec(true));
                                channel.pipeline()
                                        .addLast(new HttpObjectAggregator(MAX_CONTENT_LENGTH));
                                channel.pipeline().addLast(new MockHandler(state, false));
                            }
                        }));
    }

    /** Counts the TLS/TCP connection once, not every multiplexed HTTP/2 stream. */
    private static final class ConnectionCounter extends ChannelInboundHandlerAdapter {
        private final RunState state;
        private boolean opened;

        private ConnectionCounter(RunState state) {
            this.state = state;
        }

        @Override
        public void handlerAdded(ChannelHandlerContext ctx) throws Exception {
            // ALPN installs this handler after the raw channel became active, so
            // channelActive() may have fired before the counter joined the pipeline.
            if (ctx.channel().isActive()) {
                open(ctx);
            }

            super.handlerAdded(ctx);
        }

        @Override
        public void channelActive(ChannelHandlerContext ctx) throws Exception {
            open(ctx);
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
            if (opened) {
                opened = false;
                state.onConnectionClose(ctx.channel());
            }

            super.channelInactive(ctx);
        }
    }

    private static final class AlpnHandler extends ApplicationProtocolNegotiationHandler {
        private final RunState state;
        private final MockConfig config;

        private AlpnHandler(RunState state, MockConfig config) {
            super(
                    config.alpn().equals("h2")
                            ? ApplicationProtocolNames.HTTP_2
                            : ApplicationProtocolNames.HTTP_1_1);
            this.state = state;
            this.config = config;
        }

        @Override
        protected void configurePipeline(ChannelHandlerContext ctx, String protocol) {
            state.recordTlsHandshake();

            if (ApplicationProtocolNames.HTTP_2.equals(protocol)) {
                configureHttp2(ctx, state);
                return;
            }

            if (!ApplicationProtocolNames.HTTP_1_1.equals(protocol)) {
                state.recordProtocolError();
            }

            configureHttp1(ctx.pipeline(), state);
        }
    }

    /** Live server handle used by tests and the calibrator. */
    public static final class Running implements AutoCloseable {
        private final RunState state;
        private final Channel channel;
        private final EventLoopGroup boss;
        private final EventLoopGroup worker;
        private final int port;
        private final AtomicBoolean closed = new AtomicBoolean();

        private Running(
                RunState state,
                Channel channel,
                EventLoopGroup boss,
                EventLoopGroup worker,
                int port) {
            this.state = state;
            this.channel = channel;
            this.boss = boss;
            this.worker = worker;
            this.port = port;
        }

        public RunState state() {
            return state;
        }

        public Channel channel() {
            return channel;
        }

        public int port() {
            return port;
        }

        @Override
        public void close() {
            if (!closed.compareAndSet(false, true)) {
                return;
            }

            channel.close().syncUninterruptibly();
            state.shutdown();
            boss.shutdownGracefully().syncUninterruptibly();
            worker.shutdownGracefully().syncUninterruptibly();
        }
    }
}
