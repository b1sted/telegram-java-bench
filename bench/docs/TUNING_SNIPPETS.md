# Tuning snippets: minimal tuning without the harness

> Русская версия: [TUNING_SNIPPETS_RU.md](TUNING_SNIPPETS_RU.md)

Date: 2026-12-04. For the article, the tuning size is counted from these
snippets; the article uses these snippets rather than a naive-to-tuned diff. A
snippet is what a library user writes themselves: an executor for handlers,
`OkHttpClient`/`Dispatcher`/`ConnectionPool`, a concurrency limit. Env parsing,
metrics, the mock, `update_id` correlation, and the shared `bot-common` are not
counted.

Non-empty lines of code are counted; lines consisting only of a comment are not
counted. Inline comments remain on the code line.

| Library | Lines of tuning | What it includes |
|---|---:|---|
| TelegramBots 10.4.0 | 22 | consumer with external executor, send client with Dispatcher/ConnectionPool |
| pengrad 10.4.0 | 29 | external executor, send client, `Semaphore` for the sync path |
| Telebof 2.3.0 | 8 | only `numThreads(1)`; there is no safe tuned mode |
| baseline (not a library) | 19 | reference: handler pool + two `Semaphore`s |

## TelegramBots 10.4.0

```java
int threads = 50;                 // THREADS
int concurrency = threads;        // CONCURRENCY

Dispatcher dispatcher = new Dispatcher();
dispatcher.setMaxRequests(concurrency);
dispatcher.setMaxRequestsPerHost(concurrency);
OkHttpClient sendClient = new OkHttpClient.Builder()
        .dispatcher(dispatcher)
        .connectionPool(new ConnectionPool(concurrency, 5, TimeUnit.MINUTES))
        .build();
TelegramClient client = new OkHttpTelegramClient(sendClient, token, url);

ExecutorService handlers = Executors.newFixedThreadPool(threads);
LongPollingUpdateConsumer consumer = new LongPollingUpdateConsumer() {
    @Override public void consume(List<Update> updates) {
        for (Update update : updates) {
            handlers.execute(() -> handle(update));
        }
    }
    @Override public void close() {
        handlers.shutdown();
    }
};
app.registerBot(token, () -> url, new DefaultGetUpdatesGenerator(), consumer);
```

`OkHttpTelegramClient.execute()` internally does `executeAsync().get()`, so
synchronous sending also goes through the Dispatcher and is subject to
`maxRequests`/`maxRequestsPerHost`. A separate `Semaphore` is not needed.
Polling uses its own standard client so that long polling does not occupy a send
dispatcher slot.

## pengrad 10.4.0

```java
int threads = 50;                 // THREADS
int concurrency = threads;        // CONCURRENCY

Dispatcher dispatcher = new Dispatcher();
dispatcher.setMaxRequests(concurrency);
dispatcher.setMaxRequestsPerHost(concurrency);
OkHttpClient okHttp = new OkHttpClient.Builder()
        .dispatcher(dispatcher)
        .connectionPool(new ConnectionPool(concurrency, 5, TimeUnit.MINUTES))
        .build();
TelegramBot bot = new TelegramBot.Builder(token)
        .apiUrl(apiUrl)
        .okHttpClient(okHttp)
        .build();

ExecutorService handlers = Executors.newFixedThreadPool(threads);
bot.setUpdatesListener(updates -> {
    for (Update update : updates) {
        handlers.execute(() -> handle(update));
    }
    return UpdatesListener.CONFIRMED_UPDATES_ALL;
}, error -> log.warn("polling: {}", error.toString()));

Semaphore sendPermits = new Semaphore(concurrency);
void send(long chatId, String text) throws InterruptedException {
    sendPermits.acquire();
    try {
        bot.execute(new SendMessage(chatId, text));
    } finally {
        sendPermits.release();
    }
}
```

Synchronous `bot.execute(...)` uses `Call.execute()` and bypasses
`Dispatcher.maxRequestsPerHost`, so the `Semaphore` is a mandatory part of the
tuned mode, not a duplication of the Dispatcher. `ConnectionPool` equals
`CONCURRENCY`; one keep-alive connection may occupy the long poll.

## Telebof 2.3.0

```java
BotClient bot = new BotClient.Builder(token)
        .localBotApiUrl(apiUrl + "/bot%s/%s")
        .limit(100)
        .timeout(2)
        .skipOldUpdates(false)
        .numThreads(1)
        .useVirtualThread(false)
        .build();
```

This is not a full tuned mode: `numThreads > 1` reproduces the race on the
shared `Request.Builder`, and virtual threads hang in OkHttp
5.0.0-alpha.12. In the metrics this mode is marked `tuned_supported=false`, and
in the article Telebof is shown separately as "the only safe setting without a
fork" rather than as an equal tuned variant.

## baseline (reference, not a library)

```java
int threads = 50;                 // THREADS
int concurrency = threads;        // CONCURRENCY

ExecutorService handlers = Executors.newFixedThreadPool(threads);
Semaphore dbPermits = new Semaphore(concurrency);
Semaphore sendPermits = new Semaphore(concurrency);

void handle(UpdateView update) {
    dbPermits.acquire();
    try {
        Thread.sleep(dbDelayMs);
    } finally {
        dbPermits.release();
    }
    sendPermits.acquire();
    try {
        send(update.chatId(), reply(update));
    } finally {
        sendPermits.release();
    }
}
```

The baseline shows the "bare JDK" ceiling: `java.net.http.HttpClient` without
library constraints, only a handler pool and two `Semaphore`s.
