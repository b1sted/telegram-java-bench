# TelegramBots (rubenlagus/TelegramBots)

> English version: [TelegramBots.md](TelegramBots.md)

> Репозиторий: `libs/TelegramBots`  
> Изученная версия: тег `v10.4.0`, HEAD на этом теге.  
> Для сценария long polling + sendMessage нужны модули `telegrambots-longpolling` и `telegrambots-client`; `telegrambots-meta` подтягивается транзитивно.

## A. Общая информация

**Суть.** Версия 10.4.0, MIT, Java 17, Maven, многомодульный проект. Для бенчмарка достаточно двух модулей: long polling и клиент OkHttp. Остальные модули (webhook, spring starters, extensions, abilities, jetty-adapter, bom, test-reports) для сценария не нужны.

**Подтверждение.**

- Версия и тег:
  - `libs/TelegramBots/pom.xml:10` — `<version>10.4.0</version>`
  - `git describe --tags` → `v10.4.0`; `git log -1 --format=%cd` → `Tue Nov 24 00:26:59 2026 +0000`; последний коммит — `chore: bump version to 10.4.0`.
- Лицензия:
  - `libs/TelegramBots/pom.xml:28` — `MIT License`.
- JDK:
  - `libs/TelegramBots/pom.xml:59` — `<java.version>17</java.version>`
  - `libs/TelegramBots/pom.xml:60` — `<maven.compiler.release>17</maven.compiler.release>`
- Система сборки: Maven (`libs/TelegramBots/pom.xml`, `mvnw`).
- Требуемые координаты Maven:
  - `org.telegram:telegrambots-longpolling:10.4.0`
  - `org.telegram:telegrambots-client:10.4.0`
  - `org.telegram:telegrambots-meta:10.4.0` — транзитивно.
- Основные зависимости:
  - `libs/TelegramBots/pom.xml:67` — Jackson 3.0.3 (`tools.jackson`).
  - `libs/TelegramBots/pom.xml:73` — OkHttp 4.12.0.
  - `libs/TelegramBots/pom.xml:68` — slf4j-api 2.0.12 (без привязки).
  - `telegrambots-client/pom.xml` — `commons-io`; `telegrambots-meta/pom.xml` — `commons-lang3`, `checker-qual`.
  - OkHttp 4.12 подтягивает Kotlin stdlib.
- Модули, не нужные для сценария бенчмарка (Spring Boot starter разбирается отдельно в разделе I): `telegrambots-webhook`, `telegrambots-client-jetty-adapter`, `telegrambots-springboot-longpolling-starter`, `telegrambots-springboot-webhook-starter`, `telegrambots-extensions`, `telegrambots-abilities`, `telegrambots-bom`, `telegrambots-test-reports`.

## B. Переопределение адреса API (критично)

**Суть.** Для методов API переопределение существует и работает без TLS: `TelegramUrl(schema, host, port, testServer)`. Для скачивания файлов переопределения нет — URL жёстко зашит как `https://api.telegram.org/file/...`. Префикс пути (например, `/api`) задать нельзя: только scheme/host/port. При старте библиотека сама вызывает `deleteWebhook`, затем `getUpdates`; `getMe` она не вызывает.

**Как задать базовый URL.**

У `registerBot` есть перегрузка, принимающая `Supplier<TelegramUrl>`:

```java
TelegramUrl url = TelegramUrl.builder()
        .schema("http")
        .host("localhost")
        .port(8080)
        .build(); // testServer=false

TelegramBotsLongPollingApplication app = new TelegramBotsLongPollingApplication();
app.registerBot(token, () -> url, new DefaultGetUpdatesGenerator(), consumer);
```

Подтверждение:

- `libs/TelegramBots/telegrambots-meta/src/main/java/org/telegram/telegrambots/meta/TelegramUrl.java:13-18`:
  > `private String schema; private String host; private int port; ... DEFAULT_URL = new TelegramUrl("https", "api.telegram.org", 443, false);`
