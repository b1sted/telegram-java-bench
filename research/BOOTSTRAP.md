# BOOTSTRAP: a minimal bot against `http://localhost:8080`

> Русская версия: [BOOTSTRAP_RU.md](BOOTSTRAP_RU.md)

Below is a plan for connecting each library to a local mock server without TLS. The code shows the key snippets, not a ready-made project.

## Common mock server contract

All libraries call `POST /bot<token>/<method>`. For TelegramBots, some paths are lowercase (`getupdates`, `sendmessage`), so the mock must normalize the case or accept both variants.

Minimal responses:

```json
// getMe
{"ok":true,"result":{"id":1,"is_bot":true,"first_name":"Bench","username":"bench_bot"}}

// deleteWebhook (needed only by TelegramBots)
{"ok":true,"result":true}

// getUpdates
{"ok":true,"result":[]}
// or
{"ok":true,"result":[{"update_id":1,"message":{"message_id":1,"date":1700000000,"chat":{"id":1,"type":"private"},"text":"hello"}}]}

// sendMessage
{"ok":true,"result":{"message_id":2,"date":1700000000,"chat":{"id":1,"type":"private"},"text":"hello"}}
```

Request bodies:

- TelegramBots, Teleight, Telebof — `application/json`;
- pengrad — `application/x-www-form-urlencoded` (`chat_id=1&text=hello`);
- files — multipart (not needed in our scenarios).

---

## 1. TelegramBots

### Dependencies

```xml
<dependency>
  <groupId>org.telegram</groupId>
  <artifactId>telegrambots-longpolling</artifactId>
  <version>10.4.0</version>
</dependency>
<dependency>
  <groupId>org.telegram</groupId>
  <artifactId>telegrambots-client</artifactId>
  <version>10.4.0</version>
</dependency>
```

`telegrambots-meta` will come in transitively. An slf4j binding is needed (for example, `slf4j-simple`), otherwise the logs are a no-op.

### Initialization with URL override

```java
import okhttp3.OkHttpClient;
import org.telegram.telegrambots.meta.TelegramUrl;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import tools.jackson.databind.json.JsonMapper;

TelegramUrl url = TelegramUrl.builder()
        .schema("http")
        .host("localhost")
        .port(8080)
        .build();

OkHttpClient http = new OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build();

TelegramBotsLongPollingApplication app =
        new TelegramBotsLongPollingApplication(JsonMapper::new, () -> http);

TelegramClient client = new OkHttpTelegramClient(http, TOKEN, url);
```

Limitation: `TelegramUrl` does not support a path prefix, only scheme/host/port.

### Plugging in a custom Executor

There is no ready-made setter. You need to implement `LongPollingUpdateConsumer`:

```java
LongPollingUpdateConsumer consumer = new LongPollingUpdateConsumer() {
    private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();

    @Override
    public void consume(List<Update> updates) {
        for (Update u : updates) {
            pool.submit(() -> {
                if (u.hasMessage() && u.getMessage().hasText()) {
                    client.execute(new SendMessage(
                            u.getMessage().getChatId().toString(),
                            u.getMessage().getText()));
                }
            });
        }
    }

    @Override
    public void close() { pool.shutdown(); }
};

app.registerBot(TOKEN, () -> url, new DefaultGetUpdatesGenerator(), consumer);
```

For the naive variant — `DefaultLongPollingUpdateConsumer` (1 thread, unbounded queue).

### What it calls at startup

1. `deleteWebhook` — synchronously; the mock must return `result=true`.
2. `getUpdates` — then in a loop.

`getMe` is not called.

---

## 2. Java API (pengrad)

### Dependency

```xml
<dependency>
  <groupId>com.github.pengrad</groupId>
  <artifactId>java-telegram-bot-api</artifactId>
  <version>10.4.0</version>
</dependency>
```

### Initialization with URL override

```java
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.request.GetUpdates;

TelegramBot bot = new TelegramBot.Builder(TOKEN)
        .apiUrl("http://localhost:8080/bot")
        .fileApiUrl("http://localhost:8080/file/bot")
        .build();
```

`apiUrl` without a trailing slash: the code appends `token + "/"`.

### Long polling

```java
GetUpdates getUpdates = new GetUpdates()
        .limit(100)
        .timeout(50);

bot.setUpdatesListener(updates -> {
    for (Update u : updates) {
        if (u.message() != null && u.message().text() != null) {
            bot.execute(new SendMessage(
                    u.message().chat().id(),
                    u.message().text()));
        }
    }
    return UpdatesListener.CONFIRMED_UPDATES_ALL;
}, e -> e.printStackTrace(), getUpdates);
```

### Custom Executor

There is no built-in one. The handler runs on the OkHttp Dispatcher thread. To avoid blocking polling, you must offload manually:

```java
ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
bot.setUpdatesListener(updates -> {
    for (Update u : updates) pool.submit(() -> handle(u));
    return UpdatesListener.CONFIRMED_UPDATES_ALL;
});
```

