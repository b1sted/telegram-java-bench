# Smoke: experimental verification of the "open questions"

> Русская версия: [RESULTS_RU.md](RESULTS_RU.md)

The bench is assembled in `smoke/` (Gradle, Groovy DSL, JDK 21). Three libraries were tested:
TelegramBots 10.4.0, pengrad/java-telegram-bot-api 10.4.0, Telebof 2.3.0.
Teleight was excluded per the task constraints.

All raw artifacts live in `smoke/results/<case>/`:

- `stub.log` — stub server log (method, path case, Content-Type, time,
  server thread name, remote port/connection, HTTP version, body);
- `app.log` — application stdout+stderr (including `jdk.tracePinnedThreads`);
- `dump-1.txt`, `dump-2.txt`, `dump-3.txt` — three `jcmd <pid> Thread.print`
  snapshots for the `handler200` scenario;
- `meta.txt` — command, exit code, duration.

Note: the raw per-case logs are not stored in git; they can be regenerated
with `./run-all.sh`.

Reproduction:

```bash
cd smoke
./run-all.sh          # build + all scenarios
# or, if installDist is already built:
SKIP_BUILD=1 ./run-all.sh
```

## Bench and important caveats

- The stub is `com.sun.net.httpserver.HttpServer` on `http://localhost:8080`,
  HTTP/1.1, no TLS. Paths are case-insensitive: `/bot<token>/<method>`.
  It accepts JSON and `application/x-www-form-urlencoded`.
- `getMe` returns a **User object**, not `true`. This is a deliberate deviation
  from the literal contract in the task: with `{"ok":true,"result":true}` Telebof
  fails in `Gson` (`Expected BEGIN_OBJECT but was BOOLEAN`), because
  `startPolling()` does `getMe().exec()` and then `bot.getUsername()`.
  The experiment with `result:true` is preserved in
  `results/startup-telebof-getme-bool/`. `deleteWebhook` returns `true`,
  as required.
- The long-poll "empty" response is held for up to `timeout` seconds, but the bench
  sets a cap of `--hold-max-seconds=2` so that runs don't last for minutes.
  This does not affect request ordering, offset semantics or concurrency;
  for TelegramBots the real `timeout=50`, while for pengrad/Telebof the harness
  sets `timeout=2`.
- In the `handler200` and `exception5` scenarios, the offset is advanced by the library
  **before** the handler is invoked. Therefore the "loss" of an update on exception is a
  consequence of acknowledging the batch, not a stub bug.
- `async2000` was run without polling, to isolate async sending.
  In a real bot, polling and send share the dispatcher (this is separately visible
  in `handler200-pengrad-default`: a single TCP connection for everything).
- All measurements are localhost, a single client, no TLS. HTTP/2 is not negotiated;
  everywhere it is effectively HTTP/1.1.
- Example stub log line (showing method, case, Content-Type, time,
  server thread, connection and HTTP version):

```text
REQ ts=1796328976898 thread=stub-worker-1 http=POST
    rawPath=/bot123456:TESTTOKEN/getupdates ... method=getupdates ... case=lower
    ct=application/json; charset=utf-8 remotePort=60986 connReqNo=2 active=1
    proto=HTTP/1.1 body={"allowed_updates":[],"limit":100,...}
```


---

## 1. Connecting to the stub and startup requests

### Expected per the research

| Library | Expected order |
|---|---|
| TelegramBots | `deleteWebhook` → `getUpdates` (lowercase paths), no `getMe` |
| pengrad | only `getUpdates`, form-urlencoded body |
| Telebof | `getMe` → `getUpdates` (with `skipOldUpdates=true`, first `offset=-1`) |

### Observed

**TelegramBots** (`results/startup-telegrambots/stub.log`):