- `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/TelegramBotsLongPollingApplication.java:64-78` — `registerBot(String, Supplier<TelegramUrl>, Function<Integer, GetUpdates>, LongPollingUpdateConsumer)`.
- Тест с MockWebServer подтверждает сценарий: `libs/TelegramBots/telegrambots-longpolling/src/test/java/org/telegram/telegrambots/longpolling/TestTelegramBotsLongPollingApplicationIntegration.java:53-58`:
  > `telegramUrl = TelegramUrl.builder().schema(mockUrl.scheme()).host(mockUrl.host()).port(mockUrl.port()).build();`

**Как строится URL метода.**

`BotSession.buildUrl` собирает `scheme://host:port/bot<token>/<method>`:

- `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/BotSession.java:204-217`:
  > `.scheme(telegramUrl.getSchema()).host(telegramUrl.getHost()).port(telegramUrl.getPort()).addPathSegment("bot" + botToken); ... builder.addPathSegment(methodPath);`

Отправляющий клиент строит URL так же: `libs/TelegramBots/telegrambots-client/src/main/java/org/telegram/telegrambots/client/okhttp/OkHttpTelegramClient.java:985-999`.

**URL скачивания файлов.**

Переопределения нет:

- `libs/TelegramBots/telegrambots-meta/src/main/java/org/telegram/telegrambots/meta/api/objects/File.java:61-65`:
  > `return MessageFormat.format("https://api.telegram.org/file/bot{0}/{1}", botToken, filePath);`

`downloadFileAsync` использует ровно `file.getFileUrl(botToken)` (`OkHttpTelegramClient.java:861-864`). Поэтому скачивание файлов с mock-сервера не будет работать без форка/прокси. Сценариям 1–3 файлы не нужны.

**Локальный сервер Bot API.** Поддерживается: `TelegramUrl` + `testServer`; отдельного флага «local» нет, но scheme/host/port переопределяются. Ограничение — нет префикса пути.

**HTTP без TLS.** Да, `schema("http")`; `HttpUrl.Builder` это принимает.

**Что отправляется при старте (точный список).**

1. `deleteWebhook` — синхронно, до планирования опроса.
2. `getUpdates` — в цикле.

`getMe`, `setMyCommands` и т. п. не вызываются.

- `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/BotSession.java:102-105`:
  > `private ScheduledFuture<?> createPollerTask() ... { executeDeleteWebhook(); return executor.scheduleAtFixedRate(...); }`
- `BotSession.java:167-187` — `deleteWebhook`; при не-2xx или `result != true` бросается `TelegramApiErrorResponseException`, и `registerBot` завершается ошибкой.
- `BotSession.java:105-121` — после успешного `deleteWebhook` следуют `getUpdates` и `updatesConsumer.consume(updates)`.

**Требование к mock:** `POST /bot<token>/deleteWebhook` должен возвращать `{"ok":true,"result":true}`. Иначе бот не зарегистрируется.

## C. HTTP-клиент

**Суть.** OkHttp 4.12.0. Клиент можно передать снаружи. Для опроса фабрика по умолчанию даёт dispatcher 100/100, pool 100, read 100 с, write 70 с, connect 75 с. Но `new OkHttpTelegramClient(token)` использует `new OkHttpClient.Builder().build()` — там стандартные таймауты OkHttp (10 с) и dispatcher 64/5. Клиент создаётся один раз на сессию/клиент, а не на запрос.

**Подтверждение.**

- Версия: `libs/TelegramBots/pom.xml:73` — `okhttp.version = 4.12.0`.
- Кастомный клиент для опроса:
  - `TelegramBotsLongPollingApplication.java:42-43` — конструктор, принимающий `Supplier<OkHttpClient>`.
- Кастомный клиент для отправки:
  - `OkHttpTelegramClient.java:98-105` — конструктор `(JsonMapper, OkHttpClient, String, TelegramUrl)`.
- Фабрика опроса по умолчанию:
  - `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/util/TelegramOkHttpClientFactory.java:29-44`:
    > `dispatcher.setMaxRequests(100); dispatcher.setMaxRequestsPerHost(100); ... new ConnectionPool(100, 75, TimeUnit.SECONDS) ... readTimeout(100) ... writeTimeout(70) ... connectTimeout(75)`
  - `ConnectionPool(100, 75, TimeUnit.SECONDS)` — до 100 idle-соединений, keep-alive 75 с. У клиента OkHttp по умолчанию pool 5, keep-alive 5 минут.
