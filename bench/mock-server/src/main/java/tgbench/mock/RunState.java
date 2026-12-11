package tgbench.mock;

import io.netty.channel.Channel;
import io.netty.util.AttributeKey;

import org.HdrHistogram.Histogram;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

/**
 * All mutable state of one benchmark run plus the metrics collected by the mock.
 *
 * <p>Per-update arrays are indexed by {@code update_id - corpus.baseId()}. The hot getUpdates path
 * touches them in a short synchronized section; the sendMessage path only touches one slot. No I/O,
 * sleeps or callbacks happen while the lock is held.
 */
public final class RunState {

    private static final AttributeKey<Conn> CONN = AttributeKey.valueOf("tgbench.conn");

    private final Corpus corpus;
    private final MockConfig config;
    private final Object lock = new Object();
    private final long[] firstDeliveredNs;
    private final long[] firstReplyNs;
    private final int[] deliveries;
    private final int[] replies;
    private final Histogram latency = new Histogram(1, TimeUnit.HOURS.toNanos(24), 3);
    private final ExecutorService ioExecutor;

    private volatile Scenario scenario = Scenario.NONE;
    private volatile int updatesCount;
    private int firstUnacked;
    private volatile long runStartNs;

    private volatile boolean completed;
    private volatile CompletableFuture<Void> completion = new CompletableFuture<>();
    private boolean doneReceived;
    private int doneHandled;
    private int uniqueDelivered;
    private int uniqueReplied;
    private int warmupUpdates;
    private int windowUniqueDelivered;
    private int windowUniqueReplied;
    private long windowFirstDeliveryNs;
    private long windowLastReplyNs;
    private int duplicates;
    private int redeliveries;
    private int updatesRedelivered;
    private long firstDeliveryNs;
    private long lastDeliveryNs;
    private long firstReplyNsGlobal;
    private long lastReplyNs;
    private long firstSendNs;
    private long lastSendNs;
    private int sendMessages;
    private int sendAttempts;
    private int uncorrelatedSends;
    private final Map<Long, Integer> maxRepliedIndexByChat = new HashMap<>();
    private int outOfOrderReplies;

    private final LongAdder bytesIn = new LongAdder();
    private final LongAdder bytesOut = new LongAdder();
    private final ConcurrentHashMap<String, LongAdder> methodCounts = new ConcurrentHashMap<>();
    private final LongAdder caseLower = new LongAdder();
    private final LongAdder caseUpper = new LongAdder();
    private final LongAdder caseMixed = new LongAdder();
    private final LongAdder caseNone = new LongAdder();
    private final LongAdder protocolErrors = new LongAdder();
    private final ConcurrentHashMap<String, LongAdder> httpVersions = new ConcurrentHashMap<>();
    private final LongAdder connectionsOpened = new LongAdder();
    private final LongAdder botConnectionsOpened = new LongAdder();
    private final AtomicInteger activeConnections = new AtomicInteger();
    private final AtomicInteger maxActiveConnections = new AtomicInteger();
    private final AtomicInteger inFlight = new AtomicInteger();
    private final AtomicInteger maxInFlight = new AtomicInteger();
    private final ConcurrentHashMap<Integer, LongAdder> closedConnReqDist =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, LongAdder> closedBotConnReqDist =
            new ConcurrentHashMap<>();
    private final java.util.Set<Conn> connections = ConcurrentHashMap.newKeySet();
    private final AtomicInteger messageId = new AtomicInteger(1);
    private final List<PendingPoll> pending = new ArrayList<>();

    private volatile String transport = "nio";
    private volatile int eventLoops;

    public RunState(Corpus corpus, MockConfig config) {
        this.corpus = corpus;
        this.config = config;
        int n = corpus.size();
        this.firstDeliveredNs = new long[n];
        this.firstReplyNs = new long[n];
        this.deliveries = new int[n];
        this.replies = new int[n];
        this.ioExecutor =
                Executors.newSingleThreadExecutor(
                        r -> {
                            Thread t = new Thread(r, "mock-io");
                            t.setDaemon(true);
                            return t;
                        });
        reset(true);
    }

    public Corpus corpus() {
        return corpus;
    }

    public MockConfig config() {
        return config;
    }

