# Smoke: экспериментальная проверка «открытых вопросов»

> English version: [RESULTS.md](RESULTS.md)

Бенч собран в `smoke/` (Gradle, Groovy DSL, JDK 21). Проверялись три библиотеки:
TelegramBots 10.4.0, pengrad/java-telegram-bot-api 10.4.0, Telebof 2.3.0.
Teleight исключён согласно ограничениям задачи.

Все сырые артефакты лежат в `smoke/results/<case>/`:

- `stub.log` — лог stub-сервера (метод, регистр пути, Content-Type, время,
  имя серверного потока, удалённый порт/соединение, версия HTTP, тело);
- `app.log` — stdout+stderr приложения (включая `jdk.tracePinnedThreads`);
- `dump-1.txt`, `dump-2.txt`, `dump-3.txt` — три снимка `jcmd <pid> Thread.print`
  для сценария `handler200`;
- `meta.txt` — команда, код выхода, длительность.

Примечание: сырые логи по кейсам не хранятся в git; их можно перегенерировать
с помощью `./run-all.sh`.

Воспроизведение:

```bash
cd smoke
./run-all.sh          # build + all scenarios
# or, if installDist is already built:
SKIP_BUILD=1 ./run-all.sh
```

## Бенч и важные оговорки

- Stub — это `com.sun.net.httpserver.HttpServer` на `http://localhost:8080`,
  HTTP/1.1, без TLS. Пути регистронезависимы: `/bot<token>/<method>`.
  Принимает JSON и `application/x-www-form-urlencoded`.
- `getMe` возвращает **User object**, а не `true`. Это осознанное отклонение
  от буквального контракта из задачи: с `{"ok":true,"result":true}` Telebof
  падает в `Gson` (`Expected BEGIN_OBJECT but was BOOLEAN`), потому что
  `startPolling()` делает `getMe().exec()`, а затем `bot.getUsername()`.
  Эксперимент с `result:true` сохранён в
  `results/startup-telebof-getme-bool/`. `deleteWebhook` возвращает `true`,
  как и требуется.
- «Пустой» ответ long-poll удерживается до `timeout` секунд, но бенч
  задаёт ограничение `--hold-max-seconds=2`, чтобы прогоны не длились минутами.
  Это не влияет на порядок запросов, семантику offset или конкурентность;
  для TelegramBots реальный `timeout=50`, тогда как для pengrad/Telebof харнесс
  задаёт `timeout=2`.
- В сценариях `handler200` и `exception5` offset продвигается библиотекой
  **до** вызова обработчика. Поэтому «потеря» обновления при исключении —
  следствие подтверждения батча, а не ошибка stub.
- `async2000` запускался без polling, чтобы изолировать асинхронную отправку.
  В реальном боте polling и send делят диспетчер (это отдельно видно
  в `handler200-pengrad-default`: одно TCP-соединение на всё).
- Все измерения — localhost, один клиент, без TLS. HTTP/2 не согласуется;
  везде фактически HTTP/1.1.
- Пример строки лога stub (показаны метод, регистр, Content-Type, время,
  серверный поток, соединение и версия HTTP):

```text
REQ ts=1796328976898 thread=stub-worker-1 http=POST
    rawPath=/bot123456:TESTTOKEN/getupdates ... method=getupdates ... case=lower
    ct=application/json; charset=utf-8 remotePort=60986 connReqNo=2 active=1
    proto=HTTP/1.1 body={"allowed_updates":[],"limit":100,...}
```


---

## 1. Подключение к stub и стартовые запросы

### Ожидалось по исследованию

| Библиотека | Ожидаемый порядок |
|---|---|
| TelegramBots | `deleteWebhook` → `getUpdates` (пути в нижнем регистре), без `getMe` |
| pengrad | только `getUpdates`, тело form-urlencoded |
| Telebof | `getMe` → `getUpdates` (с `skipOldUpdates=true`, первый `offset=-1`) |

