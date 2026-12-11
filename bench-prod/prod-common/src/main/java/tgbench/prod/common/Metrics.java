package tgbench.prod.common;

import com.sun.management.OperatingSystemMXBean;

import java.io.BufferedReader;
import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.atomic.LongAdder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Process metrics collected for one production-like run.
 *
 * <p>The measured window starts at the first event after {@code WARMUP} and ends when the scenario
 * finishes. CPU, GC count/time and wall time are reported as deltas over that window; totals since
 * JVM start are kept in separate fields. Heap and RSS are sampled by a daemon thread and peak heap
 * is additionally read from the GC log when {@code GC_LOG} is set.
 */
public final class Metrics {
    private static final Pattern GC_HEAP =
            Pattern.compile("(\\d+)([KMG])->(\\d+)([KMG])\\((\\d+)([KMG])\\)");

    private final BotConfig config;
    private final MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
    private final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    private final OperatingSystemMXBean os =
            (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
    private final com.sun.management.ThreadMXBean allocation =
            ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean bean
                    ? bean
                    : null;
    private final Path gcLog = gcLogPath();

    private final LongAdder rateLimited429 = new LongAdder();
    private final LongAdder retriesTotal = new LongAdder();
    private final LongAdder bytesDownloaded = new LongAdder();
    private final LongAdder bytesUploaded = new LongAdder();

    private volatile boolean running;
    private volatile long heapPeakSampled;
    private volatile long rssPeak;
    private long startNs;
    private long startCpuNs;
    private long startGcCount;
    private long startGcTimeMs;
    private long allocStart;
    private boolean windowStarted;
    private long windowStartNs;
    private long windowStartCpuNs;
    private long windowStartGcCount;
    private long windowStartGcTimeMs;
    private long allocWindowStart;
    private long gcLogWindowOffset;
    private Thread sampler;

    public Metrics(BotConfig config) {
        this.config = config;

        if (allocation != null && allocation.isThreadAllocatedMemorySupported()) {
            allocation.setThreadAllocatedMemoryEnabled(true);
        }
    }

    public synchronized void start() {
        if (running) {
            return;
        }

        startNs = System.nanoTime();
        startCpuNs = processCpuNs();
        startGcCount = gcCount();
        startGcTimeMs = gcTimeMs();
        allocStart = totalAllocatedBytes();
        heapPeakSampled = memory.getHeapMemoryUsage().getUsed();
        rssPeak = readRssPeak();
        running = true;
        sampler = Thread.ofPlatform().daemon(true).name("metrics-sampler").start(this::sampleLoop);
    }

    /** Marks the beginning of the measured window. Idempotent. */
    public synchronized void windowStart() {
        if (windowStarted) {
            return;
        }

        windowStarted = true;
        windowStartNs = System.nanoTime();
        windowStartCpuNs = processCpuNs();
        windowStartGcCount = gcCount();
        windowStartGcTimeMs = gcTimeMs();
        allocWindowStart = totalAllocatedBytes();
        gcLogWindowOffset = gcLogSize();
    }

    public void recordRateLimited() {
        rateLimited429.increment();
    }

    public void recordRetry() {
        retriesTotal.increment();
    }

    public void addBytesDownloaded(long bytes) {
        if (bytes > 0) {
            bytesDownloaded.add(bytes);
        }
    }

    public void addBytesUploaded(long bytes) {
        if (bytes > 0) {
            bytesUploaded.add(bytes);
        }
    }

    public synchronized String stopAndJson(
            int handled, int errors, String reason, int eventsTotal) {
        if (!running) {
            start();
        }

        if (!windowStarted) {
            // No event after warm-up: keep the metrics window empty rather than
            // silently reporting JVM startup time as scenario time.
            windowStartNs = System.nanoTime();
            windowStartCpuNs = processCpuNs();
            windowStartGcCount = gcCount();
            windowStartGcTimeMs = gcTimeMs();
            allocWindowStart = totalAllocatedBytes();
            gcLogWindowOffset = gcLogSize();
        }

        running = false;

        if (sampler != null) {
            sampler.interrupt();

            try {
                sampler.join(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        sample();
        long endNs = System.nanoTime();
        long cpuWindowNs = Math.max(0L, processCpuNs() - windowStartCpuNs);
        long cpuTotalNs = Math.max(0L, processCpuNs());
        long gcCountTotal = gcCount();
        long gcTimeTotalMs = gcTimeMs();
        long gcCountWindow = Math.max(0L, gcCountTotal - windowStartGcCount);
        long gcTimeWindowMs = Math.max(0L, gcTimeTotalMs - windowStartGcTimeMs);
        int eventsInWindow = Math.max(0, eventsTotal - config.warmup());
        int sendsInWindow =
                Math.min(eventsInWindow, Math.max(0, handled - config.warmup()));
        double wallMs = (endNs - windowStartNs) / 1_000_000.0;
        double throughputWindow =
                eventsInWindow > 0 && wallMs > 0 ? eventsInWindow * 1000.0 / wallMs : 0.0;
        double cpuUsPerEvent = eventsInWindow > 0 ? (cpuWindowNs / 1000.0) / eventsInWindow : 0.0;
        double gcMsPer1kEvents =
                eventsInWindow > 0 ? gcTimeWindowMs * 1000.0 / eventsInWindow : 0.0;
        long allocTotal = totalAllocatedBytes();
        long allocWindow = Math.max(0L, allocTotal - allocWindowStart);
        long allocSinceStart = Math.max(0L, allocTotal - allocStart);
        double allocPerEvent = eventsInWindow > 0 ? (double) allocWindow / eventsInWindow : 0.0;

        long heapFromGcTotal = parseGcHeapPeak(gcLog, 0L);
        long heapFromGcWindow = parseGcHeapPeak(gcLog, gcLogWindowOffset);
        boolean gcLogUsed = heapFromGcTotal > 0;
        long heapPeakTotal = gcLogUsed ? heapFromGcTotal : heapPeakSampled;
        long heapPeakWindow = heapFromGcWindow > 0 ? heapFromGcWindow : heapPeakSampled;
        String jdk = jdkVersion();

        StringBuilder sb = new StringBuilder(1800);
        sb.append('{');

        // Run configuration.
        Json.key(sb, "bot");
        Json.string(sb, config.botName());
        sb.append(',');
        Json.key(sb, "scenario");
        Json.string(sb, config.scenario());
        sb.append(',');
        Json.key(sb, "reason");
        Json.string(sb, reason);
        sb.append(',');
        Json.key(sb, "send_mode");
        Json.string(sb, config.sendMode());
        sb.append(',');
        Json.key(sb, "db_delay_ms");
        sb.append(config.dbDelayMs());
        sb.append(',');
        Json.key(sb, "expected");
        sb.append(config.expected());
        sb.append(',');
        Json.key(sb, "send_count");
        sb.append(config.sendCount());
        sb.append(',');
        Json.key(sb, "threads");
        sb.append(config.threads());
        sb.append(',');
        Json.key(sb, "webhook_threads");
        sb.append(config.webhookThreads());
        sb.append(',');
        Json.key(sb, "executor");
        Json.string(sb, config.executor());
        sb.append(',');
        Json.key(sb, "concurrency");
        sb.append(config.concurrency());
        sb.append(',');
        Json.key(sb, "max_requests_per_host");
        sb.append(config.maxRequestsPerHost());
        sb.append(',');
        Json.key(sb, "db_pool");
        sb.append(config.dbPool());
        sb.append(',');
        Json.key(sb, "warmup");
        sb.append(config.warmup());
        sb.append(',');

        // Webhook, transport, file and rate-limit configuration.
        Json.key(sb, "http_protocol");
        Json.string(sb, config.httpProtocol());
        sb.append(',');
        Json.key(sb, "webhook_port");
        sb.append(config.webhookPort());
        sb.append(',');
        Json.key(sb, "webhook_path");
        Json.string(sb, config.webhookPath());
        sb.append(',');
        Json.key(sb, "webhook_ack_mode");
        Json.string(sb, config.webhookAckMode());
        sb.append(',');
        Json.key(sb, "webhook_engine");
        Json.string(sb, config.webhookEngine());
        sb.append(',');
        Json.key(sb, "file_op");
        Json.string(sb, config.fileOp());
        sb.append(',');
        Json.key(sb, "file_size_bytes");
        sb.append(config.fileSizeBytes());
        sb.append(',');
        Json.key(sb, "file_mode");
        Json.string(sb, config.fileMode());
        sb.append(',');
        Json.key(sb, "rate_limit_mode");
        Json.string(sb, config.rateLimitMode());
        sb.append(',');
        Json.key(sb, "rate_global");
        sb.append(config.rateGlobal());
        sb.append(',');
        Json.key(sb, "rate_per_chat");
        sb.append(config.ratePerChat());
        sb.append(',');

        // Measured window and throughput.
        Json.key(sb, "window_started");
        sb.append(windowStarted);
        sb.append(',');
        Json.key(sb, "wall_ms");
        sb.append(format(wallMs));
        sb.append(',');
        Json.key(sb, "events_total");
        sb.append(eventsTotal);
        sb.append(',');
        Json.key(sb, "events_in_window");
        sb.append(eventsInWindow);
        sb.append(',');
        Json.key(sb, "sends_in_window");
        sb.append(sendsInWindow);
        sb.append(',');
        Json.key(sb, "throughput_window");
        sb.append(format(throughputWindow));
        sb.append(',');
        Json.key(sb, "cpu_us_per_event");
        sb.append(format(cpuUsPerEvent));
        sb.append(',');
        Json.key(sb, "gc_ms_per_1k_events");
        sb.append(format(gcMsPer1kEvents));
        sb.append(',');

        // Allocation.
        Json.key(sb, "alloc_bytes_total");
        sb.append(allocTotal);
        sb.append(',');
        Json.key(sb, "alloc_bytes_since_start");
        sb.append(allocSinceStart);
        sb.append(',');
        Json.key(sb, "alloc_bytes_window");
        sb.append(allocWindow);
        sb.append(',');
        Json.key(sb, "alloc_bytes_per_event");
        sb.append(format(allocPerEvent));
        sb.append(',');
        Json.key(sb, "alloc_source");
        Json.string(sb, allocSource());
        sb.append(',');
        Json.key(sb, "cpu_ms");
        sb.append(format(cpuWindowNs / 1_000_000.0));
        sb.append(',');
        Json.key(sb, "cpu_total_ms");
        sb.append(format(cpuTotalNs / 1_000_000.0));
        sb.append(',');

        // Heap and RSS.
        Json.key(sb, "heap_peak_bytes");
        sb.append(heapPeakTotal);
        sb.append(',');
        Json.key(sb, "heap_peak_window_bytes");
        sb.append(heapPeakWindow);
        sb.append(',');
        Json.key(sb, "heap_peak_sampled_bytes");
        sb.append(heapPeakSampled);
        sb.append(',');
        Json.key(sb, "heap_peak_source");
        Json.string(sb, gcLogUsed ? "gc-log" : "sampled");
        sb.append(',');
        Json.key(sb, "rss_peak_bytes");
        sb.append(rssPeak);
        sb.append(',');

        // Garbage collection.
        Json.key(sb, "gc_count");
        sb.append(gcCountWindow);
        sb.append(',');
        Json.key(sb, "gc_time_ms");
        sb.append(gcTimeWindowMs);
        sb.append(',');
        Json.key(sb, "gc_count_total");
        sb.append(gcCountTotal);
        sb.append(',');
        Json.key(sb, "gc_time_ms_total");
        sb.append(gcTimeTotalMs);
        sb.append(',');
        Json.key(sb, "threads_peak");
        sb.append(threads.getPeakThreadCount());
        sb.append(',');

        // Result counts.
        Json.key(sb, "handled");
        sb.append(handled);
        sb.append(',');
        Json.key(sb, "errors");
        sb.append(errors);
        sb.append(',');
        Json.key(sb, "rate_limited_429");
        sb.append(rateLimited429.sum());
        sb.append(',');
        Json.key(sb, "retries_total");
        sb.append(retriesTotal.sum());
        sb.append(',');
        Json.key(sb, "bytes_downloaded");
        sb.append(bytesDownloaded.sum());
        sb.append(',');
        Json.key(sb, "bytes_uploaded");
        sb.append(bytesUploaded.sum());
        sb.append(',');

        // JVM environment.
        Json.key(sb, "jdk");
        Json.string(sb, jdk);
        sb.append(',');
        Json.key(sb, "jvm_flags");
        Json.strings(sb, ManagementFactory.getRuntimeMXBean().getInputArguments());
        sb.append('}');
        return sb.toString();
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String jdkVersion() {
        return System.getProperty("java.version") + " (" + System.getProperty("java.vm.name") + ")";
    }

    private void sampleLoop() {
        while (running) {
            sample();

            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void sample() {
        long heap = memory.getHeapMemoryUsage().getUsed();

        if (heap > heapPeakSampled) {
            heapPeakSampled = heap;
        }

        long rss = readRssPeak();

        if (rss > rssPeak) {
            rssPeak = rss;
        }
    }

    private long processCpuNs() {
        long value = os.getProcessCpuTime();
        return value > 0 ? value : 0L;
    }

    private long totalAllocatedBytes() {
        if (allocation == null || !allocation.isThreadAllocatedMemorySupported()) {
            return 0L;
        }

        try {
            return allocation.getTotalThreadAllocatedBytes();
        } catch (UnsupportedOperationException e) {
            return 0L;
        }
    }

    private String allocSource() {
        return allocation != null && allocation.isThreadAllocatedMemorySupported()
                ? "threadmxbean"
                : "unavailable";
    }

    private static long gcCount() {
        long total = 0L;

        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            long count = gc.getCollectionCount();

            if (count > 0) {
                total += count;
            }
        }

        return total;
    }

    private static long gcTimeMs() {
        long total = 0L;

        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            long time = gc.getCollectionTime();

            if (time > 0) {
                total += time;
            }
        }

        return total;
    }

    private static Path gcLogPath() {
        String value = System.getenv("GC_LOG");
        return value == null || value.isBlank() ? null : Path.of(value.trim());
    }

    private long gcLogSize() {
        if (gcLog == null) {
            return 0L;
        }

        try {
            return Files.size(gcLog);
        } catch (IOException e) {
            return 0L;
        }
    }

    private static long parseGcHeapPeak(Path path, long offset) {
        if (path == null) {
            return 0L;
        }

        try {
            if (!Files.isReadable(path)) {
                return 0L;
            }

            long size = Files.size(path);

            if (offset > size) {
                offset = 0L;
            }

            byte[] bytes = new byte[(int) Math.min(Integer.MAX_VALUE, size - offset)];

            try (var channel = java.nio.channels.FileChannel.open(path)) {
                channel.position(offset);
                var buffer = java.nio.ByteBuffer.wrap(bytes);

                while (buffer.hasRemaining() && channel.read(buffer) > 0) {
                    // keep reading
                }
            }

            String text = new String(bytes, StandardCharsets.UTF_8);
            long peak = 0L;
            Matcher matcher = GC_HEAP.matcher(text);

            while (matcher.find()) {
                long before = toBytes(Long.parseLong(matcher.group(1)), matcher.group(2));

                if (before > peak) {
                    peak = before;
                }
            }

            return peak;
        } catch (IOException | RuntimeException e) {
            return 0L;
        }
    }

    private static long toBytes(long value, String unit) {
        return switch (unit) {
            case "K" -> value * 1024L;
            case "M" -> value * 1024L * 1024L;
            case "G" -> value * 1024L * 1024L * 1024L;
            default -> value;
        };
    }

    /** VmHWM is the kernel's peak RSS; fall back to VmRSS when unavailable. */
    private long readRssPeak() {
        Path status = Path.of("/proc/self/status");

        if (!Files.isReadable(status)) {
            return 0L;
        }

        long rss = 0L;
        long hwm = 0L;

        try (BufferedReader reader = Files.newBufferedReader(status, StandardCharsets.UTF_8)) {
            String line;

            while ((line = reader.readLine()) != null) {
                if (line.startsWith("VmRSS:")) {
                    rss = parseKb(line);
                } else if (line.startsWith("VmHWM:")) {
                    hwm = parseKb(line);
                }
            }
        } catch (IOException ignored) {
            return rssPeak;
        }

        return Math.max(rss, hwm);
    }

    private static long parseKb(String line) {
        String[] parts = line.trim().split("\\s+");

        if (parts.length < 2) {
            return 0L;
        }

        try {
            return Long.parseLong(parts[1]) * 1024L;
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