But then the offset confirms the batch before the tasks complete.

### What it calls at startup

Only `getUpdates`. `getMe`/`deleteWebhook` are not called.

---

## 3. Teleight Bots

### Dependency

```kotlin
// Gradle
implementation("org.teleight:TeleightBots:1.3.0")
```

```xml
<!-- Maven -->
<dependency>
  <groupId>org.teleight</groupId>
  <artifactId>TeleightBots</artifactId>
  <version>1.3.0</version>
</dependency>
```

JDK 25 is required.

### Initialization with URL override

```java
import org.teleight.teleightbots.TeleightBots;
import org.teleight.teleightbots.bot.settings.LongPollingBotSettings;
import org.teleight.teleightbots.event.bot.UpdateReceivedEvent;
import org.teleight.teleightbots.api.methods.SendMessage;
import org.teleight.teleightbots.api.objects.Update;

LongPollingBotSettings settings = LongPollingBotSettings.ofBuilder()
        .endpointUrl("http://localhost:8080/bot")
        .updatesLimit(100)
        .updatesTimeout(50)
        .build();

TeleightBots.getBotManager().registerLongPolling(TOKEN, USERNAME, settings, bot -> {
    bot.getEventManager().addListener(UpdateReceivedEvent.class, event -> {
        Update u = event.update();
        if (u.message() != null && u.message().text() != null) {
            bot.execute(SendMessage.ofBuilder(
                    u.message().chatId(),
                    u.message().text()).build());
        }
    });
});
```

`endpointUrl` must include `/bot` (the default is `https://api.telegram.org/bot`).

`registerLongPolling` is asynchronous: the callback runs after a successful `getMe`. Before feeding updates into the mock, you must wait for the callback (or synchronize some other way), otherwise the first `getUpdates` calls may go out before the bot is ready.

### Custom Executor

No. The handlers run on `ForkJoinPool.commonPool()`. You can only influence the common pool globally:

```bash
-Djava.util.concurrent.ForkJoinPool.common.parallelism=16
```

Or fork the library.

### What it calls at startup

1. `getMe` — before the polling loop starts (the polling thread waits for `getMe` to complete).
2. `getUpdates` — then in a loop.

`deleteWebhook` is not called. The mock must support `getMe`.

---

## 4. Telebof

### Dependency

```xml
<dependency>
  <groupId>io.github.natanimn</groupId>
  <artifactId>telebof</artifactId>
  <version>2.3.0</version>
</dependency>
```

### Initialization with URL override (critical)

```java
import io.github.natanimn.telebof.BotClient;

BotClient bot = new BotClient.Builder(TOKEN)
        .localBotApiUrl("http://localhost:8080/bot%s/%s") // %s/%s is MANDATORY
        .limit(100)
        .timeout(50)
        .skipOldUpdates(false)
        .build();
```

Why `%s/%s`: the code does `String.format(URL, botToken, methodName)`. If you pass `"http://localhost:8080/bot"`, all methods will go to the same URL. This has been verified locally with `String.format`.

### Handler

```java
bot.onMessage(filter -> filter.text(), (ctx, message) -> {
    ctx.sendMessage(message.getChat().getId(), message.getText()).exec();
});
bot.startPolling();
```

### Custom Executor

No. Only:

```java
// fixed pool of 8 threads
new BotClient.Builder(TOKEN)
        .localBotApiUrl("http://localhost:8080/bot%s/%s")
        .numThreads(8)
        .build();

// or a virtual thread per task
new BotClient.Builder(TOKEN)
        .localBotApiUrl("http://localhost:8080/bot%s/%s")
        .useVirtualThread(true)
        .build();
```

### What it calls at startup

1. `getMe` — synchronously in `startPolling()`.
2. `getUpdates` with `offset=-1` (if `skipOldUpdates=true`; in the example above it is `false`, so a regular one happens right away).
3. `getUpdates` with the current offset — then in a loop.

`deleteWebhook` is not called.

---

## Checklist before running

- [ ] The mock responds to `getMe` (Teleight, Telebof).
- [ ] The mock responds with `{"ok":true,"result":true}` to `deleteWebhook` (TelegramBots).
- [ ] The mock accepts `getUpdates` and `sendMessage` in lowercase (TelegramBots: `getupdates`, `sendmessage`).
- [ ] The mock accepts both JSON and form-urlencoded (pengrad).
- [ ] For Telebof, the URL contains `%s/%s`.
- [ ] For Teleight, JDK 25 is used.
- [ ] For all, body logging is disabled (do not call pengrad `debug()`; do not set `telebof.logLevel=INFO`).
- [ ] OkHttp dispatcher/timeouts are pinned for TelegramBots/pengrad/Telebof so the comparison is fair.
- [ ] For scenario 2, the number of processing threads is pinned (TelegramBots 1, pengrad 1, Telebof `numThreads`, Teleight commonPool).
