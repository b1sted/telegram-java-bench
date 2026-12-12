# Telebof (natanimn/Telebof)

> English version: [Telebof.md](Telebof.md)

> Репозиторий: `libs/telebof`  
> Изученная версия: тег `v2.3.0`, HEAD на этом теге.  
> Для бенчмарка нужен модуль `telebof`; `telebof-spring` и `examples` — опциональны.

## A. Общая информация

**Краткое резюме.** Версия 2.3.0, MIT, Java 21 (модуль), Maven. Один артефакт `io.github.natanimn:telebof`. Зависимости: Gson 2.10.1, OkHttp **5.0.0-alpha.12**, auto-service (тянет за собой Guava), Lombok. В коде есть скрытая зависимость от Guava (`com.google.common.reflect.TypeToken`), явно не объявленная в pom.

**Свидетельства.**

- Версия:
  - `libs/telebof/telebof/pom.xml:8` — `<version>2.3.0</version>`.
  - `git describe --tags` → `v2.3.0`; `git log -1 --format=%cd` → `Tue Nov 10 13:32:22 2026 +0300`.
- Лицензия: `telebof/pom.xml:14-15` — MIT.
- JDK:
  - `telebof/pom.xml:75` — `<maven.compiler.release>21</maven.compiler.release>`.
  - Корневой `pom.xml` задаёт source/target 20, но модуль переопределяет их на 21; доверяем модулю.
- Сборка: Maven (мультимодульная: `telebof`, `telebof-spring`, `examples`).
- Maven-координаты: `io.github.natanimn:telebof:2.3.0`.
- Зависимости:
  - `telebof/pom.xml:34-41` — Gson 2.10.1, OkHttp 5.0.0-alpha.12.
  - `telebof/pom.xml:51-53` — `auto-service:1.1.1` (scope compile).
  - `telebof/pom.xml:61-63` — Lombok 1.18.42 (scope compile).
  - `telebof/src/main/java/io/github/natanimn/telebof/Util.java:4` — `import com.google.common.reflect.TypeToken;`.
  - Guava не объявлена в `telebof/pom.xml`; `auto-service` 1.1.1 транзитивно подтягивает Guava (проверено по её pom в кэше Gradle). Это хрупко: если `auto-service` исключить из classpath, компиляция/работа `Util` сломается.
- Дополнительные модули: `telebof-spring`, `examples`.

## B. Переопределение адреса API (критично)

**Краткое резюме.** Переопределение доступно: `BotClient.Builder.localBotApiUrl(String)`. Но это **не просто базовый URL** — это **format-строка**, передаваемая в `String.format(URL, token, method)`. То есть правильная форма: `"http://localhost:8080/bot%s/%s"`. В документации показано `"https://your-local-bot-api.com"` — в таком случае все методы пойдут на один и тот же URL без имени метода. Это критическая ловушка. Переопределения для файлов нет — URL жёстко задан как `api.telegram.org`. При старте вызывается `getMe`, затем `getUpdates` (сначала с `offset=-1`, потом обычный); `deleteWebhook` не вызывается.

**Правильный пример.**

```java
BotClient bot = new BotClient.Builder(TOKEN)
        .localBotApiUrl("http://localhost:8080/bot%s/%s")
        .build();
```

**Неправильный (как в документации) — все методы на один URL:**

```java
.localBotApiUrl("http://localhost:8080/bot") // sendMessage/getUpdates/getMe → один и тот же URL
```

**Свидетельства.**

- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/requests/Api.java:50-68`:
  > `if (localBotAPiUrl != null && !localBotAPiUrl.isEmpty()) this.URL = localBotAPiUrl; else this.URL = "https://api.telegram.org/bot%s" + (useTestServer ? "/test/%s" : "/%s");`
- `Api.java:152-154`:
  > `return String.format(URL, botToken, baseRequest.getMethodName());`
- `Api.java:62`:
  > `this.FILE_URL = "https://api.telegram.org/file/bot%s/%s";`
- `Api.java:241-243` — `downloadFile` использует `String.format(FILE_URL, ...)`; переопределить нельзя.
- Документация:
  - `libs/telebof/docs/advance.md:150` — `.localBotApiUrl("https://your-local-bot-api.com")`.
  - `libs/telebof/docs/advance.md:223` — раздел `localBotApiUrl(url)` без упоминания format-строки.

**Проверка формата.** Выполнена локально:

```java
String.format("http://localhost:8080/bot", "TOKEN", "sendMessage")
// → "http://localhost:8080/bot"
String.format("http://localhost:8080/bot%s/%s", "TOKEN", "sendMessage")
// → "http://localhost:8080/botTOKEN/sendMessage"
```

`String.format` игнорирует лишние аргументы, поэтому вариант из документации не работает для реального API. Для мока это можно обойти: либо использовать формат `.../bot%s/%s`, либо принять все методы на одном URL (но тогда мок не сможет различить метод).

**Локальный Bot API сервер.** Номинально да (localBotApiUrl), но с оговоркой выше; файлы — нет.

**HTTP без TLS.** Да, OkHttp принимает `http://`.

**Что отправляется при старте.**

1. `getMe` — синхронно, в `startPolling()`.
2. `getUpdates` с `offset=-1` — если `skipOldUpdates=true` (по умолчанию).
3. `getUpdates` с текущим offset — затем в цикле.

`deleteWebhook` и `setMyCommands` не вызываются.

- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/BotClient.java:1125-1132`:
  > `public void startPolling(){ this.bot = this.context.getMe().exec(); ... pollingExecutor.submit(...); }`
- `BotClient.java:1073-1087`:
  > `if (skipOldUpdates) { getUpdates.offset(-1).exec(); skipOldUpdates = false; } List<Update> updates = getUpdates.offset(this.offset).exec(); ...`
- Значение по умолчанию `skipOldUpdates=true`: `BotClient.java:240`.

**Требование к моку:** `POST /bot<token>/getMe` и `POST /bot<token>/getUpdates`. `deleteWebhook` не нужен.

## C. HTTP-клиент

**Краткое резюме.** OkHttp 5.0.0-alpha.12. Клиент создаётся один раз в `Api`, таймауты 120 с на connect/read/write, `retryOnConnectionFailure(true)`. Свой клиент подставить нельзя: `Api` создаёт его внутри своего конструктора, а `BotClient` создаёт `Api` внутри себя. Dispatcher/pool не переопределены → значения OkHttp по умолчанию 64/5, pool 5. Отдельного клиента/таймаутов для long polling нет.

**Свидетельства.**

- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/requests/Api.java:41` — `protected int TIMEOUT = 120;`.
- `Api.java:53-59`:
  > `new OkHttpClient.Builder().readTimeout(TIMEOUT, TimeUnit.SECONDS).connectTimeout(TIMEOUT, ...).writeTimeout(TIMEOUT, ...).proxy(proxy).retryOnConnectionFailure(true).build();`
- `Api.java:43` — `private final OkHttpClient client;`; создаётся один раз в конструкторе.
- `BotClient.java:190` — `Api api = new Api(botToken, useTestServer, proxy, localBotApiUrl);`.
- Кастомного клиента/сеттера нет: grep по `OkHttpClient` в `BotClient`/`Api` не даёт публичного сеттера.

**HTTP/2.** По умолчанию OkHttp; для `http://` фактически HTTP/1.1. Пул соединений не переопределён → 5 idle-соединений, keep-alive 5 минут (умолчания OkHttp).

**Таймаут long polling.** `getUpdates` по умолчанию использует `timeout(20)` (`BotClient.java:207-212`), а HTTP read timeout — 120 с, то есть есть запас. Отдельный клиент не нужен.

## D. JSON

**Краткое резюме.** Gson 2.10.1 без кастомной конфигурации. Десериализация — через рефлексию Gson. Запросы — JSON-тело (`application/json`) для обычных методов; multipart для файлов. Параметры собираются в `TreeMap`, затем `gson.toJson(map)`. Ответ парсится в `ApiResponse<T>`; `Util.parseApiResponse` строит `TypeToken` для каждого ответа. Дополнительных промежуточных моделей нет, но есть аллокации на `TreeMap`, `Gson.toJson` и `TypeToken`.

**Свидетельства.**

- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/requests/Api.java:71-89`:
  > `if (baseRequest.hasMultipart()) return buildMultipartBody(...); return buildJsonBody(...);`
- `Api.java:112-116`:
  > `return RequestBody.create(gson.toJson(request.getParameters()), MediaType.get("application/json; charset=utf-8"));`
- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/requests/AbstractBaseRequest.java:19`:
  > `protected Map<String, Object> parameters = new TreeMap<>();`
- `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/Util.java:17` — `static Gson gson = new Gson();`.
- `Util.java:64-66`:
  > `Type responseType = com.google.gson.reflect.TypeToken.getParameterized(ApiResponse.class, type).getType(); return gson.fromJson(json, responseType);`
- `SendMessage`:
  - `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/requests/send/SendMessage.java:19-21` — `super(chatId, api, "sendMessage"); add("text", text);`.
  - `SendBuilder` добавляет только явно вызванные параметры (`.../SendBuilder.java:26-90`).

**Следствие для мока:** тело `sendMessage` — JSON, поля `chat_id`, `text`; для файлов — multipart.

## E. Long polling и модель потоков (самое важное)

**Краткое резюме.** Polling — отдельный однопоточный executor (`Executors.newSingleThreadExecutor()`, non-daemon). `startPolling()` сначала синхронно вызывает `getMe` в вызывающем потоке, затем запускает цикл. `getUpdates` по умолчанию: `limit=100`, `timeout=20`, `offset=null`, `allowed_updates=null`; при `skipOldUpdates=true` первый запрос идёт с `offset=-1`. Offset сдвигается до `last_id+1` **до** обработки, затем батч передаётся в `executor`. Обработчики выполняются в `Executors.newFixedThreadPool(numThreads)` (по умолчанию 2) или в `newVirtualThreadPerTaskExecutor()` при `useVirtualThread(true)`. Свой `Executor` подставить нельзя. Порядок не гарантируется (2 потока). Очередь fixed pool — неограниченная `LinkedBlockingQueue`. При фатальной ошибке polling вызывается `System.exit(1)`.

**Цепочка.**

1. `startPolling()`:
   - `this.bot = context.getMe().exec()` — синхронно, в вызывающем потоке;
   - `pollingExecutor.submit(() -> { isConnected = true; runOnNewThread(); })`.
2. `runOnNewThread()`: `while (!stopPolling) retrieveUpdates()`.
3. `retrieveUpdates()`:
   - если `skipOldUpdates` → `getUpdates.offset(-1).exec()`;
   - `getUpdates.offset(this.offset).exec()`;
   - `setOffset(last.updateId + 1)`;
   - `processUpdates(updates)`.
4. `processUpdates`:
   - для каждого update: `getInfoFromUpdate(update)` (перебор `updateMap`), `new Filter(...)`, `executeUpdate(...)`.
5. `executeUpdate`:
   - линейный перебор `dispatcher.get(updateName)`;
   - первый обработчик, для которого `FilterExecutor.execute(filter)` вернул true;
   - `executor.execute(function)` и `return` (только первый подходящий обработчик).

**Свидетельства.**

- Polling executor:
  - `BotClient.java:188`:
    > `this.executor = useVirtualThread ? Executors.newVirtualThreadPerTaskExecutor() : Executors.newFixedThreadPool(numThreads);`
  - `BotClient.java:197` — `this.pollingExecutor = Executors.newSingleThreadExecutor();`; имя по умолчанию — `pool-N-thread-1`, non-daemon.
- Значения по умолчанию:
  - `BotClient.java:203-218` — `new BotClient(token)` → `skipOldUpdates=true`, `limit=100`, `offset=null`, `timeout=20`, `allowedUpdates=null`, `numThreads=2`, `useVirtualThread=false`.
- `getMe`:
  - `BotClient.java:1125-1132`.
- `getUpdates`:
  - `BotClient.java:1073-1087`.
- Offset:
  - `BotClient.java:1085-1086` — `setOffset(last+1); processUpdates(updates);`.
  - `BotClient.java:1136-1138` — `private synchronized void setOffset(int offset)`.
- Обработчик:
  - `BotClient.java:1001-1028` — `executeUpdate`; `executor.execute(function); return;`.
  - `BotClient.java:1023` — `executor.execute(function);`.
