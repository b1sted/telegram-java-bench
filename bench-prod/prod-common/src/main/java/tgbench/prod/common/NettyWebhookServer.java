package tgbench.prod.common;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.HttpUtil;
import io.netty.handler.codec.http.HttpVersion;

/**
 * Pure Netty HTTP/1.1 webhook engine.
 *
 * <p>This engine deliberately keeps the pipeline minimal: codec, aggregator, handler. It is the
 * control group for Javalin and Tomcat, not an HTTP/2 server. Inbound webhook traffic from the mock
 * is HTTP/1.1 even when the outbound Bot API protocol is h2.
 */
public final class NettyWebhookServer implements WebhookServer {
    private static final int MAX_CONTENT_LENGTH = 16 * 1024 * 1024;

    private final BotConfig config;
    private final WebhookHandler handler;
    private EventLoopGroup boss;
    private EventLoopGroup worker;
    private Channel channel;

    public NettyWebhookServer(BotConfig config, WebhookHandler handler) {
        this.config = config;
        this.handler = handler;
    }

    @Override
    public void start() {
        boss = new NioEventLoopGroup(1);
        int threads =
                config.threads() > 0
                        ? config.threads()
                        : Math.max(1, Runtime.getRuntime().availableProcessors());
        worker = new NioEventLoopGroup(threads);

        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap
                    .group(boss, worker)
                    .channel(NioServerSocketChannel.class)
                    .childHandler(
                            new ChannelInitializer<SocketChannel>() {
                                @Override
                                protected void initChannel(SocketChannel socketChannel) {
                                    socketChannel
                                            .pipeline()
                                            .addLast(new HttpServerCodec())
                                            .addLast(new HttpObjectAggregator(MAX_CONTENT_LENGTH))
                                            .addLast(new WebhookHandlerAdapter());
                                }
                            });
            channel = bootstrap.bind("0.0.0.0", config.webhookPort()).sync().channel();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while binding Netty webhook", e);
        } catch (Exception e) {
            close();
            throw new IllegalStateException("cannot start Netty webhook server", e);
        }
    }

    @Override
    public int port() {
        return config.webhookPort();
    }

    @Override
    public void close() {
        if (channel != null) {
            channel.close().syncUninterruptibly();
            channel = null;
        }

        if (boss != null) {
            boss.shutdownGracefully().syncUninterruptibly();
            boss = null;
        }

        if (worker != null) {
            worker.shutdownGracefully().syncUninterruptibly();
            worker = null;
        }
    }

    private final class WebhookHandlerAdapter extends SimpleChannelInboundHandler<FullHttpRequest> {
        @Override
        protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest request) {
            byte[] body = new byte[request.content().readableBytes()];
            request.content().getBytes(request.content().readerIndex(), body);
            WebhookResponse result;

            try {
                result =
                        handler.handle(
                                request.headers()
                                        .get(WebhookEndpoint.secretHeaderName()),
                                body);
            } catch (Throwable t) {
                result = WebhookResponse.serverError();
            }

            FullHttpResponse response =
                    new DefaultFullHttpResponse(
                            HttpVersion.HTTP_1_1,
                            HttpResponseStatus.valueOf(result.status()),
                            Unpooled.wrappedBuffer(result.body()));

            if (result.contentType() != null) {
                response.headers().set(HttpHeaderNames.CONTENT_TYPE, result.contentType());
            }

            response.headers().setInt(HttpHeaderNames.CONTENT_LENGTH, result.body().length);
            boolean keepAlive = HttpUtil.isKeepAlive(request);
            HttpUtil.setKeepAlive(response, keepAlive);
            ctx.writeAndFlush(response)
                    .addListener(
                            (ChannelFutureListener)
                                    future -> {
                                        if (!keepAlive) {
                                            future.channel().close();
                                        }
                                    });
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            ctx.close();
        }
    }
}