    public ExecutorService ioExecutor() {
        return ioExecutor;
    }

    public void setServerInfo(String transport, int eventLoops) {
        this.transport = transport;
        this.eventLoops = eventLoops;
    }

    public Scenario scenario() {
        return scenario;
    }

    public int updatesCount() {
        return updatesCount;
    }

    public void reset(boolean clearScenario) {
        cancelPending();

        synchronized (lock) {
            resetLocked(clearScenario);
        }
    }

    public void applyScenario(Scenario next) {
        synchronized (lock) {
            resetLocked(false);
            this.scenario = next;
            this.updatesCount =
                    next.name().equals("s3")
                            ? 0
                            : Math.min(Math.max(0, next.updates()), corpus.size());
            this.warmupUpdates = Math.min(Math.max(0, next.warmupUpdates()), updatesCount);
            this.firstUnacked = 0;
            this.runStartNs = System.nanoTime();
        }

        // Wake long polls so they can immediately see the new scenario.
        flushPending();
    }

    private void resetLocked(boolean clearScenario) {
        Arrays.fill(firstDeliveredNs, -1L);
        Arrays.fill(firstReplyNs, -1L);
        Arrays.fill(deliveries, 0);
        Arrays.fill(replies, 0);
        firstUnacked = 0;
        runStartNs = System.nanoTime();
        completed = false;
        completion = new CompletableFuture<>();
        doneReceived = false;
        doneHandled = 0;
        uniqueDelivered = 0;
        uniqueReplied = 0;
        warmupUpdates = 0;
        windowUniqueDelivered = 0;
        windowUniqueReplied = 0;
        windowFirstDeliveryNs = 0;
        windowLastReplyNs = 0;
        duplicates = 0;
        redeliveries = 0;
        updatesRedelivered = 0;
        firstDeliveryNs = 0;
        lastDeliveryNs = 0;
        firstReplyNsGlobal = 0;
        lastReplyNs = 0;
        firstSendNs = 0;
        lastSendNs = 0;
        sendMessages = 0;
        sendAttempts = 0;
        uncorrelatedSends = 0;
        maxRepliedIndexByChat.clear();
        outOfOrderReplies = 0;
        latency.reset();
        resetMetrics();

        if (clearScenario) {
            scenario = Scenario.NONE;
            updatesCount = 0;
        }
    }

    private void resetMetrics() {
        bytesIn.reset();
        bytesOut.reset();
        methodCounts.clear();
        caseLower.reset();
        caseUpper.reset();
        caseMixed.reset();
        caseNone.reset();
        protocolErrors.reset();
        httpVersions.clear();
        connectionsOpened.reset();
        botConnectionsOpened.reset();
        maxActiveConnections.set(activeConnections.get());
        maxInFlight.set(inFlight.get());
        closedConnReqDist.clear();
        closedBotConnReqDist.clear();

        for (Conn conn : connections) {
            conn.requests = 0;
        }

        messageId.set(1);
    }

    // ---- connections and request metrics ---------------------------------

    public void onConnectionOpen(Channel channel) {
        Conn conn = new Conn();
        channel.attr(CONN).set(conn);
        connections.add(conn);
        connectionsOpened.increment();
        updateMax(maxActiveConnections, activeConnections.incrementAndGet());
    }

    public void onConnectionClose(Channel channel) {
        Conn conn = channel.attr(CONN).getAndSet(null);

        if (conn != null) {
            connections.remove(conn);
            closedConnReqDist.computeIfAbsent(conn.requests, k -> new LongAdder()).increment();

            if (conn.bot) {
                closedBotConnReqDist
                        .computeIfAbsent(conn.requests, k -> new LongAdder())
                        .increment();
            }
        }

        activeConnections.decrementAndGet();
    }

    public void onRequest(Channel channel, String protocol) {
        Conn conn = channel.attr(CONN).get();

        if (conn != null) {
            conn.requests++;
            conn.protocol = protocol;
        }
    }

