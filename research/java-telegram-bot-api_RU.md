# Java API (pengrad/java-telegram-bot-api)

> English version: [java-telegram-bot-api.md](java-telegram-bot-api.md)

> Репозиторий: `libs/java-telegram-bot-api`  
> Изученная версия: тег `10.4.0`, HEAD на теге.  
> Единственный артефакт `com.github.pengrad:java-telegram-bot-api`; модуль `sample` для бенчмарка не нужен.

## A. Общая информация

**Итог.** Версия 10.4.0, Apache 2.0, source/target Java 8, Gradle. Единственный артефакт, содержащий и клиент, и long polling. Зависимости: Gson 2.14.0, OkHttp 5.3.2 (+ logging-interceptor), Kotlin stdlib 2.3.21.

**Подтверждение.**

- Версия/тег:
  - `libs/java-telegram-bot-api/pom.xml:11` — `<version>10.4.0</version>`
  - `libs/java-telegram-bot-api/gradle.properties` — `VERSION_NAME=10.4.0`
  - `git describe --tags` → `10.4.0`; `git log -1 --format=%cd` → `Sat Nov 21 13:54:56 2026 +0700`.
- Лицензия: `libs/java-telegram-bot-api/pom.xml:18` — Apache 2.0.
- JDK:
  - `libs/java-telegram-bot-api/library/build.gradle:7-8` — `sourceCompatibility = 1.8`, `targetCompatibility = 1.8`.
  - `library/build.gradle:12` — Kotlin `jvmTarget = JVM_1_8`.
- Сборка: Gradle (`library/build.gradle`, `settings.gradle`); также есть сгенерированный `pom.xml`.
- Maven-координаты: `com.github.pengrad:java-telegram-bot-api:10.4.0`.
- Зависимости:
  - `library/build.gradle:17-19` — `gson:2.14.0`, `okhttp:5.3.2`, `logging-interceptor:5.3.2`.
  - `library/build.gradle:20` — `kotlin-stdlib-jdk8`.
  - `pom.xml` — Kotlin stdlib 2.3.21.
- Ненужный модуль: `sample` (пример).

## B. Переопределение адреса API (критично)

**Итог.** Переопределения есть и для методов, и для файлов: `Builder.apiUrl(...)` и `Builder.fileApiUrl(...)`. URL метода = `apiUrl + token + "/" + method`; URL файла = `fileApiUrl + token + "/" + path`. TLS не требуется, `http://` работает. При старте сама библиотека не вызывает ни `getMe`, ни `deleteWebhook`; первый запрос — `getUpdates` после `setUpdatesListener`.

**Пример.**

```java
TelegramBot bot = new TelegramBot.Builder(TOKEN)
        .apiUrl("http://localhost:8080/bot")
        .fileApiUrl("http://localhost:8080/file/bot")
        .build();
```

`apiUrl` не должен заканчиваться на `/`: код добавляет `token + "/"`.

**Подтверждение.**

- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/TelegramBot.java:104`:
  > `static final String API_URL = "https://api.telegram.org/bot";`
- `TelegramBot.java:135-143` — `apiUrl(String)`, `fileApiUrl(String)`.
- `TelegramBot.java:165-171` — при `apiUrl != null` создаётся `TelegramBotClient(client, gson(), baseUrl)`.
- `TelegramBot.java:194-196`:
  > `return apiUrl + botToken + (useTestServer ? "/test/" : "/");`
- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/impl/TelegramBotClient.java:98-102`:
  > `.url(baseUrl + request.getMethod()).post(createRequestBody(request))`
- Файлы:
  - `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/impl/FileApi.java:12-21`:
    > `FILE_API = "https://api.telegram.org/file/bot"; ... this.apiUrl = apiUrl + token + "/";`
  - `TelegramBot.java:140-143` — `fileApiUrl` создаёт `new FileApi(fileApiUrl, botToken)`.

**Локальный сервер Bot API.** Да, через `apiUrl`/`fileApiUrl`; отдельного флага нет. `useTestServer` добавляет `/test/` после токена.

**HTTP без TLS.** Да, OkHttp принимает `http://`.

**Что отправляется при старте.** Конструктор `TelegramBot` ничего не вызывает. `setUpdatesListener(listener)` вызывает `setUpdatesListener(listener, new GetUpdates())`, затем `SleepUpdatesHandler.start(...)` → сразу `getUpdates`. `getMe`/`deleteWebhook`/`setMyCommands` не вызываются.

