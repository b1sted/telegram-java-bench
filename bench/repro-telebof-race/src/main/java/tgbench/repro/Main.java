package tgbench.repro;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import io.github.natanimn.telebof.BotClient;

import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.util.DefaultGetUpdatesGenerator;
import org.telegram.telegrambots.longpolling.util.DefaultLongPollingUpdateConsumer;
import org.telegram.telegrambots.meta.TelegramUrl;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * Minimal reproduction of the Telebof 2.3.0 shared Request.Builder race.
 *
 * <p>The server counts every expected unique text. A request whose body was paired with another
 * call's URL/body shows up as a duplicate + a loss. When polling runs in parallel, URL/body mixes
 * across getUpdates/sendMessage are additionally visible as wrong-method / wrong-body requests.
 */
public final class Main {
    private static final String TOKEN = "123456:TESTTOKEN";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> KNOWN_METHODS =
            Set.of(
                    "getme",
                    "deletewebhook",
                    "setwebhook",
                    "setmycommands",
                    "deletemycommands",
                    "setmydescription",
                    "setmyname",
                    "setmyprofilephoto",
                    "setchatmenubutton");

    private Main() {}

    public static void main(String[] args) throws Exception {
        Map<String, String> options = parseArgs(args);
        String library = options.getOrDefault("library", "telebof");
        int threads = Integer.parseInt(options.getOrDefault("threads", "4"));
        int calls = Integer.parseInt(options.getOrDefault("calls", "20000"));
        boolean polling = Boolean.parseBoolean(options.getOrDefault("polling", "false"));
        int port = Integer.parseInt(options.getOrDefault("port", "0"));
        int pollHoldMs = Integer.parseInt(options.getOrDefault("poll-hold-ms", "0"));
        int telebofThreads = Integer.parseInt(options.getOrDefault("telebof-threads", "2"));
        String runId = options.getOrDefault("run-id", Long.toHexString(System.nanoTime()));

        Stats stats = new Stats(runId, threads, calls);
        HttpServer server = startServer(port, pollHoldMs, stats);
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();

        ClientBundle bundle = createClient(library, baseUrl, polling, telebofThreads);
        Sender sender = bundle.sender();

        if (polling) {
            Thread.sleep(300);
        }

        ExecutorService workers =
                Executors.newFixedThreadPool(
                        threads, Thread.ofPlatform().name("sender-", 0).factory());
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicLong clientErrors = new AtomicLong();
        long wallStart = System.nanoTime();

        for (int thread = 0; thread < threads; thread++) {
            final int threadIndex = thread;
            workers.submit(
                    () -> {
                        ready.countDown();

                        try {
                            start.await();

                            for (int i = threadIndex; i < calls; i += threads) {
                                String text = stats.text(threadIndex, i);
                                long chatId = stats.chatId(threadIndex);

                                try {
                                    sender.send(chatId, text);
                                } catch (Throwable t) {
                                    long count = clientErrors.incrementAndGet();

                                    if (count <= 5) {
                                        System.out.printf(
                                                "CLIENT_ERROR library=%s thread=%d i=%d ex=%s"
                                                        + " msg=%s%n",
                                                library,
                                                threadIndex,
                                                i,
                                                t.getClass().getName(),
                                                t.getMessage());
                                    }
                                }
                            }
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        } finally {
                            done.countDown();
                        }
                    });
        }

        ready.await(10, TimeUnit.SECONDS);
        start.countDown();
        done.await(300, TimeUnit.SECONDS);
        workers.shutdownNow();
        long wallMs = (System.nanoTime() - wallStart) / 1_000_000L;
        Thread.sleep(300);

        Result result = stats.result(clientErrors.get(), wallMs);
        server.stop(0);

        if (bundle.poller() != null) {
            bundle.poller().close();
        }

        System.out.printf(
                "RESULT library=%s polling=%s threads=%d calls=%d lost=%d duplicates=%d "
                        + "wrong_method=%d wrong_body=%d unknown_text=%d client_errors=%d "
                        + "send_requests=%d requests_total=%d wall_ms=%d rps=%.1f%n",
                library,
                polling,
                threads,
                calls,
                result.lost(),
                result.duplicates(),
                result.wrongMethod(),
                result.wrongBody(),
                result.unknownText(),
                result.clientErrors(),
                result.sendRequests(),
                result.requestsTotal(),
                wallMs,
                wallMs == 0 ? 0.0 : calls * 1000.0 / wallMs);
        System.out.flush();
        Runtime.getRuntime().halt(0);
    }