    public void recordBotRequest(
            Channel channel, String methodLower, String pathCase, String protocol, int bodyBytes) {
        methodCounts.computeIfAbsent(methodLower, k -> new LongAdder()).increment();

        switch (pathCase) {
            case "lower" -> caseLower.increment();
            case "upper" -> caseUpper.increment();
            case "mixed" -> caseMixed.increment();
            default -> caseNone.increment();
        }

        httpVersions.computeIfAbsent(protocol, k -> new LongAdder()).increment();
        bytesIn.add(bodyBytes);
        Conn conn = channel.attr(CONN).get();

        if (conn != null && !conn.bot) {
            conn.bot = true;
            botConnectionsOpened.increment();
        }

        onRequest(channel, protocol);
    }

    public void recordProtocolError() {
        protocolErrors.increment();
    }

    public void inFlightStart() {
        updateMax(maxInFlight, inFlight.incrementAndGet());
    }

    public void inFlightEnd() {
        inFlight.decrementAndGet();
    }

    public void addBytesIn(int bytes) {
        bytesIn.add(bytes);
    }

    public void addBytesOut(int bytes) {
        bytesOut.add(bytes);
    }

    // ---- getUpdates semantics -------------------------------------------

    public int availableStart(long offset) {
        synchronized (lock) {
            int start = firstUnacked;

            if (offset > corpus.baseId()) {
                long index = offset - corpus.baseId();

                if (index > start) {
                    start = (int) Math.min(updatesCount, index);
                }
            }

            return Math.min(start, updatesCount);
        }
    }

    public int availableEnd(int start, int limit) {
        synchronized (lock) {
            int capped = limit <= 0 ? 100 : Math.min(100, limit);
            return Math.min(updatesCount, start + capped);
        }
    }

    public void ack(long offset) {
        if (offset <= 0) {
            return;
        }

        synchronized (lock) {
            long index = offset - corpus.baseId();

            if (index <= 0) {
                return;
            }

            int ack = (int) Math.min(updatesCount, index);

            if (ack > firstUnacked) {
                firstUnacked = ack;
            }
        }
    }

    public void recordDeliveries(int start, int end) {
        if (start >= end) {
            return;
        }

        synchronized (lock) {
            long now = System.nanoTime() - runStartNs;
            int to = Math.min(end, updatesCount);

            for (int i = start; i < to; i++) {
                deliveries[i]++;

                if (firstDeliveredNs[i] < 0) {
                    firstDeliveredNs[i] = now;

                    if (uniqueDelivered == 0) {
                        firstDeliveryNs = now;
                    }

                    uniqueDelivered++;

                    if (i >= warmupUpdates) {
                        if (windowFirstDeliveryNs == 0) {
                            windowFirstDeliveryNs = now;
                        }

                        windowUniqueDelivered++;
                    }
                }

                if (deliveries[i] == 2) {
                    updatesRedelivered++;
                }

                if (deliveries[i] > 1) {
                    redeliveries++;
                }

                lastDeliveryNs = now;
            }
        }
    }

    /**
     * Extracts the update index from a reply text of the form {@code u<update_id>: ...}. Returns
     * {@code -1} when the text carries no valid correlation prefix.
     */
    public int correlate(String text) {
        if (text == null) {
            return -1;
        }

        int limit = Math.min(text.length(), 64);
        int base = corpus.baseId();
        int count = updatesCount;

        for (int i = 0; i < limit; i++) {
            if (text.charAt(i) != 'u') {
                continue;
            }

            int j = i + 1;
            long value = 0;
            int digits = 0;

            while (j < text.length() && digits < 10) {
                char c = text.charAt(j);

                if (c < '0' || c > '9') {
                    break;
                }

                value = value * 10 + (c - '0');
                j++;
                digits++;
            }

            if (digits > 0 && j < text.length() && text.charAt(j) == ':') {
                long index = value - base;

                if (index >= 0 && index < count) {
                    return (int) index;
                }
            }
        }

        return -1;
    }

    public void recordReply(int index) {
        recordReply(index, 0L);
    }