- `TelegramBot.java:77-91` — `setUpdatesListener`.
- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/impl/SleepUpdatesHandler.java:34-40`:
  > `public void start(...) { ... getUpdates(request); }`

**Требование к моку:** поддерживать `getUpdates`; `deleteWebhook` не нужен. Если в настоящем Telegram был установлен webhook, `getUpdates` вернёт ошибку — это ограничение Bot API, а не библиотеки.

## C. HTTP-клиент

**Итог.** OkHttp 5.3.2. Кастомный клиент можно передать через `Builder.okHttpClient(...)`. По умолчанию — 75 с на connect/write/read, диспетчер OkHttp 64/5, пул 5. Клиент создаётся один раз; для long polling с большим `timeout` библиотека может один раз построить производный клиент с увеличенным read timeout и закешировать его.

**Подтверждение.**

- Версия: `library/build.gradle:18` — `okhttp:5.3.2`.
- Кастомный клиент:
  - `TelegramBot.java:130-133` — `Builder.okHttpClient(OkHttpClient client)`.
- Клиент по умолчанию:
  - `TelegramBot.java:178-183`:
    > `.connectTimeout(75, TimeUnit.SECONDS).writeTimeout(75, TimeUnit.SECONDS).readTimeout(75, TimeUnit.SECONDS)`
  - Диспетчер/пул не переопределяются → значения OkHttp по умолчанию 64/5 и пул из 5 idle-соединений с keep-alive 5 минут.
- Клиент создаётся один раз в `Builder` (`TelegramBot.java:119`) и переиспользуется.
- `getOkHttpClient`:
  - `TelegramBotClient.java:88-96`:
    > `if (client.readTimeoutMillis() == 0 || client.readTimeoutMillis() > timeoutMillis) return client; ... clientWithTimeout = client.newBuilder().readTimeout(timeoutMillis + 1000, ...).build();`
  - Это не «новый клиент на каждый запрос»: производный клиент кешируется в поле `clientWithTimeout`.
- HTTP/2: по умолчанию в OkHttp; для `http://` фактически HTTP/1.1.

**Важно для async:** long polling и отправка используют один и тот же `OkHttpClient`, а значит и один и тот же Dispatcher. При значениях по умолчанию 64/5 долгий `getUpdates` занимает один из 5 слотов на хост; параллельные вызовы sendMessage конкурируют за оставшиеся.

## D. JSON

**Итог.** Gson 2.14.0 с `FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES` и набором адаптеров. Десериализация использует рефлексию Gson. Запросы `sendMessage` — **form-urlencoded** (`FormBody`), не JSON; файлы — multipart. Вложенные объекты сериализуются в JSON-строку внутри поля формы. Лишних промежуточных моделей нет.

**Подтверждение.**

- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/utility/BotUtils.java:40-57`:
  > `new GsonBuilder().registerTypeAdapter(...).setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES).create();`
- `TelegramBotClient.java:105-140`:
  > `if (request.isMultipart()) { MultipartBody... } else { FormBody.Builder builder = new FormBody.Builder(); ... }`
- `TelegramBotClient.java:142-148` — `toParamValue`: примитивы/enum/java.lang → `String.valueOf`; всё остальное → `gson.toJson(obj)`.
- `SendMessage` — Kotlin-класс с делегатами параметров:
  - `library/src/main/java/com/pengrad/telegrambot/request/SendMessage.kt:48` — `val text: String by requestParameter(text)`.
  - `library/src/main/java/com/pengrad/telegrambot/utility/kotlin/RequestParameterDelegate.kt:47-53` — при установке параметра вызывается `thisRef.addParameter(...)`.
- Ответ: `TelegramBotClient.java:77-78` — `gson.fromJson(response.body().string(), request.getResponseType())`.

**Последствие для мока:** тело `sendMessage` — `application/x-www-form-urlencoded`, поля `chat_id`, `text`. Не JSON.

## E. Long polling и модель потоков (самое важное)

**Итог.** Библиотека не создаёт собственный поток для polling. `setUpdatesListener` отправляет `getUpdates` асинхронно через OkHttp; callback и пользовательский `listener.process(updates)` выполняются в потоке диспетчера OkHttp. Следующий `getUpdates` планируется только после возврата из `process`. Поэтому по умолчанию обработка синхронная и создаёт backpressure: пока обработчик спит, polling стоит. Пула нет; для параллельности нужно самому отправлять апдейты в executor. Порядок апдейтов сохраняется, если обработчик синхронный. Если `process` бросает исключение, следующий `getUpdates` не планируется — polling останавливается.

**Цепочка.**

1. `setUpdatesListener` → `SleepUpdatesHandler.start` → `getUpdates(request)`.
2. `bot.execute(request, callback)` → `TelegramBotClient.send` → `call.enqueue(...)`.
3. Диспетчер OkHttp вызывает `onResponse`.
4. `listener.process(updates)` — **в потоке диспетчера**.
5. Если слушатель вернул `CONFIRMED_UPDATES_ALL` → `offset = lastUpdateId + 1`; если `CONFIRMED_UPDATES_NONE` → offset не меняется; иначе `offset = returned + 1`.
6. `getUpdates(request)` ставится в очередь снова.

**Подтверждение.**

- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/impl/SleepUpdatesHandler.java:34-40` — запуск.
- `SleepUpdatesHandler.java:56-89`:
  > `int lastConfirmedUpdate = listener.process(updates); ... request = request.offset(offset); ... getUpdates(request);`
