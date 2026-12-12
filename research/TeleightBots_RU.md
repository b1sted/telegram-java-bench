# Teleight Bots (Teleight/TeleightBots)

> English version: [TeleightBots.md](TeleightBots.md)

> Репозиторий: `libs/TeleightBots`  
> Изученная версия: тег `v1.3.0`, HEAD на этом теге.  
> Один артефакт `org.teleight:TeleightBots`; модуль `demo` для бенчмарка не нужен.

## A. Общая информация

**Краткое резюме.** Версия 1.3.0, тулчейн **JDK 25**, Gradle Kotlin DSL. Один артефакт. Зависимости: Jackson 3.1.3, checker-qual, slf4j-api + **slf4j-simple** (реализация привязки), Lombok compileOnly. Это библиотека с самыми высокими требованиями к JDK из всех четырёх.

**Подтверждения.**

- Версия:
  - `libs/TeleightBots/build.gradle.kts:11` — `val versionId = "1.3.0"`.
  - `git describe --tags` → `v1.3.0`; `git log -1 --format=%cd` → `Fri May 8 17:06:48 2026 +0000`.
- JDK:
  - `build.gradle.kts:25-28`:
    > `java { toolchain { languageVersion.set(JavaLanguageVersion.of(25)) } }`
  - Это значит, что и сборка, и запуск требуют JDK 25 (class-файлы нацелены на 25).
- Сборка: Gradle (`build.gradle.kts`, `settings.gradle.kts`).
- Maven-координаты: `org.teleight:TeleightBots:1.3.0`.
- Зависимости:
  - `gradle/libs.versions.toml:2` — `jackson = "3.1.3"`; `:8` — `slf4j = "2.0.17"`.
  - `build.gradle.kts:35-40` — `api(libs.bundles.jackson)`, `api(libs.bundles.checker)`, `api(libs.slf4j.api)`, `implementation(libs.slf4j.simple)`, Lombok compileOnly.
  - `libs.versions.toml:26` — бандл Jackson = `jackson-databind`.
- Дополнительный модуль: `demo`.

## B. Переопределение адреса API (критично)

**Краткое резюме.** Для методов API переопределение доступно через `LongPollingBotSettings.endpointUrl(...)`. URL = `endpointUrl + token + "/" + method`; поэтому endpoint должен включать `/bot` (по умолчанию так и есть). `http://` работает. Для скачивания файлов шаблон **неверный** относительно стандартного локального Bot API: в URL попадает лишний сегмент с токеном. При старте библиотека вызывает `getMe`, затем `getUpdates`; `deleteWebhook` она не вызывает.

**Пример.**

```java
LongPollingBotSettings settings = LongPollingBotSettings.ofBuilder()
        .endpointUrl("http://localhost:8080/bot")
        .updatesLimit(100)
        .updatesTimeout(50)
        .build();

TeleightBots.getBotManager().registerLongPolling(TOKEN, USERNAME, settings, bot -> {
    // registering listeners
});
```

**Подтверждения.**

- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/bot/settings/BotSettings.java:7-17`:
  > `String DEFAULT_BOT_API_URL = "https://api.telegram.org"; ... default String endpointUrl() { return DEFAULT_BOT_API_URL; }`
- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/bot/settings/LongPollingBotSettings.java:45-49`:
  > `.endpointUrl(DEFAULT_BOT_API_URL + "/bot").updatesLimit(50).updatesTimeout(100)`
- URL метода:
  - `libs/TeleightBots/src/main/java/org/teleight/teleightbots/updateprocessor/BotMethodExecutor.java:59-61`:
    > `final String url = settings.endpointUrl() + botToken + "/" + method.getEndpointURL();`
  - То есть `endpointUrl("http://localhost:8080/bot")` → `http://localhost:8080/bot<token>/sendMessage`.
