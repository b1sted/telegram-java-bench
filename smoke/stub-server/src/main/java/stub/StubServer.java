package stub;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Minimal Telegram Bot API stub used by the smoke tests.
 *
 * <p>Supported knobs (all optional):
 *
 * <pre>
 *   --port=8080
 *   --updates=N                 how many getUpdates entries exist (ids 1..N)
 *   --hold-max-seconds=N        cap for long-poll hold on an empty result
 *   --send-delay-ms=N           artificial delay inside sendMessage
 *   --send-429=true             answer every sendMessage with HTTP 429
 *   --updates-500-once=true     answer the first getUpdates with HTTP 500
 *   --log=/path/to/file         also append the log to this file
 *   --label=name                free-form label printed in the header
 * </pre>
 *
 * <p>Every request is logged with: HTTP method, raw path (case preserved), content type, server
 * thread, remote port (connection identity), request number on that connection, active request
 * count and HTTP version.
 */
public final class StubServer {

    private static final Gson GSON = new GsonBuilder().create();

    private static int port = 8080;
    private static int updates = 0;
    private static int holdMaxSeconds = 5;
    private static int sendDelayMs = 0;
    private static boolean send429 = false;
    private static boolean updates500Once = false;
    private static boolean updates500Always = false;
    private static boolean getmeBool = false;
    private static String label = "stub";
    private static PrintWriter logWriter;

    private static final AtomicInteger totalRequests = new AtomicInteger();
    private static final AtomicInteger totalConnections = new AtomicInteger();
    private static final AtomicInteger activeRequests = new AtomicInteger();
    private static final AtomicInteger maxActiveRequests = new AtomicInteger();
    private static final AtomicInteger sendCount = new AtomicInteger();
    private static final AtomicInteger getUpdatesCount = new AtomicInteger();
    private static final AtomicInteger getMeCount = new AtomicInteger();
    private static final AtomicInteger deleteWebhookCount = new AtomicInteger();
    private static final AtomicInteger servedUpTo = new AtomicInteger(0);
    private static final AtomicBoolean firstGetUpdates = new AtomicBoolean(true);
    private static final Map<Integer, AtomicInteger> perConnection = new ConcurrentHashMap<>();
    private static final Map<String, AtomicInteger> protocols = new ConcurrentHashMap<>();
    private static final Map<String, AtomicInteger> methodsSeen = new ConcurrentHashMap<>();

    private static HttpServer server;

    private StubServer() {}

    public static void main(String[] args) throws Exception {
        // Command-line options override the environment-derived defaults above.
        for (String arg : args) {
            int eq = arg.indexOf('=');

            if (!arg.startsWith("--") || eq < 0) {
                continue;
            }

            String key = arg.substring(2, eq);
            String value = arg.substring(eq + 1);

            switch (key) {
                case "port" -> port = Integer.parseInt(value);
                case "updates" -> updates = Integer.parseInt(value);
                case "hold-max-seconds" -> holdMaxSeconds = Integer.parseInt(value);
                case "send-delay-ms" -> sendDelayMs = Integer.parseInt(value);
                case "send-429" -> send429 = Boolean.parseBoolean(value);
                case "updates-500-once" -> updates500Once = Boolean.parseBoolean(value);
                case "updates-500-always" -> updates500Always = Boolean.parseBoolean(value);
                case "getme-bool" -> getmeBool = Boolean.parseBoolean(value);
                case "label" -> label = value;
                case "log" -> {
                    Path p = Paths.get(value);

                    if (p.getParent() != null) {
                        Files.createDirectories(p.getParent());
                    }

                    logWriter =
                            new PrintWriter(
                                    Files.newBufferedWriter(p, StandardCharsets.UTF_8), true);
                }
                default -> throw new IllegalArgumentException("Unknown option: " + arg);
            }
        }

        // Start the HTTP server and the periodic stats logger.
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", StubServer::handle);
        server.setExecutor(Executors.newCachedThreadPool(threadFactory("stub-worker-")));
        server.start();

        ScheduledExecutorService stats =
                Executors.newSingleThreadScheduledExecutor(threadFactory("stub-stats-"));
        stats.scheduleAtFixedRate(
                () ->
                        log(
                                String.format(
                                        "STATS ts=%d active=%d maxActive=%d connections=%d"
                                            + " requests=%d sendMessage=%d getUpdates=%d getMe=%d"
                                            + " deleteWebhook=%d",
                                        System.currentTimeMillis(),
                                        activeRequests.get(),
                                        maxActiveRequests.get(),
                                        totalConnections.get(),
                                        totalRequests.get(),
                                        sendCount.get(),
                                        getUpdatesCount.get(),
                                        getMeCount.get(),
                                        deleteWebhookCount.get())),
                1,
                1,
                TimeUnit.SECONDS);
        stats.submit(
                () -> {
                    // keep the scheduler thread alive even when a task throws
                });

        // Flush the log on SIGTERM/Ctrl-C.
        Runtime.getRuntime()
                .addShutdownHook(
                        new Thread(
                                () -> {
                                    log("SHUTDOWN " + summary());

                                    if (server != null) {
                                        server.stop(0);
                                    }

                                    if (logWriter != null) {
                                        logWriter.flush();
                                        logWriter.close();
                                    }
                                },
                                "stub-shutdown"));

        // Tell the runner we are accepting requests, then block forever.
        log(
                String.format(
                        "STUB_READY ts=%d label=%s port=%d updates=%d holdMaxSeconds=%d"
                                + " sendDelayMs=%d send429=%s updates500Once=%s updates500Always=%s"
                                + " getmeBool=%s",
                        System.currentTimeMillis(),
                        label,
                        port,
                        updates,
                        holdMaxSeconds,
                        sendDelayMs,
                        send429,
                        updates500Once,
                        updates500Always,
                        getmeBool));

        new CountDownLatch(1).await();
    }