- Очередь:
  - `newFixedThreadPool` → `LinkedBlockingQueue` без ограничения ёмкости (по умолчанию JDK). При 50k задач очередь растёт в памяти.
- `System.exit`:
  - `BotClient.java:1090-1094`:
    > `private void shutDown(){ executor.shutdownNow(); pollingExecutor.shutdownNow(); System.exit(1); }`
  - Вызывается при `TelegramError`/`InterruptedException` (`BotClient.java:1099-1103`).

**Можно ли подставить свой Executor / виртуальные потоки?** Через builder есть только два варианта: `numThreads(int)` или `useVirtualThread(true)`. Публичного сеттера `Executor` нет. Пример:

```java
BotClient bot = new BotClient.Builder(TOKEN)
        .localBotApiUrl("http://localhost:8080/bot%s/%s")
        .useVirtualThread(true)
        .build();
```

**Очередь и переполнение.** Fixed pool — неограниченная очередь; `execute` не блокирует, при 50k обновлений очередь растёт вплоть до OOM. Executor с виртуальными потоками — один виртуальный поток на задачу, тоже без какого-либо лимита.

**Исключение в обработчике.**
- В `executeUpdate` вызов `handler.invoke` обёрнут в try/catch, но исключение переупаковывается в `RuntimeException` и пробрасывается дальше внутри задачи executor'а (`BotClient.java:1014-1020`).
- Это происходит в рабочем потоке пула, а не в потоке polling. Пул заменяет умерший поток, polling продолжается. Обновление уже подтверждено (offset сдвинут), поэтому оно теряется.
- Для `FloodError` в polling: `runOnNewThread` ловит `FloodError`, берёт `retry_after` и спит (`BotClient.java:1105-1109`). Для sendMessage такого ретрая нет.

**Порядок.** По умолчанию 2 потока → порядок между обновлениями не гарантируется, в том числе внутри одного чата. Партиционирования нет.

**synchronized / pinning.** На горячем пути:
- `setOffset` — `synchronized` на каждом батче, но только в потоке polling, короткая критическая секция (`BotClient.java:1136`).
- `stop()` — `synchronized` (`BotClient.java:1034`), не на горячем пути.
- `wait/notify` нет.
- `Thread.sleep` есть в retry/backoff, не в обработчике.

## F. Маршрутизация и обработка обновлений

**Краткое резюме.** Два подхода: лямбды с фильтрами (`onMessage(FilterExecutor, UpdateHandler)`) и аннотации (`@MessageHandler`, `@CallbackHandler`, ...). Аннотации сканируются один раз в `addHandler` через рефлексию, методы оборачиваются в `MethodHandle` и кэшируются; рефлексии на каждом обновлении нет. Внутри — `ConcurrentHashMap<Updates, List<ConcurrentHashMap<FilterExecutor, UpdateHandler>>>`; линейный перебор, первый подходящий обработчик, middleware нет. Есть встроенные фильтры (`Filter`/`FilterExecutor`).

**Свидетельства.**

- Регистрация лямбд:
  - `BotClient.java:372-380` — `onMessage(FilterExecutor, UpdateHandler<Message>)`.
  - `BotClient.java:375-379`:
    > `ConcurrentHashMap<FilterExecutor, UpdateHandler<Message>> map = new ConcurrentHashMap<>(); map.put(executor, handler); this.dispatcher.add(Updates.MESSAGE, map);`
- Аннотации:
  - `BotClient.java:914-936` — `addHandlers` сортирует по приоритету, `addHandler` сканирует `getDeclaredMethods`, `MethodHandles.privateLookupIn`, `lookup.unreflect`.
  - `BotClient.java:936` — `annotatedMethods.sort(Comparator.comparingInt(AnnotatedHandler::getOrder));`.
  - `BotClient.java:938-1000` — диспетчеризация по типу аннотации.
- Диспетчер:
  - `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/Dispatcher.java:17` — `ConcurrentMap<Updates, List<ConcurrentHashMap<FilterExecutor, UpdateHandler<T>>>>`.
  - `Dispatcher.java:23-31` — `add`.