    /**
     * Records one reply and, when both the update index and chat id are known, tracks whether
     * replies for a chat arrive out of delivery order. The check is per chat: a later reply for
     * update {@code n} followed by an earlier reply for update {@code m < n} is a violation.
     */
    public void recordReply(int index, long chatId) {
        synchronized (lock) {
            long now = System.nanoTime() - runStartNs;

            if (index >= 0 && index < updatesCount) {
                Integer prev = maxRepliedIndexByChat.get(chatId);

                if (prev != null && index < prev) {
                    outOfOrderReplies++;
                } else {
                    maxRepliedIndexByChat.put(chatId, index);
                }

                replies[index]++;

                if (firstReplyNs[index] < 0) {
                    firstReplyNs[index] = now;
                    uniqueReplied++;

                    if (uniqueReplied == 1) {
                        firstReplyNsGlobal = now;
                    }

                    if (index >= warmupUpdates) {
                        windowUniqueReplied++;
                        windowLastReplyNs = now;

                        if (firstDeliveredNs[index] >= 0) {
                            latency.recordValue(Math.max(0L, now - firstDeliveredNs[index]));
                        }
                    }
                }

                if (replies[index] == 2) {
                    duplicates++;
                }
            } else {
                uncorrelatedSends++;
            }

            sendMessages++;

            if (sendMessages == 1) {
                firstSendNs = now;
            }

            lastSendNs = now;
            lastReplyNs = now;
            maybeCompleteLocked();
        }
    }

    public void recordSendAttempt() {
        synchronized (lock) {
            sendAttempts++;
        }
    }

    public int nextMessageId() {
        return messageId.getAndIncrement();
    }

    /** Number of replies that arrived out of order within their chat. */
    public int outOfOrderReplies() {
        synchronized (lock) {
            return outOfOrderReplies;
        }
    }

    public void done(int handled) {
        synchronized (lock) {
            doneReceived = true;
            doneHandled = handled;
            maybeCompleteLocked();
        }
    }

    private void maybeCompleteLocked() {
        if (completed) {
            return;
        }

        boolean finish = doneReceived;

        if (!finish && updatesCount > 0) {
            // Completion is defined by unique correlated replies, never by the
            // raw sendMessage count: duplicates must not hide lost updates.
            finish = uniqueReplied >= updatesCount;
        } else if (!finish && updatesCount == 0 && scenario.expectedSends() > 0) {
            // s3 has no updates; there the expected send count is the goal.
            finish = sendMessages >= scenario.expectedSends();
        }

        if (finish) {
            completed = true;
            completion.complete(null);
        }
    }

    public CompletableFuture<Void> completionFuture() {
        return completion;
    }

    public boolean isCompleted() {
        return completed;
    }

    public double retryAfterRatio() {
        return scenario.retryAfterRatio();
    }

    public int sendMessageDelayMs() {
        return scenario.sendMessageDelayMs();
    }

    public long effectiveHoldMaxSeconds() {
        int scenarioHold = scenario.holdMaxSeconds();
        return scenarioHold > 0 ? scenarioHold : config.holdMaxSeconds();
    }

    // ---- pending long polls ---------------------------------------------

    public void addPending(PendingPoll poll) {
        synchronized (pending) {
            pending.add(poll);
        }
    }

    public void removePending(PendingPoll poll) {
        synchronized (pending) {
            pending.remove(poll);
        }
    }

    public void flushPending() {
        for (PendingPoll poll : takePending()) {
            poll.flush();
        }
    }

    public void cancelPending() {
        for (PendingPoll poll : takePending()) {
            poll.cancelEmpty();
        }
    }

    private List<PendingPoll> takePending() {
        synchronized (pending) {
            if (pending.isEmpty()) {
                return List.of();
            }

            List<PendingPoll> copy = new ArrayList<>(pending);
            pending.clear();
            return copy;
        }
    }

    // ---- reporting -------------------------------------------------------