### Наблюдалось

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
`getMe` → `getUpdates` без `offset=-1` → затем обычный цикл.

### Расхождение

Нет. Порядок и форматы совпали с исследованием. Единственная поправка к
формулировке: у TelegramBots `deleteWebhook` уходит в смешанном регистре, тогда как
`getupdates`/`sendmessage` — в нижнем; stub действительно должен
быть регистронезависимым. У pengrad путь `getUpdates` в смешанном регистре, а тело — form.

### Проверка формата URL Telebof (отдельное утверждение)

`localBotApiUrl("http://localhost:8080/bot%s/%s")` — работает:
запросы идут на `/bot123456:TESTTOKEN/getMe`, `/getUpdates`,
`/sendMessage` (см. выше).

`localBotApiUrl("http://localhost:8080/bot")` — **не работает**:
`String.format` игнорирует лишние аргументы, и все методы идут на `/bot`.
Stub видит путь без сегмента метода:

```text
REQ ... rawPath=/bot token= method=null methodLower= case=none
    ct=application/json; charset=utf-8 ... body={}
RESP ... status=404 bytes=55
```

Приложение:

```text
Exception in thread "main" io.github.natanimn.telebof.exceptions.TelegramApiException:
    Error code: 404. Not Found
    at io.github.natanimn.telebof.requests.Api.makeRequest(Api.java:227)
    at io.github.natanimn.telebof.BotClient.startPolling(BotClient.java:1126)
```

**Утверждение «Telebof требует строку формата `.../bot%s/%s`» подтверждено.**

Дополнительно: с `getMe -> {"ok":true,"result":true}` Telebof падает ещё
раньше, при десериализации:

```text
com.google.gson.JsonSyntaxException: java.lang.IllegalStateException:
    Expected BEGIN_OBJECT but was BOOLEAN at line 1 column 25 path $.result
    at io.github.natanimn.telebof.Util.parseApiResponse(Util.java:66)
```

---

## 2. Обработчик с `Thread.sleep(50)` + `sendMessage`, 200 обновлений

В каждом прогоне обработчик логировал `Thread.currentThread().getName()`,
`isDaemon()` и счётчик одновременно активных обработчиков. `jcmd` снимался
три раза (файлы `dump-1..3.txt`).

### Сводка

| Библиотека | Поток обработчика | daemon | Макс. одновременных | jcmd |
|---|---|---:|---:|---|
| TelegramBots | `pool-1-thread-1` | false | 1 | `results/handler200-telegrambots-default/dump-*.txt` |
| pengrad | `OkHttp http://localhost:8080/...` | false | 1 | `results/handler200-pengrad-default/dump-*.txt` |
| Telebof | `pool-1-thread-1`, `pool-1-thread-2` | false | 2 | `results/handler200-telebof-default/dump-*.txt` |

### TelegramBots

Приложение:

```text
HANDLER_START ... update=1 ... thread=pool-1-thread-1 daemon=false active=1 max=1
...
ALL_HANDLED ... attempts=200 completed=200 maxActive=1
```

`jcmd` (dump-1), обработчик:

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

Поток polling отдельный:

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

То есть polling и отправка используют разные OkHttp-клиенты/пулы:
9 запросов на соединении polling и 200 sendMessage на отдельном.

**Ожидалось:** 1 поток, последовательно, не-daemon. **Наблюдалось:** то же самое.
Расхождений нет. Имя `pool-1-thread-1` — стандартная фабрика
`Executors.newSingleThreadExecutor()`.

### pengrad

Приложение:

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

Одно TCP-соединение для polling и отправки; второй `LISTENER` пришёл только через
~5.1 с — polling был заблокирован, пока обработчик спал. Это подтверждает backpressure.

**Ожидалось:** обработчик в потоке OkHttp Dispatcher, последовательно,
polling заблокирован. **Наблюдалось:** то же самое, но имя потока в этой версии
OkHttp — `OkHttp http://localhost:8080/...`, а не `OkHttp Dispatcher`.
Это уточнение, а не расхождение с моделью.