- Конструктор отправляющего клиента по умолчанию:
  - `OkHttpTelegramClient.java:113-118`:
    > `this(new OkHttpClient.Builder().build(), botToken, telegramUrl);`
  - Это стандартные значения OkHttp: dispatcher 64/5, pool 5, таймауты 10 с. Если нужны другие, передайте клиент явно.
- Один клиент на бота: `TelegramBotsLongPollingApplication.registerBot` создаёт `okHttpClientCreator.get()` один раз на `BotSession` (`TelegramBotsLongPollingApplication.java:75-79`).
- Отдельного клиента/таймаута для long polling нет: опрос и отправка могут использовать разные экземпляры, но внутри опроса это один и тот же клиент. Read timeout 100 с > timeout getUpdates 50 с, так что запас есть.

**HTTP/2.** OkHttp по умолчанию предпочитает HTTP/2; для `http://` без TLS фактически будет HTTP/1.1 (h2c не используется). Протокол в коде не переопределяется.

## D. JSON

**Суть.** Jackson 3.0.3 (`tools.jackson`), по умолчанию `JsonMapper`, десериализация через databind/reflection. Запросы используют JSON-тело (`application/json`), а не form-urlencoded. `SendMessage` сериализуется с `@JsonInclude(NON_NULL)`, только заданные поля. Лишних промежуточных моделей нет; синхронный вызов делегирует асинхронному и вызывает `.get()`.

**Подтверждение.**

- Jackson 3: `libs/TelegramBots/pom.xml:67` — `jackson.version = 3.0.3`; зависимости `tools.jackson.core:jackson-databind`.
- `JsonMapper`:
  - `OkHttpTelegramClient.java:193-200` — `jsonMapper.writeValueAsString(method)`, `content-type: application/json`.
  - `PartialBotApiMethod.java:31-32` — `protected static final JsonMapper JSON_MAPPER = new JsonMapper();`
- `SendMessage`:
  - `libs/TelegramBots/telegrambots-meta/src/main/java/org/telegram/telegrambots/meta/api/methods/send/SendMessage.java:38-47` — `@JsonInclude(JsonInclude.Include.NON_NULL)`, `PATH = "sendmessage"`.
- Десериализация ответа:
  - `PartialBotApiMethod.java:60-70` — `JSON_MAPPER.readValue(answer, responseType)` в `ApiResponse<T>`.
- Синхронный вызов:
  - `libs/TelegramBots/telegrambots-client/src/main/java/org/telegram/telegrambots/client/AbstractTelegramClient.java:52-57`:
    > `return executeAsync(method).get();`
- Нюанс кастомизации: `JsonMapper`, переданный в `BotSession`/`OkHttpTelegramClient`, используется для сериализации запроса, тогда как десериализация ответа идёт через **статический** `PartialBotApiMethod.JSON_MAPPER` (`PartialBotApiMethod.java:31-32`, `:60-70`). То есть настройки кастомного маппера не влияют на разбор ответа.

**Важно для mock:** пути методов в коде иногда в нижнем регистре: `getUpdates` → `"getupdates"` (`.../methods/updates/GetUpdates.java:33`), `SendMessage` → `"sendmessage"` (`.../SendMessage.java:47`). `deleteWebhook` — это `"deleteWebhook"` (`.../DeleteWebhook.java:27`). Mock должен либо принимать нижний регистр, либо нормализовать регистр. Совместимо ли это с реальным Telegram API, в коде не доказано; для mock это нужно поддерживать явно.

## E. Long polling и модель потоков (самое важное)