```text
REQ ... rawPath=/bot123456:TESTTOKEN/deleteWebhook ... method=deleteWebhook ... case=mixed
    ct=application/json; charset=utf-8 ... body={"method":"deleteWebhook"}
RESP ... method=deleteWebhook status=200 bytes=25
REQ ... rawPath=/bot123456:TESTTOKEN/getupdates ... method=getupdates ... case=lower
    ct=application/json; charset=utf-8
    body={"allowed_updates":[],"limit":100,"method":"getupdates","offset":1,"timeout":50}
```

**pengrad** (`results/startup-pengrad/stub.log`):

```text
REQ ... rawPath=/bot123456:TESTTOKEN/getUpdates ... method=getUpdates ... case=mixed
    ct=application/x-www-form-urlencoded ... body=limit=100&timeout=2
```

**Telebof, `skipOldUpdates=true`** (`results/startup-telebof-skipold/stub.log`):

```text
REQ ... rawPath=/bot123456:TESTTOKEN/getMe ... method=getMe ... ct=application/json ... body={}
REQ ... rawPath=/bot123456:TESTTOKEN/getUpdates ... body={"limit":100,"offset":-1,"timeout":2}
REQ ... rawPath=/bot123456:TESTTOKEN/getUpdates ... body={"limit":100,"timeout":2}
```

**Telebof, `skipOldUpdates=false`** (`results/startup-telebof/stub.log`):
`getMe` → `getUpdates` without `offset=-1` → then the normal loop.

### Discrepancy

None. The order and formats matched the research. The only correction to the
wording: for TelegramBots, `deleteWebhook` goes out in mixed case, while
`getupdates`/`sendmessage` are lowercase; the stub really does need to
be case-insensitive. For pengrad the path `getUpdates` is mixed case, and the body is form.

### Checking the Telebof URL format (a separate claim)

`localBotApiUrl("http://localhost:8080/bot%s/%s")` — works:
requests go to `/bot123456:TESTTOKEN/getMe`, `/getUpdates`,
`/sendMessage` (see above).

`localBotApiUrl("http://localhost:8080/bot")` — **does not work**:
`String.format` ignores the extra arguments, and all methods go to `/bot`.
The stub sees a path without a method segment:

```text
REQ ... rawPath=/bot token= method=null methodLower= case=none
    ct=application/json; charset=utf-8 ... body={}
RESP ... status=404 bytes=55
```

The application:

```text
Exception in thread "main" io.github.natanimn.telebof.exceptions.TelegramApiException:
    Error code: 404. Not Found
    at io.github.natanimn.telebof.requests.Api.makeRequest(Api.java:227)
    at io.github.natanimn.telebof.BotClient.startPolling(BotClient.java:1126)
```

**The claim "Telebof requires the format string `.../bot%s/%s`" is confirmed.**

Additionally: with `getMe -> {"ok":true,"result":true}` Telebof fails even
earlier, during deserialization:

```text
com.google.gson.JsonSyntaxException: java.lang.IllegalStateException:
    Expected BEGIN_OBJECT but was BOOLEAN at line 1 column 25 path $.result
    at io.github.natanimn.telebof.Util.parseApiResponse(Util.java:66)
```

---

## 2. Handler with `Thread.sleep(50)` + `sendMessage`, 200 updates

In every run the handler logged `Thread.currentThread().getName()`,
`isDaemon()` and a counter of concurrently active handlers. `jcmd` was taken
three times (files `dump-1..3.txt`).

### Summary

| Library | Handler thread | daemon | Max concurrent | jcmd |
|---|---|---:|---:|---|
| TelegramBots | `pool-1-thread-1` | false | 1 | `results/handler200-telegrambots-default/dump-*.txt` |
| pengrad | `OkHttp http://localhost:8080/...` | false | 1 | `results/handler200-pengrad-default/dump-*.txt` |
| Telebof | `pool-1-thread-1`, `pool-1-thread-2` | false | 2 | `results/handler200-telebof-default/dump-*.txt` |

### TelegramBots

The application:

```text
HANDLER_START ... update=1 ... thread=pool-1-thread-1 daemon=false active=1 max=1
...
ALL_HANDLED ... attempts=200 completed=200 maxActive=1
```

`jcmd` (dump-1), handler:

```text
"pool-1-thread-1" ... waiting on condition
   java.lang.Thread.State: TIMED_WAITING (sleeping)
    at java.lang.Thread.sleep0(Native Method)
    at smoke.telegrambots.Main.sleep(Main.java:257)
    at smoke.telegrambots.Main.handle(Main.java:157)
    at smoke.telegrambots.Main$1.consume(Main.java:99)
    at org.telegram.telegrambots.longpolling.util.DefaultLongPollingUpdateConsumer.lambda$consume$0(DefaultLongPollingUpdateConsumer.java:26)
    at java.util.concurrent.ThreadPoolExecutor.runWorker(ThreadPoolExecutor.java:1144)
```

The polling thread is separate:

```text
"pool-2-thread-1" ... runnable
   java.lang.Thread.State: RUNNABLE
    at sun.nio.ch.Net.poll(Native Method)
    ...
    at org.telegram.telegrambots.longpolling.BotSession.getUpdatesFromTelegram(BotSession.java:144)
```

Stub:

```text
SHUTDOWN ... requests=209 tcpConnections=2 maxActiveRequests=2
    sendMessage=200 getUpdates=8 ...
    requestsPerConnection={32770=200, 60986=9}
```

That is, polling and sending use different OkHttp clients/pools:
9 requests on the polling connection and 200 sendMessage on a separate one.

**Expected:** 1 thread, sequential, non-daemon. **Observed:** the same.
No discrepancies. The name `pool-1-thread-1` is the standard
`Executors.newSingleThreadExecutor()` factory.

### pengrad

The application:

```text
LISTENER ... size=100 thread=OkHttp http://localhost:8080/... daemon=false
HANDLER_START ... update=1 ... thread=OkHttp http://localhost:8080/... daemon=false active=1 max=1
...
LISTENER ... size=100 thread=OkHttp http://localhost:8080/... daemon=false
...
ALL_HANDLED ... attempts=200 completed=200 maxActive=1
```

`jcmd` (dump-1):

```text
"OkHttp http://localhost:8080/..." ... waiting on condition
   java.lang.Thread.State: TIMED_WAITING (sleeping)
    at java.lang.Thread.sleep0(Native Method)
    at smoke.pengrad.Main.sleep(Main.java:238)
    at smoke.pengrad.Main.handle(Main.java:130)
    at smoke.pengrad.Main.lambda$main$0(Main.java:90)
    at com.pengrad.telegrambot.impl.SleepUpdatesHandler$1.onResponse(SleepUpdatesHandler.java:80)
    at com.pengrad.telegrambot.impl.TelegramBotClient$1.onResponse(TelegramBotClient.java:56)
    at okhttp3.internal.connection.RealCall$AsyncCall.run(RealCall.kt:576)
    at java.util.concurrent.ThreadPoolExecutor.runWorker(ThreadPoolExecutor.java:1144)
```

Stub:

```text
SHUTDOWN ... requests=203 tcpConnections=1 maxActiveRequests=1
    sendMessage=200 getUpdates=3 ...
    requestsPerConnection={52516=203}
```

A single TCP connection for polling and send; the second `LISTENER` arrived only after
~5.1 s — polling was stalled while the handler slept. This confirms backpressure.

**Expected:** handler on the OkHttp Dispatcher thread, sequential,
polling blocked. **Observed:** the same, but the thread name in this version of
OkHttp is `OkHttp http://localhost:8080/...`, not `OkHttp Dispatcher`.
This is a clarification, not a discrepancy in the model.

### Telebof

The application:

```text
HANDLER_START ... messageId=1 ... thread=pool-1-thread-1 daemon=false active=1 max=1
HANDLER_START ... messageId=2 ... thread=pool-1-thread-2 daemon=false active=2 max=2
...
ALL_HANDLED ... attempts=200 completed=200 maxActive=2
```