    private static ClientBundle createClient(
            String library, String baseUrl, boolean polling, int telebofThreads) throws Exception {
        return switch (library) {
            case "telebof" -> {
                BotClient bot =
                        new BotClient.Builder(TOKEN)
                                .localBotApiUrl(baseUrl + "/bot%s/%s")
                                .limit(100)
                                .timeout(1)
                                .skipOldUpdates(false)
                                .numThreads(telebofThreads)
                                .build();

                if (polling) {
                    bot.onMessage(filter -> true, (ctx, message) -> {});
                    bot.onEditedMessage(filter -> true, (ctx, message) -> {});
                    bot.onCallback(filter -> true, (ctx, callback) -> {});
                    bot.startPolling();
                }

                Sender sender = (chatId, text) -> bot.context.sendMessage(chatId, text).exec();
                yield new ClientBundle(sender, () -> {});
            }
            case "pengrad" -> {
                com.pengrad.telegrambot.TelegramBot bot =
                        new com.pengrad.telegrambot.TelegramBot.Builder(TOKEN)
                                .apiUrl(baseUrl + "/bot")
                                .fileApiUrl(baseUrl + "/file/bot")
                                .build();

                if (polling) {
                    bot.setUpdatesListener(
                            updates ->
                                    com.pengrad.telegrambot.UpdatesListener.CONFIRMED_UPDATES_ALL,
                            error -> {},
                            new com.pengrad.telegrambot.request.GetUpdates().limit(100).timeout(1));
                }

                Sender sender =
                        (chatId, text) -> {
                            com.pengrad.telegrambot.response.SendResponse response =
                                    bot.execute(
                                            new com.pengrad.telegrambot.request.SendMessage(
                                                    chatId, text));

                            if (!response.isOk()) {
                                throw new IOException("ok=false: " + response.description());
                            }
                        };
                yield new ClientBundle(sender, () -> {});
            }
            case "telegrambots" -> {
                TelegramClient client = new OkHttpTelegramClient(TOKEN, telegramUrl(baseUrl));
                Sender sender =
                        (chatId, text) ->
                                client.execute(new SendMessage(Long.toString(chatId), text));

                if (polling) {
                    TelegramUrl url = telegramUrl(baseUrl);
                    TelegramBotsLongPollingApplication app =
                            new TelegramBotsLongPollingApplication();
                    app.registerBot(
                            TOKEN,
                            () -> url,
                            new DefaultGetUpdatesGenerator(),
                            new DefaultLongPollingUpdateConsumer() {
                                @Override
                                public void consume(Update update) {}
                            });
                    yield new ClientBundle(sender, () -> {});
                }

                yield new ClientBundle(sender, () -> {});
            }
            default -> throw new IllegalArgumentException("unknown library: " + library);
        };
    }

    private static TelegramUrl telegramUrl(String baseUrl) {
        URI uri = URI.create(baseUrl);
        return TelegramUrl.builder()
                .schema(uri.getScheme())
                .host(uri.getHost())
                .port(uri.getPort())
                .build();
    }

    private static HttpServer startServer(int port, int pollHoldMs, Stats stats)
            throws IOException {
        // Avoid the classic 40 ms delayed-ACK/Nagle interaction on small JSON replies.
        System.setProperty("sun.net.httpserver.nodelay", "true");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        ExecutorService executor =
                Executors.newFixedThreadPool(
                        32, Thread.ofPlatform().name("repro-http-", 0).factory());
        server.setExecutor(executor);
        server.createContext("/", exchange -> handle(exchange, pollHoldMs, stats));
        server.start();
        return server;
    }

    private static void handle(HttpExchange exchange, int pollHoldMs, Stats stats)
            throws IOException {
        byte[] bodyBytes = exchange.getRequestBody().readAllBytes();
        String body = new String(bodyBytes, StandardCharsets.UTF_8);
        String path = exchange.getRequestURI().getPath();
        int slash = path.lastIndexOf('/');
        String method = slash >= 0 ? path.substring(slash + 1) : path;
        String lower = method.toLowerCase(Locale.ROOT);
        stats.requestsTotal.increment();

        if (lower.equals("sendmessage")) {
            stats.sendRequests.increment();
            Body parsed = parseBody(exchange.getRequestHeaders().getFirst("Content-Type"), body);
            stats.recordSend(parsed.text(), parsed.chatId());
            respondJson(exchange, 200, messageResponse(parsed, stats));
            return;
        }

        if (lower.equals("getupdates")) {
            stats.getUpdates.increment();

            if (body.contains(stats.marker())) {
                stats.wrongMethod.increment();
            }

            if (pollHoldMs > 0) {
                try {
                    Thread.sleep(pollHoldMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }

            respondJson(exchange, 200, "{\"ok\":true,\"result\":[]}");
            return;
        }

        if (lower.equals("getme")) {
            stats.getMe.increment();
            respondJson(
                    exchange,
                    200,
                    "{\"ok\":true,\"result\":{\"id\":1,\"is_bot\":true,"
                            + "\"first_name\":\"Bench\",\"username\":\"bench_bot\"}}");
            return;
        }

        if (KNOWN_METHODS.contains(lower)) {
            respondJson(exchange, 200, "{\"ok\":true,\"result\":true}");
            return;
        }

        if (body.contains(stats.marker())) {
            stats.wrongMethod.increment();
        }

        respondJson(
                exchange, 404, "{\"ok\":false,\"error_code\":404,\"description\":\"Not Found\"}");
    }

    private static byte[] messageResponse(Body parsed, Stats stats) {
        ObjectNode root = MAPPER.createObjectNode();
        root.put("ok", true);
        ObjectNode result = root.putObject("result");
        result.put("message_id", stats.messageId.incrementAndGet());
        result.put("date", Instant.now().getEpochSecond());
        ObjectNode chat = result.putObject("chat");
        chat.put("id", parsed.chatId() == null ? 0L : parsed.chatId());
        chat.put("type", "private");
        result.put("text", parsed.text() == null ? "" : parsed.text());

        try {
            return MAPPER.writeValueAsBytes(root);
        } catch (IOException e) {
            return "{\"ok\":false}".getBytes(StandardCharsets.UTF_8);
        }
    }

    private static void respondJson(HttpExchange exchange, int status, String body)
            throws IOException {
        respondJson(exchange, status, body.getBytes(StandardCharsets.UTF_8));
    }

    private static void respondJson(HttpExchange exchange, int status, byte[] body)
            throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private static Body parseBody(String contentType, String body) {
        try {
            if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("json")) {
                JsonNode node = MAPPER.readTree(body);
                String text = node.path("text").isTextual() ? node.path("text").asText() : null;
                Long chatId = node.has("chat_id") ? asLong(node.get("chat_id")) : null;
                return new Body(text, chatId);
            }
        } catch (Exception ignored) {
            return new Body(null, null);
        }

        String text = null;
        Long chatId = null;

        for (String pair : body.split("&")) {
            int eq = pair.indexOf('=');

            if (eq < 0) {
                continue;
            }

            String key = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
            String value = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);

            if (key.equals("text")) {
                text = value;
            } else if (key.equals("chat_id")) {
                chatId = parseLong(value);
            }
        }

        return new Body(text, chatId);
    }