### Telebof

Приложение:

```text
HANDLER_START ... messageId=1 ... thread=pool-1-thread-1 daemon=false active=1 max=1
HANDLER_START ... messageId=2 ... thread=pool-1-thread-2 daemon=false active=2 max=2
...
ALL_HANDLED ... attempts=200 completed=200 maxActive=2
```

`jcmd` (dump-1), оба обработчика:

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

Два потока обработчиков → два соединения отправки по 100 запросов каждое; polling/getMe —
третье соединение.

**Ожидалось:** по умолчанию 2 потока, порядок не гарантирован.
**Наблюдалось:** ровно 2 потока, оба не-daemon. Расхождений нет.

---

## 3. Исключение в обработчике на 5-м обновлении

Обработчик бросал `RuntimeException` до `sendMessage`, когда `update_id == 5`.

| Библиотека | sendMessage на stub | getUpdates после ошибки | Polling | Обновление 5 | Повтор |
|---|---:|---:|---|---|---|
| TelegramBots | 199 | 8 | продолжается | потеряно | нет |
| pengrad | 4 | 1 | **остановлен** | потеряно | нет |
| Telebof | 199 | 6 | продолжается | потеряно | нет |

### TelegramBots

```text
HANDLER_START ... update=5 ... thread=pool-1-thread-1
HANDLER_THROW ... update=5 ... ex=java.lang.RuntimeException msg=intentional-handler-exception-update-5
Exception in thread "pool-1-thread-1" java.lang.RuntimeException: ...
HANDLER_START ... update=6 ... thread=pool-1-thread-2
ALL_HANDLED ... attempts=200 completed=200 maxActive=1
```

Пул заменил умерший worker (`pool-1-thread-1` → `pool-1-thread-2`),
polling продолжился, обновление 5 не было повторено (offset уже был продвинут).
Stub: `sendMessage=199 getUpdates=8`.

**Ожидалось:** polling продолжается, обновление потеряно, поток заменён.
**Наблюдалось:** то же самое. Расхождений нет.

### pengrad

```text
HANDLER_THROW ... update=5 ... thread=OkHttp http://localhost:8080/...
Exception in thread "OkHttp Dispatcher" java.lang.RuntimeException: intentional-handler-exception-update-5
WATCHDOG ... attempts=5 completed=5 maxActive=1
```

Stub: `sendMessage=4 getUpdates=1`. Следующий `getUpdates` не был выдан,
поток колбэка умер, и polling остановился.

**Ожидалось:** polling останавливается, обновление потеряно. **Наблюдалось:** то же самое.
Расхождений нет.

### Telebof

```text
HANDLER_START ... messageId=5 ... thread=pool-1-thread-1
HANDLER_THROW ... messageId=5 ... ex=java.lang.RuntimeException ...
Exception in thread "pool-1-thread-1" java.lang.RuntimeException: java.lang.RuntimeException: ...
HANDLER_START ... messageId=6 ... thread=pool-1-thread-1
ALL_HANDLED ... attempts=200 completed=200 maxActive=2
```

Пул заменил worker (имя нового потока может совпадать с предыдущим),
polling продолжился, обновление 5 было потеряно. Stub: `sendMessage=199 getUpdates=6`.

**Ожидалось:** polling продолжается, обновление потеряно. **Наблюдалось:** то же самое.
Расхождений нет.

---

## 4. `sendMessage` → HTTP 429 с `retry_after: 3`

Stub отвечал на **каждый** `sendMessage`:

```json
{"ok":false,"error_code":429,
 "description":"Too Many Requests: retry after 3",
 "parameters":{"retry_after":3}}
```