- Файлы:
  - `libs/TeleightBots/src/main/java/org/teleight/teleightbots/files/FileDownloaderImpl.java:33-36`:
    > `final String endpoint = bot.getBotSettings().endpointUrl(); final String token = bot.getBotToken(); this.fileDownloadTemplate = endpoint + "/" + token + "/file/bot%s/%s";`
  - Со стандартным endpoint это даёт `.../bot/<token>/file/bot<token>/<path>`, а не `.../file/bot<token>/<path>`. Для локального сервера Bot API это неверный путь; без форка скачивание файлов работать не будет.
- `http://` — да, `HttpClient` и `URI.create` не требуют TLS.

**Локальный сервер Bot API.** Для методов — да (endpointUrl). Для файлов — номинально да, но на практике шаблон сломан.

**Что отправляется при старте.**

1. `getMe` — через `bot.execute(new GetMe())` в `LongPollingUpdateProcessor.start()`.
2. `getUpdates` — в цикле после `getMe`.

`deleteWebhook` и `setMyCommands` не вызываются.

- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/updateprocessor/LongPollingUpdateProcessor.java:29-40`:
  > `updateProcessorThread = new UpdateProcessorThread(); ... updateProcessorThread.start(); return bot.execute(new GetMe()).thenApply(user -> { processorLatch.countDown(); return user; });`
- `LongPollingUpdateProcessor.java:110-121` — поток поллинга ждёт на `processorLatch.await()`, затем в цикле вызывает `executeGetUpdates()`.
- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/bot/manager/BotManagerImpl.java:40-44` — `registerLongPolling` → `startProcessor`.
- `BotManagerImpl.java:69-95` — `startProcessor` вызывает `getUpdateProcessor().start().whenComplete(...)`; регистрация асинхронная, колбэк срабатывает после `getMe`.

**Требование к моку:** `POST /bot<token>/getMe` должен возвращать `{"ok":true,"result":{"id":...,"is_bot":true,"first_name":"...","username":"..."}}`. Иначе бот не пройдёт аутентификацию и завершится.

## C. HTTP-клиент

**Краткое резюме.** `java.net.http.HttpClient` (JDK), один экземпляр на `BotMethodExecutor` (то есть на бота). Таймаут соединения 75 с, таймаут запроса 75 с, запрашивается HTTP/2. Свой клиент/executor подставить нельзя. Для **каждого** вызова API создаётся новый виртуальный поток (`Thread.ofVirtual()`), внутри которого выполняется блокирующий `client.send(...)`. Отдельный клиент для long polling не нужен — используется тот же.

**Подтверждения.**

- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/updateprocessor/BotMethodExecutor.java:45-48`:
  > `private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.of(75, ChronoUnit.SECONDS)).version(HttpClient.Version.HTTP_2).build();`
- `BotMethodExecutor.java:63-75`:
  > `Thread.ofVirtual().name(bot.getBotUsername() + " Request Dispatcher").start(() -> { ... client.send(request, HttpResponse.BodyHandlers.ofString()); ... });`
- `BotMethodExecutor.java:96-99` — `HttpRequest.newBuilder(...).timeout(Duration.of(75, ChronoUnit.SECONDS))`.
- Отдельный клиент для файлов:
  - `FileDownloaderImpl.java:24-27` — `HttpClient.newBuilder().connectTimeout(Duration.of(10, ...)).version(HTTP_2).build()`.
- Своего клиента подставить нельзя: `BotMethodExecutor` создаёт его в поле, конструктор принимает только `TelegramBot`.

**HTTP/2.** Запрашивается `HTTP_2`; для `http://` на практике скорее всего будет HTTP/1.1 (h2c не гарантируется). Это предположение, всё зависит от JDK.

**Пул соединений.** Управляется внутри `java.net.http.HttpClient`; извне не настраивается. Keep-alive и максимальное число простаивающих соединений — внутренние параметры JDK, в коде они не задаются. При 20k одновременных `send` библиотека создаст 20k виртуальных потоков и попытается отправить 20k запросов; фактическая конкурентность ограничена внутренним пулом соединений JDK.

## D. JSON