    private static ThreadFactory threadFactory(String prefix) {
        AtomicInteger n = new AtomicInteger();
        return r -> {
            Thread t = new Thread(r, prefix + n.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
    }

    private static void handle(HttpExchange exchange) throws IOException {
        int active = activeRequests.incrementAndGet();
        maxActiveRequests.accumulateAndGet(active, Math::max);
        long started = System.currentTimeMillis();

        try {
            // Capture request metadata before routing.
            totalRequests.incrementAndGet();
            String httpMethod = exchange.getRequestMethod();
            String rawPath = exchange.getRequestURI().getRawPath();
            String contentType =
                    Optional.ofNullable(exchange.getRequestHeaders().getFirst("Content-Type"))
                            .orElse("");
            String protocol = exchange.getProtocol();
            protocols.computeIfAbsent(protocol, k -> new AtomicInteger()).incrementAndGet();

            byte[] rawBody = exchange.getRequestBody().readAllBytes();
            String body = new String(rawBody, StandardCharsets.UTF_8);

            InetSocketAddress remote = exchange.getRemoteAddress();
            int remotePort = remote == null ? -1 : remote.getPort();
            AtomicInteger perConnCounter =
                    perConnection.computeIfAbsent(
                            remotePort,
                            k -> {
                                totalConnections.incrementAndGet();
                                log(
                                        "NEWCONN ts="
                                                + System.currentTimeMillis()
                                                + " remotePort="
                                                + remotePort
                                                + " totalConnections="
                                                + totalConnections.get());
                                return new AtomicInteger();
                            });
            int connRequestNo = perConnCounter.incrementAndGet();

            String[] segments = rawPath.split("/");
            String token = null;
            String methodName = null;

            if (segments.length >= 2 && segments[1].toLowerCase(Locale.ROOT).startsWith("bot")) {
                token = segments[1].substring(3);

                if (segments.length >= 3 && !segments[2].isEmpty()) {
                    methodName = segments[2];
                }
            }

            String methodLower = methodName == null ? "" : methodName.toLowerCase(Locale.ROOT);
            String pathCase;

            if (methodName == null) {
                pathCase = "none";
            } else if (methodName.equals(methodLower)) {
                pathCase = "lower";
            } else if (methodName.equals(methodName.toUpperCase(Locale.ROOT))) {
                pathCase = "upper";
            } else {
                pathCase = "mixed";
            }

            if (methodName != null) {
                methodsSeen.computeIfAbsent(methodName, k -> new AtomicInteger()).incrementAndGet();
            }

            Map<String, String> params = parseParams(contentType, body);

            log(
                    String.format(
                            "REQ ts=%d thread=%s http=%s rawPath=%s token=%s method=%s"
                                    + " methodLower=%s case=%s ct=%s remotePort=%d connReqNo=%d"
                                    + " active=%d proto=%s body=%s",
                            started,
                            Thread.currentThread().getName(),
                            httpMethod,
                            rawPath,
                            token,
                            methodName,
                            methodLower,
                            pathCase,
                            contentType,
                            remotePort,
                            connRequestNo,
                            active,
                            protocol,
                            abbreviate(body)));

            if (methodLower.isEmpty()) {
                send(exchange, 404, error(404, "Not Found"), "method=none");
                return;
            }

            // Dispatch the small Bot API surface used by the smoke tests.
            switch (methodLower) {
                case "getme" -> {
                    getMeCount.incrementAndGet();
                    // A real getMe returns a User object. Telebof dereferences bot.getUsername(),
                    // so a bare `true` would break it (see RESULTS.md, check 1).
                    String json =
                            getmeBool
                                    ? "{\"ok\":true,\"result\":true}"
                                    : "{\"ok\":true,\"result\":{\"id\":1,\"is_bot\":true,"
                                          + "\"first_name\":\"Bench\",\"username\":\"bench_bot\"}}";
                    send(exchange, 200, json, methodName);
                }
                case "deletewebhook" -> {
                    deleteWebhookCount.incrementAndGet();
                    send(exchange, 200, "{\"ok\":true,\"result\":true}", methodName);
                }
                case "sendmessage" -> {
                    sendCount.incrementAndGet();

                    if (send429) {
                        send(
                                exchange,
                                429,
                                "{\"ok\":false,\"error_code\":429,"
                                        + "\"description\":\"Too Many Requests: retry after 3\","
                                        + "\"parameters\":{\"retry_after\":3}}",
                                methodName);
                        return;
                    }

                    if (sendDelayMs > 0) {
                        sleep(sendDelayMs);
                    }

                    String chatId = params.getOrDefault("chat_id", "0");
                    String text = params.getOrDefault("text", "");
                    send(exchange, 200, sendMessageResult(chatId, text), methodName);
                }
                case "getupdates" -> {
                    getUpdatesCount.incrementAndGet();

                    if (updates500Always || (updates500Once && firstGetUpdates.getAndSet(false))) {
                        send(exchange, 500, error(500, "Internal Server Error"), methodName);
                        return;
                    }

                    int offset = parseInt(params.get("offset"), Integer.MIN_VALUE);
                    int limit = parseInt(params.get("limit"), 100);
                    int timeout = parseInt(params.get("timeout"), 0);

                    String result = updatesJson(offset, limit);

                    if (result.equals("[]") && timeout > 0) {
                        int hold = Math.min(timeout, holdMaxSeconds);

                        if (hold > 0) {
                            log(
                                    "HOLD ts="
                                            + System.currentTimeMillis()
                                            + " method="
                                            + methodName
                                            + " requestedTimeout="
                                            + timeout
                                            + " holdingSeconds="
                                            + hold);
                            sleep(hold * 1000L);
                        }
                    }

                    send(exchange, 200, "{\"ok\":true,\"result\":" + result + "}", methodName);
                }
                default -> send(exchange, 404, error(404, "Not Found: " + methodName), methodName);
            }
        } catch (Throwable t) {
            log("ERROR ts=" + System.currentTimeMillis() + " " + t);

            try {
                send(exchange, 500, error(500, "stub failure"), "error");
            } catch (Throwable ignored) {
                // client may already be gone
            }
        } finally {
            activeRequests.decrementAndGet();
        }
    }

    private static Map<String, String> parseParams(String contentType, String body) {
        Map<String, String> params = new LinkedHashMap<>();

        if (body == null || body.isBlank()) {
            return params;
        }

        String ct = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);

        if (ct.contains("application/x-www-form-urlencoded")) {
            for (String pair : body.split("&")) {
                if (pair.isEmpty()) {
                    continue;
                }

                int eq = pair.indexOf('=');
                String k = eq < 0 ? pair : pair.substring(0, eq);
                String v = eq < 0 ? "" : pair.substring(eq + 1);
                params.put(
                        URLDecoder.decode(k, StandardCharsets.UTF_8),
                        URLDecoder.decode(v, StandardCharsets.UTF_8));
            }

            return params;
        }

        try {
            JsonElement parsed = JsonParser.parseString(body);

            if (parsed.isJsonObject()) {
                JsonObject obj = parsed.getAsJsonObject();

                for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
                    JsonElement v = e.getValue();

                    if (v.isJsonNull()) {
                        params.put(e.getKey(), null);
                    } else if (v.isJsonPrimitive()) {
                        params.put(e.getKey(), v.getAsString());
                    } else {
                        params.put(e.getKey(), v.toString());
                    }
                }
            }
        } catch (Exception e) {
            log("BODY_PARSE_ERROR ct=" + contentType + " body=" + abbreviate(body) + " err=" + e);
        }

        return params;
    }

