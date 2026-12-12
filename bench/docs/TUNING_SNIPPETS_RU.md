# Фрагменты тюнинга: минимальный тюнинг без харнесса

> English version: [TUNING_SNIPPETS.md](TUNING_SNIPPETS.md)

Дата: 2026-12-04. Для статьи размер тюнинга считается по этим фрагментам;
статья использует эти фрагменты, а не diff от naive к tuned. Фрагмент — это то,
что пользователь библиотеки пишет сам: executor для обработчиков,
`OkHttpClient`/`Dispatcher`/`ConnectionPool`, ограничение параллелизма. Разбор
переменных окружения, метрики, мок, корреляция `update_id` и общий `bot-common`
не учитываются.

Считаются непустые строки кода; строки, состоящие только из комментария, не
считаются. Встроенные комментарии остаются на строке кода.

| Библиотека | Строк тюнинга | Что включает |
|---|---:|---|
| TelegramBots 10.4.0 | 22 | consumer с внешним executor'ом, клиент отправки с Dispatcher/ConnectionPool |
| pengrad 10.4.0 | 29 | внешний executor, клиент отправки, `Semaphore` для синхронного пути |
| Telebof 2.3.0 | 8 | только `numThreads(1)`; безопасного tuned-режима нет |
| baseline (не библиотека) | 19 | для справки: пул обработчиков + два `Semaphore` |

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

`OkHttpTelegramClient.execute()` внутри делает `executeAsync().get()`, поэтому
синхронная отправка тоже проходит через Dispatcher и подчиняется
`maxRequests`/`maxRequestsPerHost`. Отдельный `Semaphore` не нужен. Опрос
использует собственный стандартный клиент, чтобы long polling не занимал слот
диспетчера отправки.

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

Синхронный `bot.execute(...)` использует `Call.execute()` и обходит
`Dispatcher.maxRequestsPerHost`, поэтому `Semaphore` — обязательная часть
tuned-режима, а не дублирование Dispatcher. `ConnectionPool` равен
`CONCURRENCY`; одно keep-alive-соединение может занимать long poll.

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

Это не полноценный tuned-режим: `numThreads > 1` воспроизводит гонку на общем
`Request.Builder`, а виртуальные потоки зависают в OkHttp
5.0.0-alpha.12. В метриках этот режим помечается `tuned_supported=false`, а в
статье Telebof показан отдельно как «единственная безопасная настройка без
форка», а не как равноправный tuned-вариант.

## baseline (для справки, не библиотека)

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

baseline показывает «потолок голого JDK»: `java.net.http.HttpClient` без
ограничений библиотеки, только пул обработчиков и два `Semaphore`.