    public String statsJson(boolean completedFlag) {
        synchronized (lock) {
            StringBuilder sb = new StringBuilder(4_096);
            sb.append('{');
            Json.key(sb, "completed");
            sb.append(completedFlag);
            sb.append(',');

            Json.key(sb, "scenario");
            appendScenario(sb);
            sb.append(',');

            // Counts, timing, and latency.
            Json.key(sb, "counts");
            appendCounts(sb);
            sb.append(',');

            Json.key(sb, "time");
            appendTimes(sb);
            sb.append(',');

            Json.key(sb, "latency_ns");
            appendLatency(sb, false);
            sb.append(',');

            Json.key(sb, "latency_ms");
            appendLatency(sb, true);
            sb.append(',');

            // HTTP request and connection counters.
            Json.key(sb, "requests");
            appendRequests(sb);
            sb.append(',');

            Json.key(sb, "connections");
            appendConnections(sb);
            sb.append(',');

            // Traffic and server identity.
            Json.key(sb, "bytes");
            sb.append('{');
            Json.key(sb, "in");
            sb.append(bytesIn.sum());
            sb.append(',');
            Json.key(sb, "out");
            sb.append(bytesOut.sum());
            sb.append('}');
            sb.append(',');

            Json.key(sb, "server");
            sb.append('{');
            Json.key(sb, "transport");
            Json.string(sb, transport);
            sb.append(',');
            Json.key(sb, "event_loops");
            sb.append(eventLoops);
            sb.append(',');
            Json.key(sb, "port");
            sb.append(config.port());
            sb.append(',');
            Json.key(sb, "corpus");
            Json.string(sb, config.corpusPath().toAbsolutePath().toString());
            sb.append(',');
            Json.key(sb, "corpus_updates");
            sb.append(corpus.size());
            sb.append(',');
            Json.key(sb, "base_update_id");
            sb.append(corpus.baseId());
            sb.append('}');

            sb.append('}');
            return sb.toString();
        }
    }

    private void appendScenario(StringBuilder sb) {
        sb.append('{');
        Json.key(sb, "name");
        Json.string(sb, scenario.name());
        sb.append(',');
        Json.key(sb, "updates");
        sb.append(scenario.updates());
        sb.append(',');
        Json.key(sb, "effective_updates");
        sb.append(updatesCount);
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
        sb.append(effectiveHoldMaxSeconds());
        sb.append(',');
        Json.key(sb, "warmupUpdates");
        sb.append(warmupUpdates);
        sb.append('}');
    }

    private void appendCounts(StringBuilder sb) {
        sb.append('{');
        Json.key(sb, "updates");
        sb.append(updatesCount);
        sb.append(',');
        Json.key(sb, "delivered_unique");
        sb.append(uniqueDelivered);
        sb.append(',');
        Json.key(sb, "unique_replied");
        sb.append(uniqueReplied);
        sb.append(',');
        Json.key(sb, "lost");
        sb.append(Math.max(0, updatesCount - uniqueReplied));
        sb.append(',');
        Json.key(sb, "duplicates");
        sb.append(duplicates);
        sb.append(',');
        Json.key(sb, "redeliveries");
        sb.append(redeliveries);
        sb.append(',');
        Json.key(sb, "updates_redelivered");
        sb.append(updatesRedelivered);
        sb.append(',');
        Json.key(sb, "send_messages");
        sb.append(sendMessages);
        sb.append(',');
        Json.key(sb, "send_attempts");
        sb.append(sendAttempts);
        sb.append(',');
        Json.key(sb, "uncorrelated_sends");
        sb.append(uncorrelatedSends);
        sb.append(',');
        Json.key(sb, "out_of_order_replies");
        sb.append(outOfOrderReplies);
        sb.append(',');
        Json.key(sb, "done_handled");
        sb.append(doneHandled);
        sb.append('}');
    }