    private static String updatesJson(int offset, int limit) {
        if (updates <= 0) {
            return "[]";
        }

        if (offset != Integer.MIN_VALUE && offset < 0) {
            // Bot API negative offset: return the last |offset| updates and do not consume them.
            int from = Math.max(1, updates + offset + 1);
            return buildUpdates(from, updates);
        }

        int start = Math.max(offset == Integer.MIN_VALUE ? 1 : offset, servedUpTo.get() + 1);

        if (start > updates) {
            return "[]";
        }

        int end = Math.min(updates, start + Math.max(1, limit) - 1);
        servedUpTo.set(end);
        return buildUpdates(start, end);
    }

    private static String buildUpdates(int from, int to) {
        JsonArray array = new JsonArray();

        for (int id = from; id <= to; id++) {
            JsonObject update = new JsonObject();
            update.addProperty("update_id", id);

            JsonObject message = new JsonObject();
            message.addProperty("message_id", id);
            message.addProperty("date", 1700000000);
            JsonObject chat = new JsonObject();
            chat.addProperty("id", 1000 + id);
            chat.addProperty("type", "private");
            message.add("chat", chat);
            message.addProperty("text", "msg-" + id);

            update.add("message", message);
            array.add(update);
        }

        return GSON.toJson(array);
    }

