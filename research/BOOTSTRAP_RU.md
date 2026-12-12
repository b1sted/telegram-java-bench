# BOOTSTRAP: минимальный бот против `http://localhost:8080`

> English version: [BOOTSTRAP.md](BOOTSTRAP.md)

Ниже — план подключения каждой библиотеки к локальному мок-серверу без TLS. Код показывает ключевые фрагменты, а не готовый проект.

## Общий контракт мок-сервера

Все библиотеки вызывают `POST /bot<token>/<method>`. У TelegramBots некоторые пути в нижнем регистре (`getupdates`, `sendmessage`), поэтому мок должен нормализовать регистр или принимать оба варианта.

Минимальные ответы:

```json
// getMe
{"ok":true,"result":{"id":1,"is_bot":true,"first_name":"Bench","username":"bench_bot"}}

// deleteWebhook (нужен только TelegramBots)
{"ok":true,"result":true}

// getUpdates
{"ok":true,"result":[]}
// или
{"ok":true,"result":[{"update_id":1,"message":{"message_id":1,"date":1700000000,"chat":{"id":1,"type":"private"},"text":"hello"}}]}

// sendMessage
{"ok":true,"result":{"message_id":2,"date":1700000000,"chat":{"id":1,"type":"private"},"text":"hello"}}
```

Тела запросов:

- TelegramBots, Teleight, Telebof — `application/json`;
- pengrad — `application/x-www-form-urlencoded` (`chat_id=1&text=hello`);
- файлы — multipart (в наших сценариях не нужны).

---

## 1. TelegramBots

### Зависимости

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

`telegrambots-meta` придёт транзитивно. Нужен биндинг slf4j (например, `slf4j-simple`), иначе логи будут no-op.

### Инициализация с переопределением URL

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

Ограничение: `TelegramUrl` не поддерживает префикс пути, только scheme/host/port.

### Подключение кастомного Executor

Готового сеттера нет. Нужно реализовать `LongPollingUpdateConsumer`:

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

Для наивного варианта — `DefaultLongPollingUpdateConsumer` (1 поток, неограниченная очередь).

### Что вызывается при старте

1. `deleteWebhook` — синхронно; мок должен вернуть `result=true`.
2. `getUpdates` — затем в цикле.

`getMe` не вызывается.

---

## 2. Java API (pengrad)

### Зависимость

```xml
<dependency>
  <groupId>com.github.pengrad</groupId>
  <artifactId>java-telegram-bot-api</artifactId>
  <version>10.4.0</version>
</dependency>
```

### Инициализация с переопределением URL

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

`apiUrl` без завершающего слеша: код добавляет `token + "/"`.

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

### Кастомный Executor

Встроенного нет. Обработчик выполняется в потоке диспетчера OkHttp. Чтобы не блокировать polling, нужно вынести обработку вручную:

```java
ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
bot.setUpdatesListener(updates -> {
    for (Update u : updates) pool.submit(() -> handle(u));
    return UpdatesListener.CONFIRMED_UPDATES_ALL;
});
```

Но тогда offset подтверждает батч до завершения задач.

### Что вызывается при старте

Только `getUpdates`. `getMe`/`deleteWebhook` не вызываются.

---

## 3. Teleight Bots

### Зависимость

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

Требуется JDK 25.

### Инициализация с переопределением URL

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

`endpointUrl` должен включать `/bot` (по умолчанию — `https://api.telegram.org/bot`).

`registerLongPolling` асинхронный: callback выполняется после успешного `getMe`. Прежде чем подавать апдейты в мок, нужно дождаться callback (или синхронизироваться иначе), иначе первые вызовы `getUpdates` могут уйти до готовности бота.

### Кастомный Executor

Нет. Обработчики выполняются в `ForkJoinPool.commonPool()`. Влиять можно только на общий пул глобально:

```bash
-Djava.util.concurrent.ForkJoinPool.common.parallelism=16
```

Или форкнуть библиотеку.

### Что вызывается при старте

1. `getMe` — до запуска цикла polling (поток polling ждёт завершения `getMe`).
2. `getUpdates` — затем в цикле.

`deleteWebhook` не вызывается. Мок должен поддерживать `getMe`.

---

## 4. Telebof

### Зависимость

```xml
<dependency>
  <groupId>io.github.natanimn</groupId>
  <artifactId>telebof</artifactId>
  <version>2.3.0</version>
</dependency>
```

### Инициализация с переопределением URL (критично)

```java
import io.github.natanimn.telebof.BotClient;

BotClient bot = new BotClient.Builder(TOKEN)
        .localBotApiUrl("http://localhost:8080/bot%s/%s") // %s/%s ОБЯЗАТЕЛЬНЫ
        .limit(100)
        .timeout(50)
        .skipOldUpdates(false)
        .build();
```

Почему `%s/%s`: код делает `String.format(URL, botToken, methodName)`. Если передать `"http://localhost:8080/bot"`, все методы пойдут на один и тот же URL. Это проверено локально с помощью `String.format`.

### Обработчик

```java
bot.onMessage(filter -> filter.text(), (ctx, message) -> {
    ctx.sendMessage(message.getChat().getId(), message.getText()).exec();
});
bot.startPolling();
```

### Кастомный Executor

Нет. Только:

```java
// фиксированный пул из 8 потоков
new BotClient.Builder(TOKEN)
        .localBotApiUrl("http://localhost:8080/bot%s/%s")
        .numThreads(8)
        .build();

// или виртуальный поток на задачу
new BotClient.Builder(TOKEN)
        .localBotApiUrl("http://localhost:8080/bot%s/%s")
        .useVirtualThread(true)
        .build();
```

### Что вызывается при старте

1. `getMe` — синхронно в `startPolling()`.
2. `getUpdates` с `offset=-1` (если `skipOldUpdates=true`; в примере выше он `false`, поэтому сразу происходит обычный).
3. `getUpdates` с текущим offset — затем в цикле.

`deleteWebhook` не вызывается.

---

## Чек-лист перед запуском

- [ ] Мок отвечает на `getMe` (Teleight, Telebof).
- [ ] Мок отвечает `{"ok":true,"result":true}` на `deleteWebhook` (TelegramBots).
- [ ] Мок принимает `getUpdates` и `sendMessage` в нижнем регистре (TelegramBots: `getupdates`, `sendmessage`).
- [ ] Мок принимает и JSON, и form-urlencoded (pengrad).
- [ ] Для Telebof URL содержит `%s/%s`.
- [ ] Для Teleight используется JDK 25.
- [ ] Для всех отключено логирование тел (не вызывать pengrad `debug()`; не задавать `telebof.logLevel=INFO`).
- [ ] Диспетчер/таймауты OkHttp зафиксированы для TelegramBots/pengrad/Telebof, чтобы сравнение было честным.
- [ ] Для сценария 2 зафиксировано число потоков обработки (TelegramBots 1, pengrad 1, Telebof `numThreads`, Teleight commonPool).