**Суть.** Опрос выполняется в отдельном однопоточном `ScheduledExecutorService` (по умолчанию non-daemon), через синхронный `OkHttp.execute()`. По умолчанию `getUpdates`: `limit=100`, `timeout=50`, `allowed_updates=[]`, `offset=last+1`. Offset сдвигается до обработки: `lastReceivedUpdate` устанавливается в максимум по пачке, затем пачка передаётся потребителю. `DefaultLongPollingUpdateConsumer` кладёт каждый update в собственный однопоточный executor (non-daemon, неограниченная `LinkedBlockingQueue`); обработчик выполняется последовательно в этом потоке. Свой `Executor` можно подключить только реализовав `LongPollingUpdateConsumer` целиком. Порядок update глобально сохраняется (один поток); разделения по чатам нет.

**Цепочка.**

1. `BotSession.start()` → `createPollerTask()`.
2. `executeDeleteWebhook()` — синхронно.
3. `executor.scheduleAtFixedRate(task, 1, 1, MICROSECONDS)`.
4. В задаче: `getUpdatesFromTelegram()` → `okHttpClient.newCall(request).execute()` (блокирующий вызов).
5. `updates.removeIf(id <= lastReceivedUpdate)`.
6. `lastReceivedUpdate.set(max(update_id))`.
7. `updatesConsumer.consume(updates)`.
8. `DefaultLongPollingUpdateConsumer.consume` → `updatesProcessorExecutor.execute(() -> consume(update))`.

**Подтверждение.**

- Поток опроса:
  - `BotSession.java:102-105` — `scheduleAtFixedRate(..., 1, 1, TimeUnit.MICROSECONDS)`.
  - `TelegramBotsLongPollingApplication.java:42-43` — executor по умолчанию `Executors::newSingleThreadScheduledExecutor` (non-daemon); имя потока по умолчанию — `pool-N-thread-1` (стандартная фабрика `ThreadPoolExecutor`).
  - `BotSession.java:144` — `okHttpClient.newCall(request).execute()`.
- Параметры getUpdates:
  - `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/util/DefaultGetUpdatesGenerator.java:14-26`:
    > `GET_UPDATES_LIMIT = 100; GET_UPDATES_TIMEOUT = 50; ... .limit(...).timeout(...).offset(lastReceivedUpdate + 1).allowedUpdates(allowedUpdates)`
  - Параметры можно изменить, передав в `registerBot` свою `Function<Integer, GetUpdates>` вместо `new DefaultGetUpdatesGenerator()` (`TelegramBotsLongPollingApplication.java:68-72`).
- Offset:
  - `BotSession.java:114-121`:
    > `lastReceivedUpdate.set(updates.parallelStream().mapToInt(Update::getUpdateId).max()...); ... updatesConsumer.consume(updates);`
- Обработчик:
  - `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/util/DefaultLongPollingUpdateConsumer.java:20-26`:
    > `private final ExecutorService updatesProcessorExecutor = Executors.newSingleThreadExecutor(); ... updatesProcessorExecutor.execute(() -> consume(update));`
- Расхождение javadoc/кода:
  - `DefaultLongPollingUpdateConsumer.java:16` — javadoc: «исполнитель — это daemon-поток».
  - `DefaultLongPollingUpdateConsumer.java:20` — в реальности `Executors.newSingleThreadExecutor()` с фабрикой потоков по умолчанию → **non-daemon**. Javadoc неверен.

**Можно ли подключить свой Executor / виртуальные потоки?** Готового сеттера нет. Нужно реализовать `LongPollingUpdateConsumer`:

```java
LongPollingUpdateConsumer consumer = new LongPollingUpdateConsumer() {
    private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();

    @Override
    public void consume(List<Update> updates) {
        for (Update u : updates) pool.submit(() -> handle(u));
    }

    @Override
    public void close() { pool.shutdown(); }
};
```

Интерфейс: `libs/TelegramBots/telegrambots-longpolling/src/main/java/org/telegram/telegrambots/longpolling/interfaces/LongPollingUpdateConsumer.java:7-12`.

**Очередь и переполнение.** `DefaultLongPollingUpdateConsumer` использует `newSingleThreadExecutor()` с неограниченной `LinkedBlockingQueue`. При 50k updates все задачи окажутся в памяти; `execute` не блокируется. После `close()` `RejectedExecutionException` игнорируется, и updates теряются (`DefaultLongPollingUpdateConsumer.java:24-28`).