- `listener.process` выполняется в потоке диспетчера OkHttp (callback `onResponse`), имя по умолчанию — `OkHttp Dispatcher`; статус демона зависит от версии OkHttp.
- `TelegramBotClient.java:41-71` — `call.enqueue(new okhttp3.Callback() { onResponse(...) { ... callback.onResponse(request, result); } ... })`.
- `libs/java-telegram-bot-api/library/src/main/java/com/pengrad/telegrambot/UpdatesListener.java:11-26`:
  > `int CONFIRMED_UPDATES_ALL = -1; int CONFIRMED_UPDATES_NONE = -2; ... int process(List<Update> updates);`
- Параметры по умолчанию:
  - `library/src/main/java/com/pengrad/telegrambot/request/GetUpdates.java:11-12` — `timeout = 0`, `limit = 100`.
  - `offset`/`allowed_updates` не задаются, пока пользователь не вызовет методы.
  - `SleepUpdatesHandler` по умолчанию спит 100 мс: `TelegramBot.java:121` — `new SleepUpdatesHandler(100)`.
- Offset:
  - `SleepUpdatesHandler.java:80-88` — offset вычисляется **после** возврата из `listener.process`.
  - Это даёт at-least-once: можно вернуть `CONFIRMED_UPDATES_NONE` и получить тот же батч снова; можно вернуть меньший id.
- Исключение в обработчике:
  - `listener.process(updates)` не обёрнут в try/catch (`SleepUpdatesHandler.java:80`).
  - Следующий `getUpdates(request)` находится после `process` (`SleepUpdatesHandler.java:88`), поэтому при исключении он не будет запланирован. Polling останавливается. Что именно OkHttp делает с исключением в callback (логирует/убивает поток) — деталь OkHttp; то, что следующий запрос отсутствует, следует из кода библиотеки.

**Пул/параллельность.** Пула нет. Чтобы обрабатывать параллельно, пользователь сам создаёт executor:

```java
ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
bot.setUpdatesListener(updates -> {
    for (Update u : updates) pool.submit(() -> handle(u));
    return UpdatesListener.CONFIRMED_UPDATES_ALL;
});
```

Но тогда offset подтверждает весь батч сразу, до завершения задач; при падении JVM апдейты теряются.

**Очередь.** Внутренней очереди между получением и обработкой нет. Backpressure — через синхронный `process`. Очередь есть только в OkHttp для асинхронных запросов (`readyAsyncCalls`, неограниченная).

**Порядок.** Список обрабатывается в порядке получения; при синхронном обработчике порядок сохраняется. Разбиения по чатам нет.

**synchronized / pinning.** В горячем пути не найдено `synchronized`, `wait/notify`.

## F. Маршрутизация и обработка апдейтов

**Итог.** Маршрутизации нет: `UpdatesListener.process(List<Update>)` — это ручной `if/else`/`switch`. Аннотаций, реестра команд или middleware нет. В README есть почти работающий пример, но переменная `update` в нём не определена; ниже — рабочая версия.

**Подтверждение.**

- `UpdatesListener.java:25` — единственный метод `int process(List<Update> updates)`.
- В `library/src/main` нет аннотаций/сканеров обработчиков; grep по `@MessageHandler`, `CommandRegistry` пуст.

**Пример из README** (`libs/java-telegram-bot-api/README.md:33-48`):

```java
bot.setUpdatesListener(updates -> {
    // ... process updates
    // return id of last processed update or confirm them all
    return UpdatesListener.CONFIRMED_UPDATES_ALL;
}, e -> { ... });
```

Он неполный: `update` не объявлена в блоке отправки. Рабочая версия:

```java
TelegramBot bot = new TelegramBot.Builder(TOKEN)
        .apiUrl("http://localhost:8080/bot")
        .build();

bot.setUpdatesListener(updates -> {
    for (Update update : updates) {
        if (update.message() != null && update.message().text() != null) {
            bot.execute(new SendMessage(
                    update.message().chat().id(),
                    update.message().text()));
        }
    }
    return UpdatesListener.CONFIRMED_UPDATES_ALL;
});
```