    private void appendTimes(StringBuilder sb) {
        long replyDuration =
                firstDeliveryNs > 0 && lastReplyNs >= firstDeliveryNs
                        ? lastReplyNs - firstDeliveryNs
                        : 0;
        long deliveryDuration =
                firstDeliveryNs > 0 && lastDeliveryNs >= firstDeliveryNs
                        ? lastDeliveryNs - firstDeliveryNs
                        : 0;
        long windowReplyDuration =
                windowFirstDeliveryNs > 0 && windowLastReplyNs >= windowFirstDeliveryNs
                        ? windowLastReplyNs - windowFirstDeliveryNs
                        : 0;
        long sendDuration =
                firstSendNs > 0 && lastSendNs >= firstSendNs ? lastSendNs - firstSendNs : 0;

        sb.append('{');
        Json.key(sb, "first_delivery_ns");
        sb.append(firstDeliveryNs);
        sb.append(',');
        Json.key(sb, "last_delivery_ns");
        sb.append(lastDeliveryNs);
        sb.append(',');
        Json.key(sb, "first_reply_ns");
        sb.append(firstReplyNsGlobal);
        sb.append(',');
        Json.key(sb, "last_reply_ns");
        sb.append(lastReplyNs);
        sb.append(',');
        Json.key(sb, "first_send_ns");
        sb.append(firstSendNs);
        sb.append(',');
        Json.key(sb, "last_send_ns");
        sb.append(lastSendNs);
        sb.append(',');
        Json.key(sb, "duration_first_to_last_reply_ms");
        Json.number(sb, replyDuration / 1_000_000.0);
        sb.append(',');
        Json.key(sb, "duration_first_to_last_delivery_ms");
        Json.number(sb, deliveryDuration / 1_000_000.0);
        sb.append(',');
        Json.key(sb, "throughput_reply_updates_per_sec");
        Json.number(sb, replyDuration > 0 ? uniqueReplied * 1_000_000_000.0 / replyDuration : 0);
        sb.append(',');
        Json.key(sb, "throughput_delivery_updates_per_sec");
        Json.number(
                sb,
                deliveryDuration > 0 ? uniqueDelivered * 1_000_000_000.0 / deliveryDuration : 0);
        sb.append(',');
        Json.key(sb, "warmup_updates");
        sb.append(warmupUpdates);
        sb.append(',');
        Json.key(sb, "window_unique_replied");
        sb.append(windowUniqueReplied);
        sb.append(',');
        Json.key(sb, "window_unique_delivered");
        sb.append(windowUniqueDelivered);
        sb.append(',');
        Json.key(sb, "window_first_delivery_ns");
        sb.append(windowFirstDeliveryNs);
        sb.append(',');
        Json.key(sb, "window_last_reply_ns");
        sb.append(windowLastReplyNs);
        sb.append(',');
        Json.key(sb, "window_duration_ms");
        Json.number(sb, windowReplyDuration / 1_000_000.0);
        sb.append(',');
        Json.key(sb, "window_throughput_updates_per_sec");
        Json.number(
                sb,
                windowReplyDuration > 0
                        ? windowUniqueReplied * 1_000_000_000.0 / windowReplyDuration
                        : 0);
        sb.append(',');
        Json.key(sb, "send_duration_ms");
        Json.number(sb, sendDuration / 1_000_000.0);
        sb.append('}');
    }

    private void appendLatency(StringBuilder sb, boolean millis) {
        boolean empty = latency.getTotalCount() == 0;
        sb.append('{');
        appendPercentile(sb, "p50", empty ? 0 : latency.getValueAtPercentile(50), millis);
        sb.append(',');
        appendPercentile(sb, "p90", empty ? 0 : latency.getValueAtPercentile(90), millis);
        sb.append(',');
        appendPercentile(sb, "p95", empty ? 0 : latency.getValueAtPercentile(95), millis);
        sb.append(',');
        appendPercentile(sb, "p99", empty ? 0 : latency.getValueAtPercentile(99), millis);
        sb.append(',');
        appendPercentile(sb, "max", empty ? 0 : latency.getMaxValue(), millis);
        sb.append('}');
    }

    private static void appendPercentile(StringBuilder sb, String key, long nanos, boolean millis) {
        Json.key(sb, key);

        if (millis) {
            Json.number(sb, nanos / 1_000_000.0);
        } else {
            sb.append(nanos);
        }
    }

    private void appendRequests(StringBuilder sb) {
        sb.append('{');
        Json.key(sb, "total");
        long total = 0;

        for (LongAdder adder : methodCounts.values()) {
            total += adder.sum();
        }

        sb.append(total);
        sb.append(',');
        Json.key(sb, "by_method");
        sb.append('{');
        TreeMap<String, Long> methods = new TreeMap<>();
        methodCounts.forEach((k, v) -> methods.put(k, v.sum()));
        int i = 0;

        for (Map.Entry<String, Long> e : methods.entrySet()) {
            if (i++ > 0) {
                sb.append(',');
            }

            Json.key(sb, e.getKey());
            sb.append(e.getValue());
        }

        sb.append('}');
        sb.append(',');
        Json.key(sb, "by_case");
        sb.append('{');
        Json.key(sb, "lower");
        sb.append(caseLower.sum());
        sb.append(',');
        Json.key(sb, "upper");
        sb.append(caseUpper.sum());
        sb.append(',');
        Json.key(sb, "mixed");
        sb.append(caseMixed.sum());
        sb.append(',');
        Json.key(sb, "none");
        sb.append(caseNone.sum());
        sb.append('}');
        sb.append(',');
        Json.key(sb, "protocol_errors");
        sb.append(protocolErrors.sum());
        sb.append(',');
        Json.key(sb, "http_versions");
        sb.append('{');
        TreeMap<String, Long> versions = new TreeMap<>();
        httpVersions.forEach((k, v) -> versions.put(k, v.sum()));
        i = 0;

        for (Map.Entry<String, Long> e : versions.entrySet()) {
            if (i++ > 0) {
                sb.append(',');
            }

            Json.key(sb, e.getKey());
            sb.append(e.getValue());
        }

        sb.append('}');
        sb.append('}');
    }