| Библиотека | Запросы sendMessage | Автоповтор | Что получил вызывающий код |
|---|---:|---|---|
| TelegramBots | 5 | нет | `TelegramApiRequestException` |
| pengrad | 5 | нет | `SendResponse` с `ok=false`, `errorCode=429` |
| Telebof | 5 | нет | `FloodError` (код 420) |

### TelegramBots

```text
SEND_ERROR ... ex=org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException
    msg=Error executing ... SendMessage query: [429] Too Many Requests: retry after 3
HANDLER_THROW ... ex=java.lang.RuntimeException ...
```

Stub: `sendMessage=5`. Повторов нет. Тип исключения — исключение API TelegramBots;
текст содержит `[429]` и `retry after 3`, но `retry_after`
не используется автоматически.

**Ожидалось:** без повтора, исключение. **Наблюдалось:** то же самое.

### pengrad

```text
SEND_RESULT ... ok=false errorCode=429 description=Too Many Requests: retry after 3
```

Stub: `sendMessage=5`. Исключения нет вообще: синхронный `execute`
возвращает `SendResponse`, и ошибку нужно проверять вручную.

**Ожидалось:** ответ с `ok=false`, без повтора. **Наблюдалось:** то же самое.

### Telebof

```text
HANDLER_THROW ... ex=io.github.natanimn.telebof.exceptions.FloodError
    msg=[FLOOD_ERROR] - Too Many Requests: retry after 3
```

Stub: `sendMessage=5`. `FloodError` — это `TelegramApiException` с кодом
**420**, а не 429; `retry_after` присутствует в `parameters`, но автоматического
повтора нет.

**Ожидалось:** `FloodError`, без повтора. **Наблюдалось:** то же самое; расхождение
кодов 420 vs 429 подтверждено отдельно.

---

## 5. `getUpdates` → одиночный HTTP 500

Stub отвечал 500 на первый `getUpdates`, затем нормально.

| Библиотека | Поведение | Задержка перед повтором | Hot loop | `System.exit` |
|---|---|---:|---|---|
| TelegramBots | backoff, затем повтор | ~554 мс (лог: 509 мс) | нет | нет |
| pengrad | `ExceptionHandler`, sleep 100 мс, повтор | ~155 мс | нет | нет |
| Telebof (одиночный 500) | лог, немедленный повтор | ~72 мс | нет | **нет** |
| Telebof (500 всегда) | лог, немедленный повтор | ~42 мс | **да, ~23.7 req/s** | нет |

### TelegramBots

```text
[pool-2-thread-1] ERROR ... BotSession - Error received from Telegram GetUpdates Request,
    retrying in 509 millis...
```

Метки времени от stub: `1796329063960` (500) → `1796329064514` (повтор), затем
обычные ответы long-poll. Всего `getUpdates=7` за 12 с.

**Ожидалось:** экспоненциальный backoff, polling продолжается.
**Наблюдалось:** то же самое. Hot loop отсутствует.

### pengrad

```text
UPDATES_EXCEPTION ... ex=com.pengrad.telegrambot.TelegramException
    msg=GetUpdates failed with error_code 500 Internal Server Error
```

Метки времени: `1796329077556` → `1796329077711` (~155 мс, из которых 100 мс —
`SleepUpdatesHandler.sleep`). Затем обычный polling.

**Ожидалось:** обработчик исключений + sleep + повтор. **Наблюдалось:** то же самое.

### Telebof: одиночный 500

```text
[Telebof][ERROR] BotClient - Internal Server Error
```

Метки времени: `1796329091432` → `1796329091504` (~72 мс). Процесс не завершился,
`System.exit` не было; polling продолжился.

**Ожидалось по исследованию:** риск `System.exit(1)` при `TelegramError`.
**Наблюдалось:** HTTP 500 парсится в `TelegramApiException` (ветка по умолчанию
в `throwIt`), а не в `TelegramError`; `runOnNewThread` перехватывает
`TelegramApiException`, логирует и продолжает. **`System.exit` при 500 не
подтверждён.**