**Исключение в обработчике.** Для потребителя по умолчанию: исключение возникает в рабочем потоке executor'а; пул заменяет умерший поток, и опрос продолжается. Update уже подтверждён (offset сдвинут), поэтому он теряется. Для кастомного потребителя: если `consume` бросает исключение прямо в потоке опроса, `ScheduledExecutorService` отменяет периодическую задачу и опрос останавливается — `createPollerTask` перехватывает только `TelegramApiErrorResponseException`/`TelegramApiException` (`BotSession.java:122-135`).

**Порядок.** Один рабочий поток → глобальный порядок. Логики по чатам нет.

**synchronized / pinning.** В горячем пути не найдено `synchronized`, `wait/notify` (grep по `telegrambots-longpolling`, `telegrambots-client`, `telegrambots-meta`). Есть `updates.parallelStream()` на каждую пачку — он использует общий `ForkJoinPool.commonPool` и добавляет накладные расходы, но не блокирует.

## F. Маршрутизация и обработка update

**Суть.** В основных модулях маршрутизации нет: пользователь получает `List<Update>` (или по одному в `DefaultLongPollingUpdateConsumer`) и пишет свои `if/else`/`switch`. Аннотаций, реестра команд или middleware в long polling нет. `telegrambots-extensions`/`abilities` — отдельные дополнения, для наивного бенчмарка не нужны.

**Подтверждение.**

- `LongPollingUpdateConsumer.consume(List<Update>)` — единственная точка входа (`.../interfaces/LongPollingUpdateConsumer.java:7-9`).
- `DefaultLongPollingUpdateConsumer.consume(Update)` — абстрактный метод для пользователя (`.../DefaultLongPollingUpdateConsumer.java:31`).
- В `telegrambots-longpolling` нет аннотаций/сканеров; grep по `@MessageHandler`, `CommandRegistry` в модуле пуст.

**Echo-бот из README.** В корневом `README.md` echo-бота нет — только ссылки на документацию и общая информация. Рабочая минимальная версия на основе кода:

```java
TelegramUrl url = TelegramUrl.builder().schema("http").host("localhost").port(8080).build();
OkHttpClient http = new OkHttpClient();
TelegramBotsLongPollingApplication app = new TelegramBotsLongPollingApplication(
        JsonMapper::new, () -> http);
TelegramClient client = new OkHttpTelegramClient(http, TOKEN, url);

app.registerBot(TOKEN, () -> url, new DefaultGetUpdatesGenerator(),
        new DefaultLongPollingUpdateConsumer() {
            @Override
            public void consume(Update update) {
                if (update.hasMessage() && update.getMessage().hasText()) {
                    client.execute(new SendMessage(
                            update.getMessage().getChatId().toString(),
                            update.getMessage().getText()));
                }
            }
        });
```

`Message.hasText()/getText()/getChatId()` — `.../meta/api/objects/message/Message.java:1265-1275`. `SendMessage(String chatId, String text)` — `.../send/SendMessage.java` (толерантный конструктор).

## G. Отправка сообщений (sendMessage) и async

**Суть.** Синхронный вызов: `Message execute(SendMessage) throws TelegramApiException`. Внутри это `executeAsync(...).get()`, поэтому синхронный метод тоже использует OkHttp Dispatcher, но блокирует вызывающий поток. Async: `CompletableFuture<T> executeAsync(Method)`. Async работает на OkHttp Dispatcher. Лимиты зависят от переданного клиента: по умолчанию `new OkHttpClient.Builder().build()` — 64/5; фабрика опроса — 100/100. Встроенного rate limiter/retry нет; 429 автоматически не обрабатывается.

**Подтверждение.**

- Синхронный:
  - `AbstractTelegramClient.java:52-57` — `executeAsync(method).get()`.
  - `TelegramClient.java` (meta) — `<T> T execute(BotApiMethod<T>) throws TelegramApiException`.
- Async:
  - `OkHttpTelegramClient.java:130-147` — `CompletableFuture<T> executeAsync(Method)`.
  - `OkHttpTelegramClient.java:875-880` — `client.newCall(request).enqueue(callback)`.