**Краткое резюме.** Jackson 3.1.3 (`tools.jackson`), `JsonMapper` с кастомными модулями, `NON_NULL`, `FAIL_ON_NULL_FOR_PRIMITIVES` отключён. Запросы — это JSON-тело. Десериализация идёт через Jackson databind/рефлексию, используются record'ы. `SendMessage` — это record с примитивами, поэтому `0`/`false` для незаданных полей попадают в JSON (NON_NULL их не отфильтровывает). Промежуточных моделей нет.

**Подтверждения.**

- `libs/TeleightBots/src/main/java/org/teleight/teleightbots/api/ApiMethod.java:32-46`:
  > `@JsonInclude(JsonInclude.Include.NON_NULL) ... JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES).addModule(...).build();`
- `BotMethodExecutor.java:101-112`:
  > `final String jsonString = OBJECT_MAPPER.writeValueAsString(method); ... requestBuilder.header("Content-Type", "application/json");`
- `SendMessage`:
  - `libs/TeleightBots/src/main/java/org/teleight/teleightbots/api/methods/SendMessage.java:18-60` — record с `int messageThreadId`, `boolean disableNotification` и т. д.
  - `SendMessage.java:74-80` — builder + `getEndpointURL()` → `"sendMessage"`.
- Ответ:
  - `ApiMethod.java:116-124` — `OBJECT_MAPPER.readValue(answer, ApiResponse<R>)`.
- `TelegramBot.execute`:
  - `libs/TeleightBots/src/main/java/org/teleight/teleightbots/bot/TelegramBot.java:124-134`:
    > `responseFuture.thenCompose(responseJson -> { final R result = method.deserializeResponse(responseJson); ... return CompletableFuture.completedFuture(result); })`

**Следствие:** тело `sendMessage` — это JSON, но с лишними полями (`message_thread_id:0`, `disable_notification:false`, ...). Для мока это не проблема; для аллокаций это небольшое отличие от TelegramBots/pengrad.

## E. Long polling и модель потоков (самое важное)

**Краткое резюме.** Поллинг выполняется в отдельном `Thread` с именем `<username> Update Processor`, не-daemon. Он ждёт `getMe`, затем в цикле синхронно выполняет `getUpdates` (через `BotMethodExecutor`, то есть блокирующий `client.send` в виртуальном потоке и `.join()` в потоке поллинга). `getUpdates` по умолчанию: `limit=50`, `timeout=100`, `allowed_updates=[]`, `offset=last+1`. Offset сдвигается после планирования обработки, но до её завершения. Обработчики выполняются на **`ForkJoinPool.commonPool()`** (через `CompletableFuture.supplyAsync`), параллельно, без гарантий порядка; свой executor подставить нельзя. Если слушателей нет, обработка `UpdateReceivedEvent` может выполняться прямо в потоке поллинга. Очередь — неограниченная очередь common pool.

**Цепочка.**

1. `registerLongPolling` → `LongPollingTelegramBot.create` → `startProcessor`.
2. `UpdateProcessor.start()`:
   - создаёт `UpdateProcessorThread`, `setName(username + " Update Processor")`, `start()`;
   - запускает `bot.execute(new GetMe())`, и по завершении — `processorLatch.countDown()`.
3. Поток поллинга ждёт на latch, затем `while (!interrupted) executeGetUpdates()`.
4. `executeGetUpdates`:
   - `GetUpdates.ofBuilder().timeout(settings.updatesTimeout()).limit(settings.updatesLimit()).offset(lastReceivedUpdate + 1).allowedUpdates(settings.allowedUpdates()).build()`;
   - `bot.getBotMethodExecutor().executeMethod(getUpdates)...join()`;
   - `getUpdates.deserializeResponse(responseJson)`;
   - `handleUpdates(updates, responseJson)`.
5. `handleUpdates`:
   - фильтрует `update.updateId() >= lastReceivedUpdate`;
   - для каждого вызывает `handleNewUpdate(bot, update, responseJson)`;
   - после цикла `lastReceivedUpdate = last.updateId()`.