    private static String sendMessageResult(String chatId, String text) {
        JsonObject result = new JsonObject();
        result.addProperty("message_id", sendCount.get());
        result.addProperty("date", 1700000000);
        JsonObject chat = new JsonObject();

        try {
            chat.addProperty("id", Long.parseLong(chatId));
        } catch (NumberFormatException e) {
            chat.addProperty("id", chatId);
        }

        chat.addProperty("type", "private");
        result.add("chat", chat);
        result.addProperty("text", text);
        JsonObject root = new JsonObject();
        root.addProperty("ok", true);
        root.add("result", result);
        return GSON.toJson(root);
    }

    private static String error(int code, String description) {
        JsonObject root = new JsonObject();
        root.addProperty("ok", false);
        root.addProperty("error_code", code);
        root.addProperty("description", description);
        return GSON.toJson(root);
    }

    private static void send(HttpExchange exchange, int status, String body, String method)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);

        try (var out = exchange.getResponseBody()) {
            out.write(bytes);
        }

        log(
                String.format(
                        "RESP ts=%d method=%s status=%d bytes=%d",
                        System.currentTimeMillis(), method, status, bytes.length));
    }

    private static int parseInt(String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }

        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static String abbreviate(String s) {
        if (s == null) {
            return "";
        }

        String oneLine = s.replace("\r", "\\r").replace("\n", "\\n");
        return oneLine.length() <= 400 ? oneLine : oneLine.substring(0, 400) + "...";
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String summary() {
        Map<Integer, Integer> conns = new TreeMap<>();
        perConnection.forEach((k, v) -> conns.put(k, v.get()));
        Map<String, Integer> protos = new TreeMap<>();
        protocols.forEach((k, v) -> protos.put(k, v.get()));
        Map<String, Integer> methods = new TreeMap<>();
        methodsSeen.forEach((k, v) -> methods.put(k, v.get()));
        return "ts="
                + System.currentTimeMillis()
                + " label="
                + label
                + " requests="
                + totalRequests.get()
                + " tcpConnections="
                + totalConnections.get()
                + " maxActiveRequests="
                + maxActiveRequests.get()
                + " sendMessage="
                + sendCount.get()
                + " getUpdates="
                + getUpdatesCount.get()
                + " getMe="
                + getMeCount.get()
                + " deleteWebhook="
                + deleteWebhookCount.get()
                + " protocols="
                + protos
                + " methods="
                + methods
                + " requestsPerConnection="
                + conns;
    }

    private static synchronized void log(String line) {
        System.out.println(line);
        System.out.flush();

        if (logWriter != null) {
            logWriter.println(line);
            logWriter.flush();
        }
    }
}
