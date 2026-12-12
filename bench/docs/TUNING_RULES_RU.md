# Правила тюнинга

> English version: [TUNING_RULES.md](TUNING_RULES.md)

Дата: 2026-12-04. Правила одинаковы для всех библиотек; различается только
точка подключения внешнего executor'а и HTTP-клиента. Минимальный код тюнинга и
его размер для статьи приведены в `docs/TUNING_SNIPPETS.md`.

## 1. Что разрешено

- Изменение executor'а, на котором библиотека вызывает пользовательский
  обработчик: `newFixedThreadPool(THREADS)` или
  `newVirtualThreadPerTaskExecutor()`.
- Передача собственного `OkHttpClient`, `Dispatcher`, `ConnectionPool`, если
  библиотека это позволяет (TelegramBots, pengrad).
- Включение асинхронной отправки библиотеки (`executeAsync`,
  `execute(req, Callback)`, `.await(...)`).
- Ограничение числа одновременных вызовов `sendMessage` через `CONCURRENCY`.
- Ограничение числа обработчиков, одновременно находящихся внутри имитации БД,
  через `DB_POOL`.

## 2. Что запрещено

- Редактирование исходников библиотек, их форк или замена их HTTP/JSON-слоя.
- Замена разбора обновлений (собственный JSON-парсер вместо библиотечного).
- Отключение возможностей библиотеки (например, отсутствие вызова `getUpdates`,
  незарегистрированный один из типов обновлений, отбрасывание
  `callback_query`).
- Обход библиотечного пути отправки: `sendMessage` должен идти через API
  библиотеки, а не через отдельный бенчмарковый `HttpClient`.
- Изменение корпуса, мока, токена или сценария между прогонами naive и tuned.

Инструментирование `update_id` для Telebof (recording-filter) не является
tuned-настройкой: в s1a оно отключено, в s1b/s2 его накладные расходы
измеряются отдельно.

## 3. Параметры

| Параметр | Значение |
|---|---|
| `MODE` | `naive` или `tuned` |
| `THREADS` | положительное число или `virtual`; для naive библиотека его игнорирует, для tuned он задаёт executor обработчиков |
| `EXECUTOR` | `platform` или `virtual`; `THREADS=virtual` эквивалентно `EXECUTOR=virtual` |
| `CONCURRENCY` | максимум одновременных `sendMessage`; `0` = без ограничения. Для tuned TelegramBots это также `Dispatcher.maxRequests = maxRequestsPerHost`; для tuned pengrad — `Semaphore` + размер `ConnectionPool` |
| `DB_POOL` | `Semaphore` вокруг `Thread.sleep(DB_DELAY_MS)`; `0` = без ограничения |
| `DB_DELAY_MS` | имитация задержки БД в обработчике (s2: 50 ms) |
| `WARMUP` | число ведущих обновлений (или сообщений в s3), исключаемых из окна метрик |

## 4. Библиотеки

### TelegramBots 10.4.0

- Собственный `LongPollingUpdateConsumer`: получает список обновлений и сразу
  передаёт каждое на внешний executor, не блокируя поток опроса.
- `OkHttpTelegramClient` создаётся с собственным `OkHttpClient`:
  `Dispatcher.maxRequests = maxRequestsPerHost = CONCURRENCY`,
  `ConnectionPool(CONCURRENCY, 5 min)`.
- Важно: `TelegramClient.execute()` внутри делает `executeAsync().get()`,
  поэтому синхронная отправка всё равно проходит через Dispatcher и подчиняется
  `maxRequests/maxRequestsPerHost`. Отдельный `Semaphore` для синхронного пути
  не нужен (но `CONCURRENCY` всё равно применяется в bot-common).
- Для опроса используется отдельный стандартный клиент OkHttp, чтобы long
  polling не занимал слот диспетчера отправки.

### pengrad/java-telegram-bot-api 10.4.0

- `TelegramBot.Builder.okHttpClient(...)` с тем же `Dispatcher` и
  `ConnectionPool`.
- `setUpdatesListener` возвращает `CONFIRMED_UPDATES_ALL` сразу после передачи
  пачки внешнему executor'у; опрос не ждёт `DB_DELAY_MS`.
- Синхронный `bot.execute(...)` использует `Call.execute()` и **обходит**
  `Dispatcher.maxRequestsPerHost` (подтверждено в `../smoke/RESULTS.md`:
  виртуальные потоки дали 120–166 TCP-соединений). Поэтому синхронный путь
  дополнительно ограничен `Semaphore(CONCURRENCY)`; размер `ConnectionPool`
  задан равным `CONCURRENCY`.

### Telebof 2.3.0

- Безопасного tuned-режима нет. `numThreads > 1` воспроизводит гонку на общем
  `Request.Builder` (`docs/TELEBOF_RACE.md`). Виртуальные потоки зависают на
  JDK 21 из-за пиннинга в OkHttp 5.0.0-alpha.12; на JDK 25 зависание исчезает,
  но гонка на builder остаётся.
- `MODE=tuned` реализован как `numThreads=1`; в метриках записывается
  `tuned_supported=false`. Это не полноценный tuned-режим и он не входит в
  основную матрицу производительности.
- `TELEBOF_VIRTUAL=true` (только вне tuned) включает
  `BotClient.Builder.useVirtualThread(true)` для эксперимента на JDK 25; в tuned
  флаг принудительно отключается. На JDK 25 s1a проходит, но s1b/s2
  теряют/дублируют обновления из-за гонки на builder — это не обходной путь.
- Результат виртуальных потоков на JDK 25 и результат 30 прогонов с
  `numThreads=1` сведены в `docs/BOTS_REPORT.md` §8.7.

### baseline

- `THREADS` задаёт `newFixedThreadPool`; `THREADS=virtual` или
  `EXECUTOR=virtual` — виртуальный поток на задачу.
- `CONCURRENCY` — `Semaphore` вокруг `sendMessage`; `DB_POOL` — вокруг
  `Thread.sleep(DB_DELAY_MS)`.
- baseline — не библиотека, он служит «потолком» для «голого JDK»; его tuned
  режим показывает, сколько параллелизма даёт без ограничений библиотеки.