6. `handleNewUpdate`:
   - `eventFuture = bot.getEventManager().call(new UpdateReceivedEvent(...))`;
   - `eventFuture.thenAccept(event -> { for (EventProcessor p : processorEvents) p.processUpdate(...); })`.

**Подтверждения.**

- Поток:
  - `LongPollingUpdateProcessor.java:29-40` — создание/имя/запуск, `getMe`, latch.
  - `LongPollingUpdateProcessor.java:110-121` — `processorLatch.await()`, цикл.
- Параметры:
  - `LongPollingBotSettings.java:45-49` — `updatesLimit(50)`, `updatesTimeout(100)`, `allowedUpdates(List.of())`.
  - `LongPollingUpdateProcessor.java:48-53` — `.timeout(...).limit(...).offset(lastReceivedUpdate + 1).allowedUpdates(...)`.
  - `GetUpdates.java:18-29` — record `offset`, `limit`, `timeout`, `allowedUpdates`.
  - `GetUpdates.java:42-46` — значения builder'а по умолчанию: `limit = DEFAULT.updatesTimeout()` (100), `timeout = 100`; но при поллинге явно вызывается `.limit(settings.updatesLimit())`, поэтому фактический limit = 50.
- Offset:
  - `LongPollingUpdateProcessor.java:81-106` — фильтрация, `handleNewUpdate`, затем `lastReceivedUpdate = updates[last].updateId()`.
  - `handleNewUpdate` только планирует обработку (`UpdateProcessor.java:34-44`), поэтому offset сдвигается до завершения пользовательских обработчиков.
- Обработчик:
  - `libs/TeleightBots/src/main/java/org/teleight/teleightbots/event/EventManagerImpl.java:30-45`:
    > `Queue<EventListener<? extends Event>> eventListeners = listeners.get(event.getClass()); ... return CompletableFuture.supplyAsync(() -> { ... }, ForkJoinPool.commonPool());`
  - Если слушателей нет — `return CompletableFuture.completedFuture(event)` (`EventManagerImpl.java:33-34`), и `thenAccept` выполнится в вызывающем (поллинг) потоке.
- `UpdateProcessor.java:25-44` — список `processorEvents` (callback, channel post, inline, message, chat member) и `thenAccept`.

**Можно ли подставить свой Executor / виртуальные потоки?** Нет. `ForkJoinPool.commonPool()` жёстко зашит в `EventManagerImpl.call`. Можно только:
- глобально влиять на common pool через `-Djava.util.concurrent.ForkJoinPool.common.parallelism=N` (не для отдельного бота);
- форкнуть библиотеку;
- не использовать слой событий, а обрабатывать `UpdateReceivedEvent` своим слушателем и вручную переотправлять в свой executor (но сам слушатель всё равно вызывается в common pool).

**Очередь и переполнение.** Внешняя очередь `ForkJoinPool.commonPool` неограниченная. При 50k апдейтов все задачи могут оказаться в памяти. При 20k sendMessage — 20k виртуальных потоков, тоже без каких-либо ограничений.

**Исключение в обработчике.**
- `EventManagerImpl.call` → `supplyAsync`; если слушатель бросает исключение, future завершается исключительно, `thenAccept` не выполняется, и `processorEvents` для этого апдейта не запускаются. `handleNewUpdate` возвращает future, но `handleUpdates` его не сохраняет (`LongPollingUpdateProcessor.java:99-101`), поэтому исключение никто не наблюдает — оно теряется.
- Для команд: `CommandManagerImpl.execute` перехватывает `Throwable` и вызывает `TeleightBots.getExceptionManager().handleException(t)` (`CommandManagerImpl.java:54-62`); по умолчанию `ExceptionManager` печатает стектрейс (`ExceptionManager.java:20-22`).

**Порядок.** Гарантий нет: common pool + несколько потоков. Порядок внутри одного чата также не гарантируется. Партиционирования нет.

