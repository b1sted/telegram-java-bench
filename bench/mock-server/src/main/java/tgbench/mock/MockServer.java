package tgbench.mock;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.epoll.Epoll;
import io.netty.channel.epoll.EpollEventLoopGroup;
import io.netty.channel.epoll.EpollServerSocketChannel;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;

import java.util.Locale;

/** Netty-based Telegram Bot API mock and benchmark control server. */
public final class MockServer {

    private MockServer() {}

    public static void main(String[] args) throws Exception {
        MockConfig config = MockConfig.parse(args);
        Corpus corpus = Corpus.load(config.corpusPath());
        RunState state = new RunState(corpus, config);

        // Prefer epoll on Linux; fall back to NIO elsewhere.
        boolean epoll = Epoll.isAvailable();
        String transport = epoll ? "epoll" : "nio";
        state.setServerInfo(transport, config.eventLoops());

        EventLoopGroup boss = epoll ? new EpollEventLoopGroup(1) : new NioEventLoopGroup(1);
        EventLoopGroup worker =
                epoll
                        ? new EpollEventLoopGroup(config.eventLoops())
                        : new NioEventLoopGroup(config.eventLoops());

        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap
                    .group(boss, worker)
                    .channel(epoll ? EpollServerSocketChannel.class : NioServerSocketChannel.class)
                    .option(ChannelOption.SO_BACKLOG, 1_024)
                    .option(ChannelOption.SO_REUSEADDR, true)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
                    // The pipeline is HTTP codec -> aggregator -> mock handler.
                    .childHandler(
                            new ChannelInitializer<SocketChannel>() {
                                @Override
                                protected void initChannel(SocketChannel channel) {
                                    channel.pipeline().addLast(new HttpServerCodec());
                                    channel.pipeline().addLast(new HttpObjectAggregator(1_048_576));
                                    channel.pipeline().addLast(new MockHandler(state));
                                }
                            });

            Channel channel = bootstrap.bind(config.host(), config.port()).sync().channel();
            System.out.printf(
                    Locale.ROOT,
                    "MOCK_READY ts=%d transport=%s epollReason=%s %s corpusUpdates=%d"
                            + " baseUpdateId=%d%n",
                    System.currentTimeMillis(),
                    transport,
                    epoll ? "available" : String.valueOf(Epoll.unavailabilityCause()),
                    config.describe(),
                    corpus.size(),
                    corpus.baseId());
            System.out.flush();

            Runtime.getRuntime()
                    .addShutdownHook(
                            new Thread(
                                    () -> {
                                        System.out.printf(
                                                Locale.ROOT,
                                                "MOCK_STOP ts=%d%n",
                                                System.currentTimeMillis());
                                        channel.close();
                                        boss.shutdownGracefully();
                                        worker.shutdownGracefully();
                                    },
                                    "mock-shutdown"));

            // Block the main thread until the channel is closed.
            channel.closeFuture().sync();
        } finally {
            boss.shutdownGracefully().sync();
            worker.shutdownGracefully().sync();
        }
    }
}