- Выбор обработчика:
  - `BotClient.java:1001-1028` — линейный перебор, `if (filterExecutor.execute(filter)) { executor.execute(function); return; }`.
- `updateMap`:
  - `BotClient.java:128-156` — 27 записей; `getInfoFromUpdate` перебирает `ConcurrentHashMap` на каждом обновлении (`BotClient.java:1044-1051`). Это заметные накладные расходы на каждое обновление.
  - Также есть два ключа с `Update::getChatMember`: `Updates.MY_CHAT_MEMBER` и `Updates.CHAT_MEMBER` (`BotClient.java:133`, `:137`). Выбор между ними зависит от порядка итерации `ConcurrentHashMap`, поэтому обновления `chat_member` могут маршрутизироваться неверно. Для сценария «только сообщения» это неважно, но это баг маршрутизации.

**Эхо-бот из README** (`libs/telebof/README.md:47-72`) — дословно:

```java
final BotClient bot = new BotClient(TOKEN);

// Handle /start command
bot.onMessage(filter -> filter.commands("start"), (context, message) -> {
    context.sendMessage(message.getChat().getId(), "Welcome to my echo bot! 👋").exec();
});

// Echo any text message
bot.onMessage(filter -> filter.text(), (context, message) -> {
    context.sendMessage(message.getChat().getId(), "You said: " + message.getText()).exec();
});

bot.startPolling(); // Start the bot
```

Расхождение: в примере README с аннотациями импортируется `io.github.natanimn.telebof.types.Message` (`README.md:78`, `:110`), но такого класса не существует; реальный `Message` — это `io.github.natanimn.telebof.types.updates.Message`. Пример с лямбдами компилируется, пример с аннотациями — нет без исправления импорта.

## G. Отправка сообщений (sendMessage) и асинхронность

**Краткое резюме.** Синхронный вызов: `.exec()` возвращает `R` (для sendMessage — `Message`), бросает `TelegramApiException` (включая `FloodError`/`BadRequest`/`Forbidden`); `IOException` оборачивается в `RuntimeException`. Асинхронно: `.await()` (fire-and-forget) или `.await(AsyncCallback<R>)`; внутри — OkHttp `enqueue`, callback в OkHttp Dispatcher (64/5). CompletableFuture/Reactive нет. Ретраи: только синхронный `SocketTimeoutException` — до 5 попыток с паузой 1 с; 429 автоматически не ретраится. 20k async → 20k `Call` в неограниченной очереди OkHttp, 64/5 в полёте.

**Свидетельства.**

- Синхронно:
  - `AbstractBaseRequest.java:87-89`:
    > `public final R exec(){ return api.makeRequest(this); }`
  - `Api.java:222-235` — `makeRequest`: `postRequest`, если `!response.isOk()` → `throw TelegramApiException.throwIt(response)`.
- Асинхронно:
  - `AbstractBaseRequest.java:94-103` — `await()` / `await(AsyncCallback<R>)`.
  - `Api.java:194-220` — `client.newCall(request).enqueue(new Callback() { ... })`.
  - `AsyncCallback` — `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/async/AsyncCallback.java`.
- Ретраи:
  - `Api.java:170-186`:
    > `int retry = MAX_RETRY; while (retry > 0) { retry--; try (Response response = client.newCall(request).execute()) { ... break; } catch (SocketTimeoutException e) { if (retry == 0) throw new TimeoutException(...); sleep(1000); } ... }`
  - `Api.java:48` — `MAX_RETRY = 5`.
  - 429 не проверяется; тело парсится, `throwIt` → `FloodError`.
- 429:
  - `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/exceptions/TelegramApiException.java:57-70` — `"Too Many Requests" -> new FloodError(...)`.
  - `libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/exceptions/FloodError.java:8-12` — `super(420, description, parameters, "FLOOD_ERROR")`; код 420, а не 429. `retry_after` доступен через `parameters`, но автоматического ретрая нет.
- 20k async: `enqueue` → OkHttp `readyAsyncCalls` (неограниченно); в полёте не более 64/5 (dispatcher не переопределён).

## H. Прочее, что влияет на честность сравнения