**synchronized / pinning.** На горячем пути `synchronized`/`wait/notify` не найдено. `CountDownLatch.await()` находится в потоке поллинга, а не в обработчике. `CommandManagerImpl.registerCommand` объявлен `synchronized`, но только при старте (`CommandManagerImpl.java:24`). `ConversationContext.waitForUpdate` может блокироваться, но это отдельный сценарий, не наш.

## F. Маршрутизация и обработка апдейтов

**Краткое резюме.** Маршрутизация идёт по классу события (`EventListener`), команды — через `CommandManager` (HashMap), плюс conversations/меню. Аннотаций нет. События хранятся в `ConcurrentHashMap<Class<? extends Event>, Queue<EventListener<?>>>`; поиск идёт по точному классу события, без рефлексии на каждом апдейте. Встроенные `EventProcessor`'ы (message, callback, inline, channel post, chat member) включены всегда. Middleware нет.

**Подтверждения.**

- `EventManagerImpl.java:14-45` — `ConcurrentHashMap` слушателей, `listeners.get(event.getClass())`, `supplyAsync`.
- `CommandManagerImpl.java:19-51` — `HashMap<String, Command>`, `getCommand` → `commandMap.get(name.toLowerCase())`.
- `CommandManagerImpl.java:54-62` — `execute` создаёт `CommandParser` при каждом вызове, разбирает и выполняет.
- `MessageEventProcessor.java:12-30` — для сообщений: если текст начинается с `/`, вызывается `bot.getCommandManager().execute(...)`; затем `bot.getEventManager().call(new UserMessageReceivedEvent(...))`.
- `UpdateProcessor.java:25-31` — фиксированный массив `processorEvents`.

**Echo-бот из README.** В `README.md` echo-бота нет — только быстрый старт с зависимостью и ссылка на demo. В модуле `demo` есть `MainDemo`, но это не echo. Рабочая минимальная версия на основе кода:

```java
LongPollingBotSettings settings = LongPollingBotSettings.ofBuilder()
        .endpointUrl("http://localhost:8080/bot")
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

`UpdateReceivedEvent` — это record с `bot()`, `update()`, `json()` (`.../event/bot/UpdateReceivedEvent.java:8-12`). `Message.chatId()` — `.../api/objects/Message.java:449-451`.

## G. Отправка сообщений (sendMessage) и асинхронность

**Краткое резюме.** Синхронного API нет: всё идёт через `CompletableFuture<R> execute(ApiMethod<R>)`. Каждый вызов создаёт новый виртуальный поток и выполняет блокирующий `HttpClient.send`; нет ограничения на число одновременных запросов, нет rate limiter'а и нет ретраев. 429 → `RateLimitException` без `retry_after` и без повтора. 20k `execute` подряд = 20k виртуальных потоков + 20k HTTP-запросов, которые все пытаются уйти одновременно.

**Подтверждения.**

- `TelegramBot.java:124-134`:
  > `default <R extends Serializable> @NotNull CompletableFuture<R> execute(@NotNull ApiMethod<R> method) { ... }`
- `BotMethodExecutor.java:63-89`:
  > `Thread.ofVirtual()...start(() -> { ... client.send(...); ... if (statusCode == 429) { requestFuture.completeExceptionally(new RateLimitException()); return; } requestFuture.complete(responseBody); ... });`
- `RateLimitException`:
  - `.../exception/exceptions/RateLimitException.java:3-8` — пустой конструктор, без `retry_after`.
- `ResponseParameters` содержит `retry_after` (`.../api/objects/ResponseParameters.java:10-11`), но `RateLimitException` его не использует.
- Ретраев нет: поиск по `retry`, `retryAfter`, `retry_after` в `src/main` даёт только `ResponseParameters` и проверку 429.
- `sendMessage`:
  - `SendMessage.java:74-80` — `SendMessage.ofBuilder(chatId, text).build()`, `getEndpointURL()` → `"sendMessage"`.
- Ошибки API (не 429): тело ответа разбирается в `ApiResponse`; если `ok=false`, `deserializeResponse` бросает `TelegramRequestException`, и future завершается исключительно (`TelegramBot.execute`).
- `silentlyThrowMethodExecution` по умолчанию `true` (`LongPollingBotSettings.java:48`): при ошибке future всё равно завершается с ошибкой, но `ExceptionManager` не вызывается.

**20k async.** Счётчика/семафора нет. Каждый вызов — новый виртуальный поток. Фактическая конкурентность ограничена `HttpClient` и ОС; очередь задач находится внутри `HttpClient`/планировщика. Память растёт пропорционально числу вызовов.

## H. Прочее, что влияет на честность сравнения

**Логирование.**
- `slf4j-simple` подключён как `implementation` (`build.gradle.kts:40`), то есть библиотека приносит свою привязку. В приложении это может конфликтовать с logback/log4j.
- `BotManagerImpl` логирует аутентификацию на уровне INFO (`BotManagerImpl.java:70-95`).
- `BotMethodExecutor` не логирует тела запросов/ответов.
- `ExceptionManager` по умолчанию использует `Throwable::printStackTrace` (`ExceptionManager.java:20-22`).

**Глобальное состояние/блокировки.**
- `BotManagerImpl.created` — статический флаг-синглтон (`BotManagerImpl.java:26-37`); второй `BotManager` создать нельзя.
- `ApiMethod.OBJECT_MAPPER` — статический общий `JsonMapper` (потокобезопасный).
- `ForkJoinPool.commonPool()` — глобальный общий пул, разделяемый с parallel streams и другими библиотеками. Это сильно влияет на измерения.
- На горячем пути нет `synchronized`/`wait`.

**Спецификация/расхождения.**
- README заявляет Bot API 10.0 (`README.md:5`), но в коде есть более новые методы/типы (`SendChecklist`, `SuggestedPostParameters`, `GetManagedBotToken`, `BatchDeleteMessages` и т. д.). Документация отстаёт от кода; доверяйте коду.
- `getUpdates` не делает backoff при ошибке (включая 429): `executeGetUpdates` перехватывает исключение, логирует его и сразу возвращается; внешний `while` немедленно повторяет запрос. Это может дать горячий цикл и поток запросов к моку/Telegram.
- Шаблон URL для файлов содержит лишний сегмент с токеном (`FileDownloaderImpl.java:36`) — отклонение от стандартного Bot API.
- 429 не передаёт `retry_after` в исключении — пользователь не может корректно выждать паузу без ручного разбора тела.

**Открытые issue.** Не исследовались: трекер не клонировался, локальных данных нет.

**Риски для бенчмарка.**
1. **JDK 25** — если тестовый стенд на JDK 21, библиотека не запустится. Это может исключить её из сравнения.
2. Обработчики на `ForkJoinPool.commonPool` — результаты зависят от числа CPU и от других пользователей common pool; изоляции нет.
3. Нет backpressure: 50k апдейтов и 20k sendMessage попадают в неограниченные очереди/виртуальные потоки.
4. Горячий цикл при 429: с моком, отвечающим 429, библиотека будет молотить сервер без пауз.
5. `getMe` при старте — мок должен его поддерживать, иначе бот не зарегистрируется.

## Открытые вопросы / что проверить экспериментально

- Точное имя и daemon-статус потока поллинга (`<username> Update Processor`) и имена виртуальных потоков (`<username> Request Dispatcher`) — снять jstack/thread dump.
- Сколько одновременных HTTP-запросов `java.net.http.HttpClient` реально выдерживает при 20k виртуальных потоков; нет ли OOM/too many open files.
- Поведение `ForkJoinPool.commonPool` при 50k задач и блокирующих обработчиках: starvation, размер очереди.
- Воспроизвести 429: убедиться, что библиотека не спит и не делает ретраев, а сразу завершает future с `RateLimitException`.
- Подтвердить, что `FileDownloaderImpl` действительно строит неверный URL для локального сервера Bot API (сравнить с ожидаемым `/file/bot<token>/<path>`).
- Убедиться, что `getMe` — единственный стартовый запрос (помимо `getUpdates`) при `extensionsEnabled=false`.