- Лимиты:
  - `TelegramOkHttpClientFactory.java:30-31` — 100/100 для клиента опроса.
  - `OkHttpTelegramClient.java:113-118` — клиент по умолчанию без переопределения dispatcher'а → значения OkHttp по умолчанию 64/5.
- 20k async: `Dispatcher.readyAsyncCalls` в OkHttp — неограниченная очередь; в полёте не более `maxRequests`/`maxRequestsPerHost`. 20k задач будут ждать в памяти.
- Ошибки:
  - `OkHttpFutureCallback.java:20-38` — `IOException` → `completeExceptionally`; тело ответа → `method.deserializeResponse`; ошибка API (`ok=false`) → `TelegramApiRequestException` из `deserializeResponse`.
  - Повторов/обработки 429 в клиенте нет.
  - В опросе backoff есть только для ошибок `getUpdates`: `BotSession.java:122-135`, `ExponentialBackOff` (500 мс … 60 с).

## H. Прочие факторы, влияющие на честность сравнения

**Логирование.**
- slf4j-api 2.0.12 без привязки (`pom.xml:68`); если привязку не добавить, логирование — no-op.
- `BotSession` пишет `log.debug("Getting updates")` и `log.debug("Received {} updates")` на каждой итерации (`BotSession.java:107-113`). Тела запросов/ответов не логируются.
- Логирование OkHttp не включено.

**Глобальное состояние/блокировки.**
- В горячем пути глобальных блокировок нет.
- `LongPollingSingleThreadUpdateConsumer` (устаревший) использует **статический** общий executor для всех ботов (`.../LongPollingSingleThreadUpdateConsumer.java:18-30`); в 10.4 есть `DefaultLongPollingUpdateConsumer` с executor'ом на экземпляр.
- `TelegramUrl.DEFAULT_URL` — статический неизменяемый объект, не проблема.

**Спецификация/отставание.**
- Версия 10.4.0; в коде есть комментарий о совместимости с 10.3 (`.../objects/Update.java:254`), отдельной константы версии Bot API в README нет — «не найдено».
- Пути `getupdates`/`sendmessage` в нижнем регистре — потенциальное расхождение с каноническими именами; mock нужно нормализовать. Это предположение, не проверенное на реальном API.
- `File.getFileUrl` жёстко зашит на `api.telegram.org` — скачивание файлов не проверить на mock без форка.
- Открытые issues не исследовались: трекер не клонировался, локальных данных нет.

**Риски бенчмарка.**
1. `deleteWebhook` обязателен при старте; mock должен вернуть `result=true`.
2. Потребитель по умолчанию в основной библиотеке (`DefaultLongPollingUpdateConsumer`) — одна очередь/один поток; при 50k updates очередь растёт в памяти вместо замедления опроса. Это сильно искажает «входящий всплеск» по сравнению с библиотеками с backpressure. Spring Boot starter этого не меняет и своего потребителя по умолчанию не имеет (см. раздел I).
3. `updates.parallelStream()` на каждую пачку — лишняя нагрузка на common pool.
4. Лимиты async зависят от того, какой `OkHttpClient` вы передали: 64/5 или 100/100. Для честности зафиксируйте клиент.
5. Non-daemon потоки (executor опроса и executor потребителя) не дадут JVM завершиться без `close()`.

## I. Spring Boot long-polling starter: потребитель по умолчанию и очереди

**Суть.** `telegrambots-springboot-longpolling-starter` **не** определяет и не выбирает `LongPollingUpdateConsumer` по умолчанию. Он лишь регистрирует каждый бин `SpringLongPollingBot` и передаёт `bot.getUpdatesConsumer()` в `TelegramBotsLongPollingApplication.registerBot(...)`. Поэтому поведение очереди/пула целиком зависит от реализации пользователя. Собственные тесты starter'а используют устаревший `LongPollingSingleThreadUpdateConsumer` со **статическим общим** однопоточным executor'ом; рекомендуемый `DefaultLongPollingUpdateConsumer` имеет `Executors.newSingleThreadExecutor()` **на экземпляр**. Обе очереди неограниченны — различается только их область действия.

**Цепочка.**