### Telebof: 500 всегда (дополнительный прогон)

`results/updates500-telebof-always`: 113 `getUpdates` за 4.78 с
(~23.7 req/s), интервалы ~40–45 мс, без backoff. Это hot loop.

`System.exit(1)` в Telebof действительно есть, но он не срабатывает при 500; он срабатывает,
например, при обычном `stop()`: после выхода из цикла polling вызывается
`shutDown()` → `System.exit(1)`. Проверено в `results/telebof-stop-exit`:

```text
CALL_STOP ...
# the process exited with exit code 1
```

**Итог:** hot loop подтверждён; `System.exit` именно при ошибке `getUpdates`
(500) опровергнут.

---

## 6. 2000 асинхронных вызовов `sendMessage`

Stub задерживал каждый `sendMessage` на 50 мс, чтобы наблюдать конкурентность.
Polling не запускался. Использовались асинхронные API:

- TelegramBots — `executeAsync(...)`;
- pengrad — `execute(request, Callback)`;
- Telebof — `.await(callback)`.

| Библиотека | Всего запросов | TCP-соединения | Макс. одновременных | Запросов на соединение | HTTP |
|---|---:|---:|---:|---|---|
| TelegramBots | 2000 | 5 | 5 | по 400 | HTTP/1.1 |
| pengrad | 2000 | 5 | 5 | по 400 | HTTP/1.1 |
| Telebof | 2000 | 5 | 5 | по 400 | HTTP/1.1 |

Пример (TelegramBots):

```text
SHUTDOWN ... requests=2000 tcpConnections=5 maxActiveRequests=5
    sendMessage=2000 getUpdates=0 ...
    protocols={HTTP/1.1=2000}
    requestsPerConnection={59374=400, 59378=400, 59380=400, 59388=400, 59406=400}
```

Все три библиотеки при **асинхронной** отправке упираются в стандартный
OkHttp Dispatcher `maxRequestsPerHost=5`, держат 5 keep-alive соединений
и переиспользуют их. Расхождений с исследованием нет.

Важное дополнение: это верно только для асинхронного API. Синхронный
`Call.execute()` обходит `Dispatcher.maxRequestsPerHost`; см. раздел 8
(pengrad virtual: 120–166 TCP-соединений на 200 синхронных вызовов).

---

## 7. TelegramBots: `updates.parallelStream()` и обработчик

`BotSession` действительно содержит `updates.parallelStream()`:

```java
lastReceivedUpdate.set(updates.parallelStream()
        .mapToInt(Update::getUpdateId)
        .max()
        .orElse(lastReceivedUpdate.get()));
```

Но этот `parallelStream` только вычисляет максимальный `update_id`.
Обработчик вызывается позже, через `updatesConsumer.consume(updates)`.

### Что показал бенч

`handler200-telegrambots-default`:

- все 200 обработчиков выполнялись на `pool-1-thread-1`;
- `maxActive=1`;
- `dump-1.txt` содержит `ForkJoinPool.commonPool-worker-1..19`, но они
  в состоянии `waiting on condition` (простаивают), пока обработчик спит в
  `pool-1-thread-1`.

Фрагмент dump-1:

```text
"pool-1-thread-1" ... TIMED_WAITING (sleeping)
    at smoke.telegrambots.Main.handle(Main.java:157)
    ...
"ForkJoinPool.commonPool-worker-1" ... waiting on condition
"ForkJoinPool.commonPool-worker-2" ... waiting on condition
...
```

Контрольный прогон, где **пользовательский** consumer сам делает
`updates.parallelStream().forEach(handler)` (`results/parallel-telegrambots-user`):

```text
CONSUME ... size=100 callerThread=pool-1-thread-1
ALL_HANDLED ... attempts=200 completed=200 maxActive=21

HANDLER_START ... thread=ForkJoinPool.commonPool-worker-1 ...
HANDLER_START ... thread=ForkJoinPool.commonPool-worker-2 ...
...
HANDLER_START ... thread=pool-1-thread-1 ...
```