`jcmd` (dump-1), both handlers:

```text
"pool-1-thread-1" ... TIMED_WAITING (sleeping)
    at smoke.telebof.Main.sleep(Main.java:207)
    at smoke.telebof.Main.handle(Main.java:111)
    at io.github.natanimn.telebof.BotClient.lambda$executeUpdate$1(BotClient.java:1015)
    at java.util.concurrent.ThreadPoolExecutor.runWorker(ThreadPoolExecutor.java:1144)

"pool-1-thread-2" ... TIMED_WAITING (sleeping)
    ... same stack
```

Polling:

```text
"pool-2-thread-1" ... RUNNABLE
    at ... io.github.natanimn.telebof.BotClient.retrieveUpdates(BotClient.java:1080)
    at io.github.natanimn.telebof.BotClient.runOnNewThread(BotClient.java:1099)
```

Stub:

```text
SHUTDOWN ... requests=207 tcpConnections=3 maxActiveRequests=3
    sendMessage=200 getUpdates=6 getMe=1 ...
    requestsPerConnection={57766=7, 57768=100, 57782=100}
```

Two handler threads → two send connections with 100 requests each; polling/getMe —
the third connection.

**Expected:** default 2 threads, ordering not guaranteed.
**Observed:** exactly 2 threads, both non-daemon. No discrepancies.

---

## 3. Exception in the handler on the 5th update

The handler threw `RuntimeException` before `sendMessage` when `update_id == 5`.

| Library | sendMessage on the stub | getUpdates after the error | Polling | Update 5 | Retry |
|---|---:|---:|---|---|---|
| TelegramBots | 199 | 8 | continues | lost | no |
| pengrad | 4 | 1 | **stopped** | lost | no |
| Telebof | 199 | 6 | continues | lost | no |

### TelegramBots

```text
HANDLER_START ... update=5 ... thread=pool-1-thread-1
HANDLER_THROW ... update=5 ... ex=java.lang.RuntimeException msg=intentional-handler-exception-update-5
Exception in thread "pool-1-thread-1" java.lang.RuntimeException: ...
HANDLER_START ... update=6 ... thread=pool-1-thread-2
ALL_HANDLED ... attempts=200 completed=200 maxActive=1
```

The pool replaced the dead worker (`pool-1-thread-1` → `pool-1-thread-2`),
polling continued, and update 5 was not retried (the offset had already advanced).
Stub: `sendMessage=199 getUpdates=8`.

**Expected:** polling continues, update lost, thread replaced.
**Observed:** the same. No discrepancies.

### pengrad

```text
HANDLER_THROW ... update=5 ... thread=OkHttp http://localhost:8080/...
Exception in thread "OkHttp Dispatcher" java.lang.RuntimeException: intentional-handler-exception-update-5
WATCHDOG ... attempts=5 completed=5 maxActive=1
```

Stub: `sendMessage=4 getUpdates=1`. The next `getUpdates` was not issued,
the callback thread died, and polling stopped.

**Expected:** polling stops, update lost. **Observed:** the same.
No discrepancies.

### Telebof

```text
HANDLER_START ... messageId=5 ... thread=pool-1-thread-1
HANDLER_THROW ... messageId=5 ... ex=java.lang.RuntimeException ...
Exception in thread "pool-1-thread-1" java.lang.RuntimeException: java.lang.RuntimeException: ...
HANDLER_START ... messageId=6 ... thread=pool-1-thread-1
ALL_HANDLED ... attempts=200 completed=200 maxActive=2
```