1. Автоконфигурация создаёт обычный объект приложения и инициализатор:
   - `TelegramBotStarterConfiguration.java:17-21` — `new TelegramBotsLongPollingApplication()` (без кастомного executor'а/клиента).
   - `TelegramBotStarterConfiguration.java:23-31` — `TelegramBotInitializer` получает все бины `SpringLongPollingBot` и необязательный `TelegramUrl`.
2. Регистрация передаёт потребителя, заданного пользователем, без изменений:
   - `TelegramBotInitializer.java:39-44`, особенно `:42` — `registerBot(botToken, () -> telegramUrl, new DefaultGetUpdatesGenerator(), longPollingBot.getUpdatesConsumer())`.
3. `registerBot` создаёт один `BotSession` на бота и вызывает `executorSupplier.get()`:
   - `TelegramBotsLongPollingApplication.java:68-84`, особенно `:78`.
   - Поставщик по умолчанию — `Executors::newSingleThreadScheduledExecutor` (`TelegramBotsLongPollingApplication.java:43`), то есть **один поток опроса на бота**, а не общий пул опроса.
4. Потребитель, возвращённый на шаге 2, получает каждую пачку (`BotSession.java:114-121`).

**Реализации потребителя.**

- `SpringLongPollingBot` — только Spring-контракт (`getBotToken`, `getUpdatesConsumer`), а не сам потребитель — `SpringLongPollingBot.java:5-8`.
- `DefaultLongPollingUpdateConsumer` (рекомендуемый): `private final ExecutorService updatesProcessorExecutor = Executors.newSingleThreadExecutor();` — **на экземпляр**, неограниченная `LinkedBlockingQueue`, фабрика потоков по умолчанию (non-daemon). `close()` вызывает `shutdown()`; отклонённые updates молча отбрасываются.
  - `DefaultLongPollingUpdateConsumer.java:19-20`, `:22-30`, `:35-38`.
  - Javadoc на `:16` утверждает, что поток daemon, но код не вызывает `setDaemon(true)`; javadoc неверен.
- `LongPollingSingleThreadUpdateConsumer` (устаревший): executor — **статическое поле** интерфейса, поэтому все экземпляры ботов делят один поток; он явно сделан daemon, а очередь снова неограниченна.
  - `LongPollingSingleThreadUpdateConsumer.java:16-29`, особенно `:18-23` (`Executors.newSingleThreadExecutor(...)`, `t.setDaemon(true)`), `:32-34`.
- Тесты starter'а используют устаревший потребитель с общим пулом: `TestTelegramBotStarterConfiguration.java:68` и `TestTelegramBotStarterWithCustomTelegramUrlConfiguration.java:80`. Другой тест возвращает голую лямбду, то есть вообще без executor'а: `TestTelegramBotStarterRegistrationHooks.java:97-99`.

**Следствие для бенчмарка.** Spring Boot-приложение, скопированное из тестов starter'а/legacy-примеров, получает один **статический** поток потребителя, общий для всех ботов, плюс неограниченную очередь. Приложение с `DefaultLongPollingUpdateConsumer` получает одну неограниченную очередь **на бота**. Сам starter не даёт ни backpressure, ни ограниченной очереди; это меняет только полностью кастомный `LongPollingUpdateConsumer` (или переопределение бина `TelegramBotsLongPollingApplication` с кастомным `executorSupplier`).

## Открытые вопросы / что проверить экспериментально

- Точные имена потоков опроса и потребителя (jstack): ожидаются `pool-N-thread-1` и `pool-N-thread-1`; проверить.
- Поведение при исключении в кастомном `LongPollingUpdateConsumer.consume`: действительно ли `ScheduledExecutorService` отменяет задачу (проверить на mock).
- Принимает ли mock `getupdates`/`sendmessage` в нижнем регистре; нужна ли регистронезависимая маршрутизация.
- Влияние `updates.parallelStream()` на 50k updates (измерить аллокации/CPU).
- Можно ли добавить префикс пути к `TelegramUrl` без форка (сейчас только scheme/host/port).
- Поведение `deleteWebhook` с пустым телом/`result=false` — регистрация падает; проверить формат ответа mock'а.