Таким образом, `parallelStream` **может** дать параллельный обработчик, но только если
пользователь явно напишет это сам. `parallelStream` библиотеки этого не делает.

**Утверждение «`updates.parallelStream()` в TelegramBots приводит к
параллельному выполнению обработчиков» опровергнуто.** Подтверждено лишь то,
что `parallelStream` используется для вычисления максимального `update_id`.

---

## 8. Виртуальные потоки + `-Djdk.tracePinnedThreads=full`

В каждом прогоне `APP_START` содержит `tracePinned=full`, то есть флаг
действительно был установлен.

| Вариант | Обновления | Обработчики одновременно | Отправлено | TCP-соединения | Pinned-трейсы |
|---|---:|---:|---:|---:|---|
| TelegramBots, кастомный virtual consumer | 200 | 200 | 200 | 6 | **нет** |
| pengrad, ручной virtual executor | 200 | 200 | 200 | **166** | **нет** |
| Telebof, `useVirtualThread(true)` | 200 | 200 | 7 | 8 | **да, `reason:MONITOR`** |
| Telebof, `useVirtualThread(true)` | 20 | 20 | 20 | 18 | нет |

### TelegramBots

```text
APP_START ... tracePinned=full
ALL_HANDLED ... attempts=200 completed=200 maxActive=200
SEND_OK=200
SHUTDOWN ... tcpConnections=6 maxActiveRequests=6 sendMessage=200 ...
```

200 виртуальных потоков одновременно доходят до обработчика (`maxActive=200`),
но `OkHttpTelegramClient.execute()` внутри делает `executeAsync(...).get()`,
поэтому отправки идут через Dispatcher и упираются в лимит 5 одновременных запросов.
Pinned-трейсов нет.

### pengrad

```text
APP_START ... tracePinned=full
ALL_HANDLED ... attempts=200 completed=200 maxActive=200
SHUTDOWN ... tcpConnections=166 maxActiveRequests=47 sendMessage=200 ...
```

200 виртуальных потоков одновременно вызывают **синхронный**
`bot.execute(...)` → `Call.execute()`, который не ограничен
`maxRequestsPerHost`. В двух прогонах stub видел 120–166 TCP-соединений
и до 47 одновременных запросов на 200 отправок. Pinned-трейсов нет (OkHttp 5.3.2).

Это важный практический вывод: «виртуальные потоки + синхронный OkHttp» —
это не «5 соединений», а всплеск соединений.

### Telebof

С `useVirtualThread(true)` и 200 обновлениями процесс **зависает**:

```text
APP_START ... tracePinned=full
WATCHDOG ... durationMs=15000 attempts=200 completed=7 maxActive=200
SHUTDOWN ... requests=18 tcpConnections=8 sendMessage=7 getUpdates=10
```

Pinned-трейс:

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

То есть виртуальный поток паркуется, удерживая монитор в
`ConnectPlan.handleSuccess`, и не может освободить carrier. При 200
виртуальных потоках пул carrier-потоков (20 потоков) исчерпывается, и обработка
фактически останавливается.

Проверка масштаба:

- 20 обновлений — `completed=20`, 20 отправок, pinned-трейсов нет;
- 200 обновлений без `tracePinnedThreads`, 60 с — `completed=12`,
  `sendMessage=40`; в другом прогоне — `completed=26`, `sendMessage=50`.
  То есть это не мгновенный deadlock, а фактическое зависание/livelock.

Причина — OkHttp **5.0.0-alpha.12** (Telebof), в котором всё ещё есть
`synchronized`/мониторы на пути `RealConnectionPool.put` →
`TaskQueue.schedule`. С pengrad (OkHttp 5.3.2) тот же сценарий не
даёт pinned-трейсов.