    private void appendConnections(StringBuilder sb) {
        sb.append('{');
        Json.key(sb, "opened");
        sb.append(connectionsOpened.sum());
        sb.append(',');
        Json.key(sb, "bot_opened");
        sb.append(botConnectionsOpened.sum());
        sb.append(',');
        Json.key(sb, "active");
        sb.append(activeConnections.get());
        sb.append(',');
        Json.key(sb, "max_active");
        sb.append(maxActiveConnections.get());
        sb.append(',');
        Json.key(sb, "max_in_flight");
        sb.append(maxInFlight.get());
        sb.append(',');
        Json.key(sb, "requests_per_connection");
        sb.append('{');
        TreeMap<Integer, Integer> distribution = new TreeMap<>();
        closedConnReqDist.forEach((k, v) -> distribution.merge(k, (int) v.sum(), Integer::sum));

        for (Conn conn : connections) {
            distribution.merge(conn.requests, 1, Integer::sum);
        }

        int i = 0;

        for (Map.Entry<Integer, Integer> e : distribution.entrySet()) {
            if (i++ > 0) {
                sb.append(',');
            }

            Json.key(sb, Integer.toString(e.getKey()));
            sb.append(e.getValue());
        }

        sb.append('}');
        sb.append(',');
        Json.key(sb, "bot_requests_per_connection");
        sb.append('{');
        TreeMap<Integer, Integer> botDistribution = new TreeMap<>();
        closedBotConnReqDist.forEach(
                (k, v) -> botDistribution.merge(k, (int) v.sum(), Integer::sum));

        for (Conn conn : connections) {
            if (conn.bot) {
                botDistribution.merge(conn.requests, 1, Integer::sum);
            }
        }

        i = 0;

        for (Map.Entry<Integer, Integer> e : botDistribution.entrySet()) {
            if (i++ > 0) {
                sb.append(',');
            }

            Json.key(sb, Integer.toString(e.getKey()));
            sb.append(e.getValue());
        }

        sb.append('}');
        sb.append('}');
    }

    /**
     * Writes one CSV row per update with its first delivery/reply timestamps and counts. Returns
     * the number of rows written.
     */
    public int dumpCsv(Path path) throws IOException {
        int count;
        int base;
        long[] delivered;
        long[] replied;
        int[] deliveryCounts;
        int[] replyCounts;

        synchronized (lock) {
            count = updatesCount;
            base = corpus.baseId();
            delivered = Arrays.copyOf(firstDeliveredNs, count);
            replied = Arrays.copyOf(firstReplyNs, count);
            deliveryCounts = Arrays.copyOf(deliveries, count);
            replyCounts = Arrays.copyOf(replies, count);
        }

        Path parent = path.getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            writer.write("update_id,t_delivered_ns,t_first_reply_ns,deliveries,replies\n");

            for (int i = 0; i < count; i++) {
                writer.write(Integer.toString(base + i));
                writer.write(',');
                writer.write(Long.toString(delivered[i]));
                writer.write(',');
                writer.write(Long.toString(replied[i]));
                writer.write(',');
                writer.write(Integer.toString(deliveryCounts[i]));
                writer.write(',');
                writer.write(Integer.toString(replyCounts[i]));
                writer.write('\n');
            }
        }

        return count;
    }

    private static void updateMax(AtomicInteger max, int value) {
        int previous;

        while (value > (previous = max.get()) && !max.compareAndSet(previous, value)) {
            // retry
        }
    }
}