The pool replaced the worker (the new thread's name may match the previous one),
polling continued, update 5 was lost. Stub: `sendMessage=199 getUpdates=6`.

**Expected:** polling continues, update lost. **Observed:** the same.
No discrepancies.

---

## 4. `sendMessage` → HTTP 429 with `retry_after: 3`

The stub responded to **every** `sendMessage`:

```json
{"ok":false,"error_code":429,
 "description":"Too Many Requests: retry after 3",
 "parameters":{"retry_after":3}}
```

| Library | sendMessage requests | Auto-retry | What the calling code got |
|---|---:|---|---|
| TelegramBots | 5 | no | `TelegramApiRequestException` |
| pengrad | 5 | no | `SendResponse` with `ok=false`, `errorCode=429` |
| Telebof | 5 | no | `FloodError` (code 420) |

### TelegramBots

```text
SEND_ERROR ... ex=org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException
    msg=Error executing ... SendMessage query: [429] Too Many Requests: retry after 3
HANDLER_THROW ... ex=java.lang.RuntimeException ...
```

Stub: `sendMessage=5`. No retries. The exception type is the TelegramBots API
exception; the text contains `[429]` and `retry after 3`, but `retry_after`
is not used automatically.

**Expected:** no retry, an exception. **Observed:** the same.

### pengrad

```text
SEND_RESULT ... ok=false errorCode=429 description=Too Many Requests: retry after 3
```

Stub: `sendMessage=5`. There is no exception at all: the synchronous `execute`
returns a `SendResponse`, and the error must be checked manually.

**Expected:** a response with `ok=false`, no retry. **Observed:** the same.

### Telebof

```text
HANDLER_THROW ... ex=io.github.natanimn.telebof.exceptions.FloodError
    msg=[FLOOD_ERROR] - Too Many Requests: retry after 3
```

Stub: `sendMessage=5`. `FloodError` is a `TelegramApiException` with code
**420**, not 429; `retry_after` is present in `parameters`, but there is no automatic
retry.

**Expected:** `FloodError`, no retry. **Observed:** the same; the 420 vs 429 code
discrepancy is separately confirmed.

---

## 5. `getUpdates` → a single HTTP 500

The stub responded with 500 to the first `getUpdates`, then normally.

| Library | Behavior | Delay before retry | Hot loop | `System.exit` |
|---|---|---:|---|---|
| TelegramBots | backoff, then retry | ~554 ms (log: 509 ms) | no | no |
| pengrad | `ExceptionHandler`, sleep 100 ms, retry | ~155 ms | no | no |
| Telebof (single 500) | log, immediate retry | ~72 ms | no | **no** |
| Telebof (500 always) | log, immediate retry | ~42 ms | **yes, ~23.7 req/s** | no |

### TelegramBots

```text
[pool-2-thread-1] ERROR ... BotSession - Error received from Telegram GetUpdates Request,
    retrying in 509 millis...
```

Timestamps from the stub: `1796329063960` (500) → `1796329064514` (retry), then
normal long-poll responses. Total `getUpdates=7` over 12 s.

**Expected:** exponential backoff, polling continues.
**Observed:** the same. No hot loop.

### pengrad

```text
UPDATES_EXCEPTION ... ex=com.pengrad.telegrambot.TelegramException
    msg=GetUpdates failed with error_code 500 Internal Server Error
```

Timestamps: `1796329077556` → `1796329077711` (~155 ms, of which 100 ms is
`SleepUpdatesHandler.sleep`). Then normal polling.

**Expected:** exception handler + sleep + retry. **Observed:** the same.

### Telebof: a single 500

```text
[Telebof][ERROR] BotClient - Internal Server Error
```

Timestamps: `1796329091432` → `1796329091504` (~72 ms). The process did not terminate,
there was no `System.exit`; polling continued.

**Expected per the research:** a risk of `System.exit(1)` on `TelegramError`.
**Observed:** HTTP 500 is parsed into `TelegramApiException` (the default branch of
`throwIt`), not into `TelegramError`; `runOnNewThread` catches
`TelegramApiException`, logs it and continues. **`System.exit` on 500 is not
confirmed.**

### Telebof: 500 always (an additional run)

`results/updates500-telebof-always`: 113 `getUpdates` over 4.78 s
(~23.7 req/s), intervals ~40–45 ms, no backoff. This is a hot loop.

`System.exit(1)` does exist in Telebof, but it does not trigger on 500; it triggers,
for example, on a normal `stop()`: after exiting the polling loop, `shutDown()` is
called → `System.exit(1)`. Verified in `results/telebof-stop-exit`:

```text
CALL_STOP ...
# the process exited with exit code 1
```

**Bottom line:** the hot loop is confirmed; `System.exit` specifically on a `getUpdates`
error (500) is refuted.

---

## 6. 2000 asynchronous `sendMessage` calls

The stub delayed each `sendMessage` by 50 ms in order to observe concurrency.
Polling was not started. The async APIs were used:

- TelegramBots — `executeAsync(...)`;
- pengrad — `execute(request, Callback)`;
- Telebof — `.await(callback)`.

| Library | Total requests | TCP connections | Max concurrent | Requests per connection | HTTP |
|---|---:|---:|---:|---|---|
| TelegramBots | 2000 | 5 | 5 | 400 each | HTTP/1.1 |
| pengrad | 2000 | 5 | 5 | 400 each | HTTP/1.1 |
| Telebof | 2000 | 5 | 5 | 400 each | HTTP/1.1 |

Example (TelegramBots):

```text
SHUTDOWN ... requests=2000 tcpConnections=5 maxActiveRequests=5
    sendMessage=2000 getUpdates=0 ...
    protocols={HTTP/1.1=2000}
    requestsPerConnection={59374=400, 59378=400, 59380=400, 59388=400, 59406=400}
```

All three libraries, when sending **asynchronously**, hit the default
OkHttp Dispatcher `maxRequestsPerHost=5`, hold 5 keep-alive connections
and reuse them. No discrepancies with the research.

An important addition: this holds only for the async API. The synchronous
`Call.execute()` bypasses `Dispatcher.maxRequestsPerHost`; see section 8
(pengrad virtual: 120–166 TCP connections for 200 synchronous calls).

---

## 7. TelegramBots: `updates.parallelStream()` and the handler

`BotSession` does indeed contain `updates.parallelStream()`:

```java
lastReceivedUpdate.set(updates.parallelStream()
        .mapToInt(Update::getUpdateId)
        .max()
        .orElse(lastReceivedUpdate.get()));
```

But this `parallelStream` only computes the maximum `update_id`.
The handler is invoked later, via `updatesConsumer.consume(updates)`.

### What the bench showed

`handler200-telegrambots-default`:

- all 200 handlers ran on `pool-1-thread-1`;
- `maxActive=1`;
- `dump-1.txt` contains `ForkJoinPool.commonPool-worker-1..19`, but they are
  in the `waiting on condition` state (idle) while the handler sleeps in
  `pool-1-thread-1`.

Fragment of dump-1:

```text
"pool-1-thread-1" ... TIMED_WAITING (sleeping)
    at smoke.telegrambots.Main.handle(Main.java:157)
    ...
"ForkJoinPool.commonPool-worker-1" ... waiting on condition
"ForkJoinPool.commonPool-worker-2" ... waiting on condition
...
```

A control run where the **user** consumer itself does
`updates.parallelStream().forEach(handler)` (`results/parallel-telegrambots-user`):

```text
CONSUME ... size=100 callerThread=pool-1-thread-1
ALL_HANDLED ... attempts=200 completed=200 maxActive=21

HANDLER_START ... thread=ForkJoinPool.commonPool-worker-1 ...
HANDLER_START ... thread=ForkJoinPool.commonPool-worker-2 ...
...
HANDLER_START ... thread=pool-1-thread-1 ...
```

So `parallelStream` **can** produce a parallel handler, but only if the user
explicitly writes it that way. The library's `parallelStream` does not do this.

**The claim "`updates.parallelStream()` in TelegramBots leads to
parallel handler execution" is refuted.** What is confirmed is only
that `parallelStream` is used to compute the max `update_id`.

---

## 8. Virtual threads + `-Djdk.tracePinnedThreads=full`

In every run `APP_START` contains `tracePinned=full`, i.e. the flag
really was set.

| Variant | Updates | Handlers concurrent | Sent | TCP connections | Pinned traces |
|---|---:|---:|---:|---:|---|
| TelegramBots, custom virtual consumer | 200 | 200 | 200 | 6 | **none** |
| pengrad, manual virtual executor | 200 | 200 | 200 | **166** | **none** |
| Telebof, `useVirtualThread(true)` | 200 | 200 | 7 | 8 | **yes, `reason:MONITOR`** |
| Telebof, `useVirtualThread(true)` | 20 | 20 | 20 | 18 | none |

### TelegramBots

```text
APP_START ... tracePinned=full
ALL_HANDLED ... attempts=200 completed=200 maxActive=200
SEND_OK=200
SHUTDOWN ... tcpConnections=6 maxActiveRequests=6 sendMessage=200 ...
```

200 virtual threads reach the handler simultaneously (`maxActive=200`),
but `OkHttpTelegramClient.execute()` internally does `executeAsync(...).get()`,
so sends go through the Dispatcher and hit the 5 concurrent request limit.
There are no pinned traces.

### pengrad

```text
APP_START ... tracePinned=full
ALL_HANDLED ... attempts=200 completed=200 maxActive=200
SHUTDOWN ... tcpConnections=166 maxActiveRequests=47 sendMessage=200 ...
```

200 virtual threads simultaneously call the **synchronous**
`bot.execute(...)` → `Call.execute()`, which is not limited by
`maxRequestsPerHost`. In two runs the stub saw 120–166 TCP connections
and up to 47 concurrent requests for 200 sends. There are no pinned traces (OkHttp 5.3.2).

This is an important practical conclusion: "virtual threads + synchronous OkHttp" is
not "5 connections", but a burst of connections.

### Telebof

With `useVirtualThread(true)` and 200 updates the process **hangs**:

```text
APP_START ... tracePinned=full
WATCHDOG ... durationMs=15000 attempts=200 completed=7 maxActive=200
SHUTDOWN ... requests=18 tcpConnections=8 sendMessage=7 getUpdates=10
```

Pinned trace:

```text
VirtualThread[#124]/runnable@ForkJoinPool-1-worker-7 reason:MONITOR
    java.base/java.lang.VirtualThread$VThreadContinuation.onPinned(VirtualThread.java:199)
    ...
    java.base/java.util.concurrent.locks.ReentrantLock.lock(ReentrantLock.java:322)
    okhttp3.internal.concurrent.TaskQueue.schedule(TaskQueue.kt:66)
    okhttp3.internal.connection.RealConnectionPool.put(RealConnectionPool.kt:131)
    okhttp3.internal.connection.ConnectPlan.handleSuccess(ConnectPlan.kt:491) <== monitors:1
    okhttp3.internal.connection.FastFallbackExchangeFinder.find(FastFallbackExchangeFinder.kt:82)
    ...
    io.github.natanimn.telebof.requests.Api.postRequest(Api.java:174)
    io.github.natanimn.telebof.requests.Api.makeRequest(Api.java:224)
    io.github.natanimn.telebof.requests.AbstractBaseRequest.exec(AbstractBaseRequest.java:88)
    smoke.telebof.Main.handle(Main.java:114)
```

That is, the virtual thread parks while holding a monitor in
`ConnectPlan.handleSuccess` and cannot release the carrier. With 200
virtual threads the carrier pool (20 threads) is exhausted and processing
effectively stops.

Scale check:

- 20 updates — `completed=20`, 20 sends, no pinned traces;
- 200 updates without `tracePinnedThreads`, 60 s — `completed=12`,
  `sendMessage=40`; in another run — `completed=26`, `sendMessage=50`.
  So it is not an instantaneous deadlock, but an effective hang/livelock.

The cause is OkHttp **5.0.0-alpha.12** (Telebof), which still has
`synchronized`/monitors on the path `RealConnectionPool.put` →
`TaskQueue.schedule`. With pengrad (OkHttp 5.3.2) the same scenario does not
produce pinned traces.

**Expected per the research:** the virtual-thread + OkHttp risk was not tested.
**Observed:** for Telebof this is a real blocker; for TelegramBots and pengrad
pinning did not reproduce, but for pengrad a TCP connection explosion was found.

---

## Three claims — summary

### 1. Telebof URL format

**Confirmed.** `localBotApiUrl("http://localhost:8080/bot%s/%s")`
routes `getMe`, `getUpdates`, `sendMessage` to different paths.
The variant `localBotApiUrl("http://localhost:8080/bot")` sends everything to
`/bot`, the stub returns 404, and `startPolling()` fails with
`TelegramApiException`. This is exactly the trap described in the research.

### 2. pengrad handler thread

**Confirmed with a clarification.** The handler runs on the OkHttp callback
thread, synchronously inside `SleepUpdatesHandler.onResponse`, non-daemon, strictly
sequential (`maxActive=1`), and polling stops for the duration of `Thread.sleep(50)`.
The thread name in OkHttp 5.3.2 is not `OkHttp Dispatcher` but
`OkHttp http://localhost:8080/...`. The behavior model matches the research;
only the string name differs.

### 3. TelegramBots `parallelStream`

**Refuted** as regards "parallel handler execution".
The library's `updates.parallelStream()` is used only to compute
the maximum `update_id`; by default handlers run on a single
`pool-1-thread-1` (`maxActive=1`). `ForkJoinPool.commonPool-worker-*`
appear only if the user writes
`updates.parallelStream().forEach(handler)` themselves; in that control run
`maxActive=21`.

---

## Additional observations important for the benchmark

1. **Telebof `System.exit(1)`** — not on 500, but on a normal `stop()`:
   the polling loop finishes, `shutDown()` calls `System.exit(1)`.
   For the bench/benchmark this means that a clean Telebof shutdown
   kills the JVM with code 1.
2. **Telebof virtual threads** — 200 updates with `useVirtualThread(true)`
   are effectively not processed in a reasonable time; 20 are processed.
   For the tuned variant, either lower concurrency or a replacement of
   OkHttp/the library is needed.
3. **pengrad virtual threads + sync `execute`** — 120–166 TCP connections
   for 200 sends; `maxRequestsPerHost=5` does not apply to synchronous
   calls. For a fair comparison, async and sync must not be mixed.
4. **TelegramBots** — `execute()` internally uses `executeAsync().get()`,
   so even with 200 virtual threads sends go through the Dispatcher
   (5 connections), unlike Telebof/pengrad sync.
5. **Case-sensitive paths** — TelegramBots sends `getupdates`/`sendmessage`
   in lowercase; the stub must normalize case. This is
   confirmed by the logs.
6. **`getMe`** — the literal `{"ok":true,"result":true}` breaks Telebof;
   it needs a User object.

## Experiment limitations

- One host, localhost, one client, no TLS; HTTP/1.1.
- The long-poll hold in the stub is capped at 2 seconds (`--hold-max-seconds=2`),
  otherwise runs would take minutes. Offset semantics and request order
  are preserved.
- `jcmd` was taken at ~1 s intervals; this gives a snapshot, not a full trace.
- `async2000` ran without polling; in a real bot polling occupies
  a Dispatcher slot.
- For Telebof, the virtual experiment with 200 updates was stopped by the
  watchdog (15 s with trace, 60 s without trace); this does not justify claiming
  "eternal deadlock", but it does record a practical hang.
