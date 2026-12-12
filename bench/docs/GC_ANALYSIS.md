# GC analysis of TelegramBots: s1b N=50000

> Русская версия: [GC_ANALYSIS_RU.md](GC_ANALYSIS_RU.md)

Date: 2026-12-04. Source: `results/20261204-041344/`, 10 runs each of
`baseline`, `telegrambots`, `pengrad` in s1b N=50000, `-Xms2g -Xmx2g
-XX:+UseG1GC`. Analysis — based on the `gc.log` of each run.

## 1. What is visible in the GC log

| Bot | Median GC pauses | Median total pause, ms | Median live set after GC, MiB | Median old regions at the end | Mixed/Full |
|---|---:|---:|---:|---:|---:|
| TelegramBots | 11 | 84.5 | **338** | **307.5** | 0 |
| pengrad | 3 | 7.2 | **6** | 2 | 0 |
| baseline | 3 | 7.3 | **9** | 2 | 0 |

Representative TelegramBots run
(`telegrambots-naive-s1b-t1-c0-p0-w0-n50000-1`):

```
GC(0)  Pause Young 121M->18M
GC(1)  Pause Young 158M->40M
GC(2)  Pause Young 179M->65M
GC(3)  Pause Young 203M->90M
GC(4)  Pause Young 252M->118M
GC(5)  Pause Young 354M->157M
GC(6)  Pause Young 383M->194M
GC(7)  Pause Young 466M->238M
GC(8)  Pause Young 605M->296M
GC(9)  Pause Young (Concurrent Start) 654M->337M
GC(11) Pause Young (Prepare Mixed) 556M->263M
```

After each young collection, more and more live objects remain:
18 → 40 → 65 → 90 → 118 → 157 → 194 → 238 → 296 → 337 MiB. Old regions
grow from 2 to 299, at the end — 307.5 in the median. This is not "many allocations":
TelegramBots has fewer allocations than pengrad (49.6 vs 59.2 KB per
event). This is **retention** of objects.

pengrad has 6 MiB remaining after GC, old regions — 2. baseline — 9 MiB.
The difference in live set is about **56×** (338 vs 6 MiB), in GC time —
**11.7×** (84.5 vs 7.2 ms), which is close to the 14× claimed in the article for
`gc_ms_per_1k_events` (1.82 vs 0.13).

## 2. Cause: the consumer's unbounded queue

`DefaultLongPollingUpdateConsumer` (TelegramBots 10.4.0) uses:

```java
private final ExecutorService updatesProcessorExecutor =
        Executors.newSingleThreadExecutor();

@Override
public void consume(List<Update> updates) {
    updates.forEach(update ->
        updatesProcessorExecutor.execute(() -> consume(update)));
}
```

`Executors.newSingleThreadExecutor()` is a `ThreadPoolExecutor` with an
**unbounded `LinkedBlockingQueue`**. The polling thread puts all the updates of a
batch into it, and the single handler thread processes them one by one.
While the handler cannot keep up, the queue keeps `Update` objects (and with them — texts,
entities, reply/callback objects) alive. G1 sees a growing live set,
performs more young collections and promotes objects to old gen.

This is consistent with the fact that:

- in s1a (without sending) the queue does not have time to accumulate, and GC for TelegramBots
  is comparable to the others;
- in s1b (with a send for each update) the handler becomes slower than
  polling, the queue grows, the live set grows;
- in s2 (the handler sleeps 50 ms) the queue also grows, but the scenario is short and
  `Thread.sleep` dominates there, not GC.

## 3. Object-level confirmation: `jcmd GC.class_histogram`

A separate diagnostic run of s1b N=50000, TelegramBots naive,
`-Xms2g -Xmx2g`, `jcmd <pid> GC.class_histogram` 1.2 s after start
(the histogram triggers a full GC and perturbs the run; this is a snapshot, not a
performance measurement):

| Class | Instances | Bytes |
|---|---:|---:|
| `java.util.concurrent.LinkedBlockingQueue$Node` | 33,561 | 805,464 |
| `org.telegram.telegrambots.meta.api.objects.Update` | 33,560 | 4,564,160 |
| `org.telegram.telegrambots.meta.api.objects.message.Message` | 40,401 | 21,654,936 |
| `java.lang.String` | 683,946 | 16,414,704 |
| `org.telegram.telegrambots.meta.api.objects.MessageEntity` | 253,372 | 14,188,832 |
| `DefaultLongPollingUpdateConsumer$$Lambda` | 33,560 | 805,440 |

The number of `LinkedBlockingQueue$Node` matches the number of `Update` (33,560):
at that moment the queue holds ~33.5 thousand updates with the whole graph of
`Message`/`String`/`MessageEntity`. This is the holder of the live set.

JFR `jdk.OldObjectSample` on a cold run additionally shows
large `byte[]` (0.5–0.75 MB) about 1.5 s old and last-known heap
13.9–80.6 MB — consistent with retention of update bodies.

## 4. What this means for the article

Hypothesis 1 can be considered confirmed at the mechanism level:

> TelegramBots in s1b N=50000 retains 56 times more live data after
> GC than pengrad (338 vs 6 MiB), with fewer allocations. The GC log
> shows a monotonic growth of the live set and old regions; the consumer's source
> uses `newSingleThreadExecutor()` with an unbounded queue. This
> explains the 14× difference in `gc_ms_per_1k_events` better than "heavy
> Jackson": Jackson works the same way in s1a too, where GC for TelegramBots does not
> stand out.

Limitation of the wording: the GC log shows retention, but does not name the
holding object. Object-level confirmation requires JFR
(`jdk.ObjectCountAfterGC` / allocation stack traces). JFR runs were
launched separately; if they confirm the queue, the wording can be
strengthened to "the consumer's queue".

## 5. Warm-up: retention remains, the window changes

The `WARMUP=5000`/`10000` series (5 runs each, `results/20261204-1340-pending-warmup`)
does not remove retention: the GC log of warm runs still shows a live set
after GC of ~335–337 MiB and old regions ~301–308. What changes is not the queue's
behavior, but the **measurement window**: `throughput_window`/`gc_ms_per_1k_events`
start after the first 5000/10000 events, so the window does not include the
early young collections and the queue fill phase.

Therefore:

- cold N=50000: 1.82 ms GC/1k, 20.6 thousand upd/s;
- WARMUP=5000: 0.96 ms GC/1k, 24.8 thousand upd/s;
- WARMUP=10000: 0.53 ms GC/1k, 27.4 thousand upd/s.

This is not "warm-up made the library faster" and not "GC disappeared". These are two different
quantities: cold — together with the queue and its filling, warm — the steady
window. In the article they must be labeled exactly like this and the absolute
`wall` must not be compared (windows of different lengths).

## 6. Practical conclusion

For TelegramBots in long polling, backpressure matters. The default
`DefaultLongPollingUpdateConsumer` does not bound the queue: if the handler is
slower than polling, memory grows and GC starts working more often. In
tuned mode you need your own consumer that either bounds the queue or
does not read new batches until it has processed the current one. This is not "microsecond
optimization" but memory management.