    private static Long asLong(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }

        if (node.isNumber()) {
            return node.asLong();
        }

        if (node.isTextual()) {
            return parseLong(node.asText());
        }

        return null;
    }

    private static Long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> options = new HashMap<>();

        for (String arg : args) {
            if (arg.startsWith("--")) {
                int eq = arg.indexOf('=');

                if (eq > 0) {
                    options.put(arg.substring(2, eq), arg.substring(eq + 1));
                }
            }
        }

        return options;
    }

    private record Body(String text, Long chatId) {}

    private record ClientBundle(Sender sender, Poller poller) {}

    private record Result(
            int lost,
            int duplicates,
            long wrongMethod,
            long wrongBody,
            long unknownText,
            long clientErrors,
            long sendRequests,
            long requestsTotal) {}

    @FunctionalInterface
    private interface Sender {
        void send(long chatId, String text) throws Exception;
    }

    @FunctionalInterface
    private interface Poller {
        void close();
    }

    private static final class Stats {
        private final String runId;
        private final int threads;
        private final int calls;
        private final Map<String, Long> expectedChat = new HashMap<>();
        private final ConcurrentHashMap<String, AtomicInteger> counts = new ConcurrentHashMap<>();
        private final LongAdder requestsTotal = new LongAdder();
        private final LongAdder sendRequests = new LongAdder();
        private final LongAdder wrongMethod = new LongAdder();
        private final LongAdder wrongBody = new LongAdder();
        private final LongAdder unknownText = new LongAdder();
        private final LongAdder getUpdates = new LongAdder();
        private final LongAdder getMe = new LongAdder();
        private final AtomicInteger messageId = new AtomicInteger();

        Stats(String runId, int threads, int calls) {
            this.runId = runId;
            this.threads = threads;
            this.calls = calls;

            for (int i = 0; i < calls; i++) {
                int thread = i % threads;
                expectedChat.put(text(thread, i), chatId(thread));
            }
        }

        String text(int thread, int index) {
            return "r" + runId + "-t" + thread + "-i" + index;
        }

        long chatId(int thread) {
            return 10_000L + thread;
        }

        String marker() {
            return "r" + runId + "-t";
        }

        void recordSend(String text, Long chatId) {
            if (text == null) {
                wrongBody.increment();
                return;
            }

            Long expected = expectedChat.get(text);

            if (expected == null) {
                unknownText.increment();
                wrongBody.increment();
            } else if (chatId == null || !chatId.equals(expected)) {
                wrongBody.increment();
            }

            counts.computeIfAbsent(text, ignored -> new AtomicInteger()).incrementAndGet();
        }

        Result result(long clientErrors, long wallMs) {
            int lost = 0;
            int duplicates = 0;

            for (String text : expectedChat.keySet()) {
                AtomicInteger count = counts.get(text);
                int value = count == null ? 0 : count.get();

                if (value == 0) {
                    lost++;
                } else if (value > 1) {
                    duplicates += value - 1;
                }
            }

            return new Result(
                    lost,
                    duplicates,
                    wrongMethod.sum(),
                    wrongBody.sum(),
                    unknownText.sum(),
                    clientErrors,
                    sendRequests.sum(),
                    requestsTotal.sum());
        }
    }
}