**Ожидалось по исследованию:** риск «виртуальные потоки + OkHttp» не тестировался.
**Наблюдалось:** для Telebof это реальный блокер; для TelegramBots и pengrad
pinning не воспроизвёлся, но у pengrad обнаружен взрыв числа TCP-соединений.

---

## Три утверждения — сводка

### 1. Формат URL Telebof

**Подтверждено.** `localBotApiUrl("http://localhost:8080/bot%s/%s")`
направляет `getMe`, `getUpdates`, `sendMessage` на разные пути.
Вариант `localBotApiUrl("http://localhost:8080/bot")` отправляет всё на
`/bot`, stub возвращает 404, и `startPolling()` падает с
`TelegramApiException`. Это в точности ловушка, описанная в исследовании.

### 2. Поток обработчика pengrad

**Подтверждено с уточнением.** Обработчик выполняется в потоке колбэка OkHttp,
синхронно внутри `SleepUpdatesHandler.onResponse`, не-daemon, строго
последовательно (`maxActive=1`), и polling останавливается на время `Thread.sleep(50)`.
Имя потока в OkHttp 5.3.2 — не `OkHttp Dispatcher`, а
`OkHttp http://localhost:8080/...`. Модель поведения совпадает с исследованием;
отличается только строковое имя.

### 3. `parallelStream` в TelegramBots

**Опровергнуто** в части «параллельного выполнения обработчиков».
`updates.parallelStream()` библиотеки используется только для вычисления
максимального `update_id`; по умолчанию обработчики выполняются в одном
`pool-1-thread-1` (`maxActive=1`). `ForkJoinPool.commonPool-worker-*`
появляются, только если пользователь сам напишет
`updates.parallelStream().forEach(handler)`; в том контрольном прогоне
`maxActive=21`.

---

## Дополнительные наблюдения, важные для бенчмарка

1. **`System.exit(1)` в Telebof** — не при 500, а при обычном `stop()`:
   цикл polling завершается, `shutDown()` вызывает `System.exit(1)`.
   Для бенча/бенчмарка это означает, что чистое завершение Telebof
   убивает JVM с кодом 1.
2. **Виртуальные потоки Telebof** — 200 обновлений с `useVirtualThread(true)`
   фактически не обрабатываются за разумное время; 20 обрабатываются.
   Для настроенного варианта нужна либо меньшая конкурентность, либо замена
   OkHttp/библиотеки.
3. **Виртуальные потоки pengrad + синхронный `execute`** — 120–166 TCP-соединений
   на 200 отправок; `maxRequestsPerHost=5` не применяется к синхронным
   вызовам. Для честного сравнения нельзя смешивать async и sync.
4. **TelegramBots** — `execute()` внутри использует `executeAsync().get()`,
   поэтому даже с 200 виртуальными потоками отправки идут через Dispatcher
   (5 соединений), в отличие от синхронных Telebof/pengrad.
5. **Регистрозависимые пути** — TelegramBots отправляет `getupdates`/`sendmessage`
   в нижнем регистре; stub должен нормализовать регистр. Это
   подтверждается логами.
6. **`getMe`** — буквальный `{"ok":true,"result":true}` ломает Telebof;
   ему нужен User object.

## Ограничения эксперимента

- Один хост, localhost, один клиент, без TLS; HTTP/1.1.
- Удержание long-poll в stub ограничено 2 секундами (`--hold-max-seconds=2`),
  иначе прогоны занимали бы минуты. Семантика offset и порядок запросов
  сохранены.
- `jcmd` снимался с интервалом ~1 с; это даёт снимок, а не полный трейс.
- `async2000` выполнялся без polling; в реальном боте polling занимает
  слот Dispatcher.
- Для Telebof эксперимент с виртуальными потоками на 200 обновлений был остановлен
  watchdog-ом (15 с с трейсом, 60 с без трейса); это не даёт оснований утверждать
  «вечный deadlock», но фиксирует практическое зависание.