**Логирование.**
- `java.util.logging`, логгер `io.github.natanimn`, обработчик по умолчанию `WARNING` (`libs/telebof/telebof/src/main/java/io/github/natanimn/telebof/log/BotLog.java:20-24`).
- Но `BotLog.info` проверяет `logger.isLoggable(INFO)`; уровень логгера по умолчанию — `INFO`, поэтому **строка `MessageFormat.format` и `logger.log` выполняются на каждом ответе**, хотя обработчик `WARNING` затем отбрасывает запись. В `Api.postRequest` это `BotLog.info("Response body: {0}", jsonString)` (`Api.java:177`). То есть на горячем пути форматируется тело каждого ответа.
- Если задать `-Dtelebof.logLevel=INFO`, тела ответов реально будут печататься.
- `BotLog.debug` — уровень `CONFIG`, отключён по умолчанию (`BotLog.java:63-66`).

**Глобальное состояние/блокировки.**
- `Util.gson` — статический Gson (`Util.java:17`).
- `BotLog` — статический логгер.
- На горячем пути `synchronized` — только `setOffset` (короткая секция) и `stop()`.
- `System.exit(1)` в `shutDown()` — при ошибке polling может убить всю JVM бенчмарка. Это важный риск.

**Спецификация/расхождения.**
- README: «Supported 10.3 BotAPI» (`README.md:18`); в коде есть более новые типы (10.4: suggested posts, gifts, rich messages и т. д.). Документация отстаёт; доверяем коду.
- `FloodError` использует код 420 вместо 429 — отклонение от Bot API (429 Too Many Requests).
- `localBotApiUrl` в документации не является format-строкой, хотя код требует `%s/%s` — расхождение документации и кода.
- `skipOldUpdates` описан в javadoc как «skip last 24 hours update», но в коде это `getUpdates.offset(-1)` (`BotClient.java:1075-1077`), то есть «забыть всё, кроме последнего обновления» по семантике Bot API, а не фильтр за 24 часа. Формулировка javadoc неточна.
- `FILE_URL` жёстко задан как `api.telegram.org` — файлы не тестируются против мока.
- `Util.parseUpdates` использует Guava `TypeToken`, но на основном пути не используется; тем не менее Guava нужна в рантайме.

**Открытые issue.** Не исследовались: трекер не клонировался, локальных данных нет.

**Риски для бенчмарка.**
1. **localBotApiUrl** — без `%s/%s` все методы идут на один URL; мок не сможет различить `getUpdates`/`sendMessage`. Это главный практический блокер.
2. `System.exit(1)` при ошибке polling — может уронить весь тестовый стенд.
3. Логирование тела каждого ответа (форматирование) даже при отключённом выводе — лишние аллокации.
4. По умолчанию 2 потока + неограниченная очередь: 50k обновлений накапливаются в памяти, обработка параллельна только по 2 потокам.
5. `updateMap` — перебор 27 записей на каждом обновлении.
6. OkHttp 5.0.0-alpha.12 — старая alpha-версия, может отличаться от 5.3.2 у pengrad по поведению/производительности.
7. `FloodError` 420/без ретрая — не соответствует ожиданию для 429.

## Открытые вопросы / что проверить экспериментально

- Подтвердить на моке: с `localBotApiUrl("http://localhost:8080/bot%s/%s")` методы идут по правильным путям; с вариантом из документации — все на один URL.
- Проверить, роняет ли `System.exit(1)` тестовый стенд при ошибке `getUpdates` (например, мок отвечает 500/невалидным JSON).
- Измерить накладные расходы `BotLog.info("Response body")` при `logger.level=INFO`, handler=WARNING (форматирование vs вывод).
- Проверить поведение `useVirtualThread(true)` с 50k обновлений: сколько виртуальных потоков, есть ли OOM.
- Проверить 429: приходит ли `FloodError` с `retry_after` и что делают sync/async (ожидается отсутствие авто-ретрая).
- Проверить, реально ли `auto-service`/Guava присутствуют в runtime classpath при сборке только `telebof` (без `auto-service`).
- Сравнить OkHttp 5.0.0-alpha.12 и 5.3.2 по таймаутам/dispatcher (у alpha могут быть другие значения по умолчанию).