## G. Отправка сообщений (sendMessage) и async

**Итог.** Синхронный вызов: `SendResponse execute(SendMessage)`. Он не бросает checked-исключение при ошибке API: ответ приходит с `ok=false`, и это нужно проверять. `IOException` оборачивается в `RuntimeException`. Async — это callback API `Cancellable execute(T, Callback<T,R>)`, выполняющийся в диспетчере OkHttp (64/5 по умолчанию). CompletableFuture/Reactive нет. Ретраев и обработки 429 нет.

**Подтверждение.**

- Синхронный:
  - `TelegramBot.java:51-55`:
    > `public <T extends BaseRequest<T,R>, R extends BaseResponse> R execute(...) { ... return api.send(request); }`
  - `TelegramBotClient.java:74-80`:
    > `try { ... execute(); return gson.fromJson(...); } catch (IOException e) { throw new RuntimeException(e); }`
  - `SendResponse` (`library/src/main/java/com/pengrad/telegrambot/response/SendResponse.java`) — `message()` + унаследованные `isOk()/errorCode()/description()`.
- Асинхронный:
  - `TelegramBot.java:57-60` — `Cancellable execute(T request, Callback<T,R> callback)`.
  - `TelegramBotClient.java:41-71` — `call.enqueue(...)`; `return call::cancel`.
  - `Callback` (`library/src/main/java/com/pengrad/telegrambot/Callback.java`) — `onResponse`, `onFailure(IOException)`.
- Лимиты:
  - Диспетчер не переопределён → значения OkHttp по умолчанию 64/5.
- 20k async: 20k объектов `Call` в `readyAsyncCalls` (неограниченно); 64/5 одновременно. Память растёт.
- Ошибки:
  - 429/5xx: ответ парсится в `BaseResponse`; `ok=false`, ретрая нет.
  - `ExceptionHandler` используется только для ошибок `getUpdates` (`SleepUpdatesHandler.java:59-70`), не для sendMessage.
  - Таймауты: `IOException` → `onFailure` (async) или `RuntimeException` (sync).

## H. Прочие факторы, влияющие на справедливость сравнения

**Логирование.**
- По умолчанию HTTP-логирования нет.
- `Builder.debug()` включает `HttpLoggingInterceptor.Level.BODY` — логирует тела всех запросов/ответов; для бенчмарка это нужно отключить.
  - `TelegramBot.java:125-128`, `185-187`.
- `SleepUpdatesHandler` использует `java.util.logging` для ошибок polling (`SleepUpdatesHandler.java:66-70`).

**Глобальное состояние/блокировки.**
- `BotUtils.GSON` — статический потокобезопасный Gson (`BotUtils.java:40`).
- В горячем пути нет `synchronized`/`wait`.

**Спецификация/отставание.**
- README: «Полная поддержка всех методов Bot API 10.4» (`README.md:7`).
- Form-urlencoded запросы — валидный формат Bot API, не расхождение.
- `GetUpdates.timeout` по умолчанию 0 (short polling); это не баг, но для сценария 1 `timeout` нужно задать явно.
- `fileApiUrl` позволяет мок-серверу отдавать файлы.
- Открытые issue не исследовались: трекер не клонировался, локальных данных нет.

**Риски бенчмарка.**
1. Обработчик выполняется в потоке диспетчера OkHttp; `Thread.sleep(50)` блокирует поток диспетчера и останавливает polling. Это не «пул на 2–5 тысяч», а строго последовательная обработка, если не добавить свой executor.
2. `getUpdates` по умолчанию — short polling (`timeout=0`) + sleep 100 мс; для сценария 1 нужно `new GetUpdates().timeout(...).limit(...)`.
3. Асинхронная отправка и long polling делят один Dispatcher (64/5), что может ограничивать параллельные вызовы sendMessage.
4. Исключение в `process` останавливает polling; для надёжности нужен try/catch вокруг всего тела.
5. `debug()` с BODY — отдельный огромный overhead.

## Открытые вопросы / что проверить экспериментально

- Имя потока, в котором выполняется `listener.process` (ожидается `OkHttp Dispatcher`); снять jstack.
- Что OkHttp делает с RuntimeException из `onResponse`: проглатывает, логирует, убивает поток — проверить на моке.
- Влияние общего Dispatcher (64/5) на смесь long polling + 20k sendMessage.
- Нужен ли `timeout` в `GetUpdates` для сценария 1; сравнить short polling + sleep 100 мс и long polling.
- Поведение `apiUrl` с завершающим слешем и без; зафиксировать формат в harness.
