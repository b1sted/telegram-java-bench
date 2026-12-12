# Отчёт по ботам: baseline, TelegramBots, pengrad, Telebof

> English version: [BOTS_REPORT.md](BOTS_REPORT.md)

Дата прогона: 2026-12-04. Все измерения выполнены на localhost по HTTP/1.1 без
TLS, мок и бот — в отдельных процессах; каждая строка — свежая JVM из
`installDist` и свежий процесс мока (порты 18100+). Свежий мок для каждого прогона
устраняет влияние незавершённых long-poll запросов от предыдущего бота
на следующий сценарий.

## 1. Стенд и версии

| Параметр | Значение |
|---|---|
| CPU | Intel Core i5-14600KF, 20 логических CPU |
| RAM | 31 GiB |
| OS | Linux |
| JDK | OpenJDK 21.0.13.1 LTS |
| Gradle | 8.13 (wrapper) |
| TelegramBots | `org.telegram:telegrambots-*:10.4.0` |
| pengrad | `com.github.pengrad:java-telegram-bot-api:10.4.0` |
| Telebof | `io.github.natanimn:telebof:2.3.0` |
| Mock | `mock-server`, 4 event loop, `--hold-max-seconds=1` |
| Корпус | `corpus/corpus-50000.jsonl`, первые N строк для сценария |

## 2. Архитектура

### `bot-common`

Общий код обработки для всех ботов:

- `UpdateView(updateId, type, chatId, fromId, textLength, entityCount)` —
  нейтральная модель представления. Поддерживаются: `message`, `edited_message`,
  `callback_query`; для callback чат берётся из `callback_query.message`,
  отсутствующий текст даёт `textLength=0`, отсутствующие сущности — `0`.
  Конструктор нормализует `null`/отрицательные значения.
- `CommonHandler` — единственный обработчик: читает `UpdateView`, делает `Thread.sleep`
  при `DB_DELAY_MS > 0`, затем (кроме s1a) вызывает
  переданную `SendFunction` с текстом `u<update_id>: ok`. Любое исключение
  перехватывается, инкрементирует `errors` и логируется один раз; наружу оно
  не пробрасывается.
- `BotConfig` — конфигурация из окружения (`MOCK_URL`, `TOKEN`, `SCENARIO`,
  `DB_DELAY_MS`, `EXPECTED`, `SEND_COUNT`, `SEND_MODE`, `MODE`,
  `METRICS_OUT`, `THREADS`, `EXECUTOR`, `POLL_TIMEOUT_SEC`,
  `TELEBOF_NUM_THREADS`).
- `BotLifecycle` — счётчики `handled/errors`, завершение при
  `handled + errors == EXPECTED` (s1a/s1b/s2) или после s3, запись метрик,
  `POST /_control/done` для s1a, `Runtime.getRuntime().halt(0)`.
- `Metrics` — wall time, CPU-время процесса, пиковая куча (сэмплирование),
  пиковый RSS (`/proc/self/status`, `VmHWM`), число/время GC
  (`GarbageCollectorMXBean`), пиковое число потоков, handled/errors,
  версия JDK и флаги JVM.
- `Broadcast` — s3: синхронный цикл в одном потоке или отправка всех сообщений
  через асинхронный API библиотеки с ожиданием через `CountDownLatch`.

### `bot-baseline`

`java.net.http.HttpClient` (HTTP/1.1), собственный цикл `getUpdates`
(`limit=100`, `timeout=POLL_TIMEOUT_SEC`), разбор `JsonNode` (Jackson,
только нужные поля), диспетчеризация на `THREADS` платформенных потоков или
виртуальные потоки (`EXECUTOR=virtual`), sync/async `sendMessage`.
`EXECUTOR=virtual` дополнительно проверен smoke-прогоном s1b на 200
апдейтах: `lost=0, duplicates=0, errors=0`.

### `bot-telegrambots`

Наивные настройки по умолчанию: `DefaultLongPollingUpdateConsumer` (один поток обработчика),
`OkHttpTelegramClient` со стандартным OkHttp, `TelegramBotsLongPollingApplication`.
`deleteWebhook` и `getUpdates` идут через мок.

### `bot-pengrad`

Наивные настройки по умолчанию: `TelegramBot.setUpdatesListener(...)` без собственного пула,
`GetUpdates().limit(100).timeout(POLL_TIMEOUT_SEC)`, синхронный
`bot.execute(SendMessage)`, асинхронный `bot.execute(req, Callback)`.

### `bot-telebof`

Наивные настройки по умолчанию: `BotClient.startPolling()`, `numThreads=2` (значение
библиотеки по умолчанию), `skipOldUpdates=false`, URL
`<mock>/bot%s/%s`, `limit=100`, `timeout=POLL_TIMEOUT_SEC`.
`BotLog` переключается на `WARNING` через штатную настройку
`-Dtelebof.logLevel=WARNING` (плюс `BotLog.setLogLevel(Level.WARNING)`),
поэтому тело ответа (`Api.java:177`) и отладочные строки запроса/ответа
(`Api.java:223,225`) не логируются.
Telebof не отдаёт `update_id` в обработчик (приходит только `Message`/
`CallbackQuery`); для корреляции используется записывающий фильтр, который
читает `Filter.update` библиотеки и запоминает `update_id` по идентичности
объекта. Это инструментирование; опрос и диспетчеризация остаются штатными.

## 3. Конфигурация наивных прогонов

| Бот | Модель обработчика | Особенности |
|---|---|---|
| baseline | `THREADS` платформенных / виртуальных | s2: `THREADS=64`, s1: `THREADS=8` |
| TelegramBots | 1 поток (`DefaultLongPollingUpdateConsumer`) | настройки OkHttp по умолчанию |
| pengrad | 1 поток (слушатель по умолчанию) | настройки OkHttp по умолчанию |
| Telebof | 2 потока (`numThreads=2`) | настройки OkHttp по умолчанию, `skipOldUpdates=false` |

`MODE=naive` — настройки по умолчанию, используемые в приёмке ниже. `MODE=tuned`
реализован в `bot-baseline`, `bot-telegrambots`, `bot-pengrad` и
`bot-telebof` (для Telebof — `numThreads=1`, `tuned_supported=false`);
правила и точки тюнинга — в `docs/TUNING_RULES.md`, минимальные
фрагменты — в `docs/TUNING_SNIPPETS.md`. В таблицах этого раздела, если не указано иное,
используется наивный режим.

Флаги JVM заданы в `applicationDefaultJvmArgs`: `-Xms256m -Xmx1g`,
`-Dorg.slf4j.simpleLogger.defaultLogLevel=warn`, для Telebof дополнительно
`-Dtelebof.logLevel=WARNING`. `JAVA_OPTS` стандартного стартового скрипта
их переопределяет/дополняет.

## 4. Сценарии приёмки

| Сценарий | Апдейты | Отправки | DB_DELAY_MS | Ожидание |
|---|---:|---:|---:|---|
| s1b | 5 000 смешанных | по одной на апдейт | 0 | lost=0, duplicates=0, errors=0, все 3 типа |
| s1a | 50 000 смешанных | нет | 0 | handled=50000, errors=0, `/_control/done` |
| s2 | 1 000 смешанных | по одной на апдейт | 50 | потолок модели по умолчанию, lost=0 |
| s3 | 0 | 5 000 | 0 | 5 000 sendMessage, sync/async, delay 0/30 |

Смешанный корпус содержит `message`, `edited_message` и
`callback_query` (первые 5 000 строк: 4 284 / 228 / 488). Для s1b/s2
корреляция проверялась для каждого типа через `/_control/dump`.

## 4.1 Воспроизведение

Сборка:

```bash
cd bench
./gradlew :bot-baseline:installDist :bot-telegrambots:installDist \
          :bot-pengrad:installDist :bot-telebof:installDist \
          :mock-server:installDist :repro-telebof-race:installDist
```

Один прогон (мок — отдельный процесс; для чистоты мок
перезапускается между прогонами):

```bash
mock-server/build/install/mock-server/bin/mock-server \
  --port=18100 --corpus=corpus/corpus-50000.jsonl \
  --event-loops=4 --hold-max-seconds=1 &

curl -X POST http://127.0.0.1:18100/_control/scenario \
  -H 'Content-Type: application/json' \
  -d '{"name":"s1","updates":5000,"expectedSends":5000,"holdMaxSeconds":1}'

MOCK_URL=http://127.0.0.1:18100 TOKEN=123456:TESTTOKEN \
SCENARIO=s1b EXPECTED=5000 DB_DELAY_MS=0 \
METRICS_OUT=/tmp/metrics.json \
bot-telegrambots/build/install/bot-telegrambots/bin/bot-telegrambots
```

Для s1a: `SCENARIO=s1a EXPECTED=50000`, сценарий мока
`{"name":"s1","updates":50000,"expectedSends":0}`. Для s3:
`SCENARIO=s3 SEND_COUNT=5000 SEND_MODE=sync|async`, сценарий мока
`{"name":"s3","updates":0,"expectedSends":5000,"sendMessageDelayMs":0|30}`.
Смягчение для Telebof: добавить `TELEBOF_NUM_THREADS=1`.

## 5. Результаты

> **УСТАРЕЛО (2026-12-04).** Разделы 5.1–5.6 сняты на старой
> конфигурации JVM (`-Xms256m -Xmx1g`), без пиннинга и без
> окна метрик после прогрева. Не используйте их абсолютные `wall`/`CPU`/`tput`
> в статье. Актуальные числа — в разделе 8 и в
> `results/<ts>/summary.md` новой серии, где сравнение идёт по
> `throughput_window`, `cpu_us_per_event` и
> `gc_ms_per_1k_events`. Для Telebof актуальные диапазоны потерь/дублей —
> финальная матрица и `docs/TELEBOF_RACE.md` §3.4; числа в 5.1/5.3
> ниже — лишь исторический снимок.

### 5.1 s1b, 5 000 смешанных апдейтов

| Бот | Прогон | exit | handled | errors | lost | dup | completed | все 3 типа | wall, мс |
|---|---|---:|---:|---:|---:|---:|---|---:|---:|
| baseline | 1 | 0 | 5 000 | 0 | 0 | 0 | true | true | 497 |
| TelegramBots | 1 | 0 | 5 000 | 0 | 0 | 0 | true | true | 941 |
| pengrad | 1 | 0 | 5 000 | 0 | 0 | 0 | true | true | 786 |
| Telebof naive | r1 | 0 | 4 999 | 1 | **68** | **67** | false | false | 516 |
| Telebof naive | r2 | 0 | 4 999 | 1 | **43** | **42** | false | false | 530 |
| Telebof naive | r3 | 0 | 5 000 | 0 | **96** | **96** | true | false | 539 |
| Telebof `numThreads=1` | r1 | 0 | 5 000 | 0 | 0 | 0 | true | true | 734 |
| Telebof `numThreads=1` | r2 | 0 | 5 000 | 0 | 0 | 0 | true | true | 743 |
| Telebof `numThreads=1` | r3 | 0 | 5 000 | 0 | 0 | 0 | true | true | 667 |

`wall` — из метрик бота (от начала обработки), без учёта старта JVM.
Для Telebof naive `all types=false` из-за потерь `message`/`callback_query`
(см. 5.5). `numThreads=1` — это смягчение, а не наивное значение по умолчанию.
Для Telebof naive r3 `completed=true` — артефакт завершения мока по
`expectedSends` (все 5 000 отправок дошли), а не по всем уникальным
ответам; поэтому критерий приёмки — `lost`/`duplicates` и покрытие типов.


### 5.2 s1a, 50 000 смешанных апдейтов без отправки

| Бот | exit | handled | errors | done_handled | completed | wall, мс |
|---|---:|---:|---:|---:|---|---:|
| baseline | 0 | 50 000 | 0 | 50 000 | true | 1 110 |
| TelegramBots | 0 | 50 000 | 0 | 50 000 | true | 1 278 |
| pengrad | 0 | 50 000 | 0 | 50 000 | true | 1 039 |
| Telebof naive | 0 | 50 000 | 0 | 50 000 | true | 901 |

Во всех четырёх прогонах `errors=0`, `done_handled=50000`, мок завершился
по `/_control/done`. `counts.lost=50000` в моке для s1a — ожидаемое
значение, так как сценарий не делает `sendMessage`; критерий приёмки —
`handled`/`done_handled`, а не корреляция мока.


### 5.3 s2, 1 000 апдейтов с `DB_DELAY_MS=50`

| Бот | Прогон | exit | handled | errors | lost | dup | tput ответов/с | длительность, мс | completed | все 3 типа |
|---|---|---:|---:|---:|---:|---:|---:|---:|---|---:|
| baseline (`THREADS=64`) | 1 | 0 | 1 000 | 0 | 0 | 0 | **1 113.96** | 898 | true | true |
| TelegramBots | 1 | 0 | 1 000 | 0 | 0 | 0 | 19.19 | 52 110 | true | true |
| pengrad | 1 | 0 | 1 000 | 0 | 0 | 0 | 19.26 | 51 927 | true | true |
| Telebof naive | r1 | 0 | 1 000 | 0 | **10** | **10** | 38.17 | 25 937 | true | false |
| Telebof naive | r2 | 0 | 1 000 | 0 | **12** | **12** | 38.10 | 25 931 | true | false |
| Telebof naive | r3 | 0 | 1 000 | 0 | **21** | **21** | 37.71 | 25 959 | true | false |
| Telebof `numThreads=1` | r1 | 0 | 1 000 | 0 | 0 | 0 | 19.29 | 51 829 | true | true |
| Telebof `numThreads=1` | r2 | 0 | 1 000 | 0 | 0 | 0 | 19.31 | 51 797 | true | true |
| Telebof `numThreads=1` | r3 | 0 | 1 000 | 0 | 0 | 0 | 19.30 | 51 811 | true | true |

Ожидаемые потолки моделей по умолчанию: TelegramBots/pengrad — один
поток обработчика, `1000 / 0.05 ≈ 20` апдейтов/с; Telebof — два потока,
`≈ 40` апдейтов/с. Фактические 19.2–19.3 и 37.7–38.2 близки к потолку.
Baseline с 64 потоками даёт 1 114 апдейтов/с и служит потолком «голого JDK».


### 5.4 s3, 5 000 sendMessage

| Бот | режим | задержка, мс | send_messages | errors | соединений бота | max in-flight | длительность отправки, мс | wall, мс |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| baseline | sync | 0 | 5 000 | 0 | 1 | 1 | 1 003 | 1 036 |
| baseline | sync | 30 | 5 000 | 0 | 1 | 1 | 156 662 | 156 724 |
| baseline | async | 0 | 5 000 | 0 | **3 740** | 4 | 384 | 507 |
| baseline | async | 30 | 5 000 | 0 | **3 091** | **1 114** | 378 | 464 |
| TelegramBots | sync | 0 | 5 000 | 0 | 1 | 1 | 797 | 854 |
| TelegramBots | sync | 30 | 5 000 | 0 | 1 | 1 | 155 910 | 156 000 |
| TelegramBots | async | 0 | 5 000 | 0 | 5 | 4 | 360 | 418 |
| TelegramBots | async | 30 | 5 000 | 0 | **5** | **5** | 31 189 | 31 279 |
| pengrad | sync | 0 | 5 000 | 0 | 1 | 1 | 580 | 614 |
| pengrad | sync | 30 | 5 000 | 0 | 1 | 1 | 154 775 | 154 839 |
| pengrad | async | 0 | 5 000 | 0 | 5 | 4 | 286 | 328 |
| pengrad | async | 30 | 5 000 | 0 | **5** | **5** | 31 069 | 31 136 |
| Telebof | sync | 0 | 5 000 | 0 | 1 | 1 | 618 | 642 |
| Telebof | sync | 30 | 5 000 | 0 | 1 | 1 | 154 833 | 154 894 |
| Telebof | async | 0 | 5 000 | 0 | 5 | 4 | 312 | 346 |
| Telebof | async | 30 | 5 000 | 0 | **5** | **5** | 31 142 | 31 209 |

Во всех 16 прогонах: `send_messages=5000`, `errors=0`, `uncorrelated_sends=5000`.
Sync — один поток, одно соединение, `max_in_flight=1`, длительность
`5000 × delay`. Async в трёх библиотеках идёт через диспетчер OkHttp:
5 соединений и 5 in-flight при `delay=30`; при `delay=0` мок успевает
ответить быстрее, поэтому максимум равен 4. Baseline async использует
`HttpClient.sendAsync` без ограничения пула и открывает тысячи соединений
(3 091–3 740); при `delay=30` одновременно в полёте до 1 114 запросов.
Это несопоставимо с пулом из 5 соединений у библиотек, но показывает
потолок «голого JDK».


### 5.5 Telebof: повторяемость потерь/дублей

| Серия | lost | dup | errors | completed | комментарий |
|---|---:|---:|---:|---|---|
| s1b naive r1 | 68 | 67 | 1 | false | клиентская ошибка `BadRequest` |
| s1b naive r2 | 43 | 42 | 1 | false | ответ `getUpdates` попал в `sendMessage` |
| s1b naive r3 | 96 | 96 | 0 | true | ошибок нет, но 96 тел потеряно/продублировано |
| s1b `numThreads=1` r1–r3 | 0 | 0 | 0 | true | 3/3 без потерь |
| s2 naive r1 | 10 | 10 | 0 | true | 2 потока обработчиков |
| s2 naive r2 | 12 | 12 | 0 | true | 2 потока обработчиков |
| s2 naive r3 | 21 | 21 | 0 | true | 2 потока обработчиков |
| s2 `numThreads=1` r1–r3 | 0 | 0 | 0 | true | 3/3 без потерь |

Покрытие типов в s1b (первые 5 000 строк корпуса: 4 284 `message`,
228 `edited_message`, 488 `callback_query`):

- baseline / TelegramBots / pengrad / Telebof `numThreads=1`: 4 284 / 228 /
  488 — все типы получили ответ;
- Telebof naive r1: 4 223 / 225 / 484; r2 и r3 — аналогично, часть
  `message` и `callback_query` потеряна. `edited_message` страдает реже
  потому, что их меньше в корпусе, а не потому, что он безопаснее.

### 5.6 Метрики JVM (показательные прогоны)

`wall` — от начала обработки до завершения; `CPU` — CPU-время
процесса (может превышать wall на многоядерной машине); heap/RSS — пиковые
значения; GC — суммарно по всем сборщикам.

| Бот | Сценарий | wall, мс | CPU, мс | пик кучи, MiB | пик RSS, MiB | число/время GC, мс | пик потоков |
|---|---|---:|---:|---:|---:|---|---:|
| baseline | s1b | 497 | 4 880 | 151.4 | 335.5 | 3 / 6 | 35 |
| TelegramBots | s1b | 941 | 3 680 | 193.7 | 466.1 | 5 / 13 | 35 |
| pengrad | s1b | 786 | 2 070 | 187.0 | 289.6 | 3 / 6 | 12 |
| Telebof naive r1 | s1b | 516 | 2 750 | 182.1 | 347.4 | 3 / 9 | 14 |
| Telebof `numThreads=1` r1 | s1b | 734 | 2 440 | 176.2 | 332.3 | 4 / 12 | 12 |
| baseline (`THREADS=64`) | s2 | 929 | 3 620 | 41.5 | 161.9 | 2 / 4 | 96 |
| TelegramBots | s2 | 52 173 | 5 260 | 136.5 | 280.4 | 4 / 17 | 32 |
| pengrad | s2 | 51 960 | 4 580 | 112.2 | 220.7 | 2 / 7 | 11 |
| Telebof `numThreads=1` | s2 | 51 869 | 4 620 | 110.2 | 228.7 | 2 / 9 | 12 |
| baseline | s3 async d30 | 464 | 5 070 | 115.6 | 359.3 | 5 / 31 | 235 |
| TelegramBots | s3 async d30 | 31 279 | 7 800 | 120.2 | 259.9 | 3 / 12 | 22 |
| pengrad | s3 async d30 | 31 136 | 7 280 | 123.7 | 240.6 | 3 / 20 | 23 |
| Telebof | s3 async d30 | 31 209 | 7 710 | 83.4 | 221.7 | 3 / 16 | 27 |

Полные JSON-метрики каждого прогона записаны в `METRICS_OUT` и также содержат
`jdk`, `jvm_flags`, `scenario`, `mode`, `send_mode`, `db_delay_ms`,
`expected`, `send_count`, `threads`, `executor`.


## 6. Анализ результатов

> Анализ ниже относится к серии приёмки 5.1–5.6 (исторический снимок).
> Актуальные числа Telebof — финальная матрица и
> `docs/TELEBOF_RACE.md` §3.4; числа 43–96/10–21 ниже не следует
> переносить в статью как итоговые.

### s1b и s1a

`s1b` (5 000 смешанных апдейтов) полностью прошли baseline, TelegramBots и
pengrad: `lost=0, duplicates=0, errors=0`, все три типа (`message`,
`edited_message`, `callback_query`) получили ответ. Это также подтверждено
покрытием через `/_control/dump`.

Telebof в наивном режиме (`numThreads=2`) в этой серии стабильно терял и
дублировал отправки: 43–96 потерь и 42–96 дублей на 5 000 апдейтов
(исторический снимок; в финальной матрице s1b N=5000 tt2 — 11–442/10–440).
В двух из трёх
прогонов была и клиентская ошибка (`handled=4999, errors=1`): в r1 —
`BadRequest`, в r2 — ответ `getUpdates` попал в `sendMessage` и не был
разобран как `Message` (`Expected BEGIN_OBJECT but was BEGIN_ARRAY`).
Это ровно та гонка на `Request.Builder`, которая воспроизводится в
`repro-telebof-race` и описана в `docs/TELEBOF_RACE.md`. С
`TELEBOF_NUM_THREADS=1` все 3/3 прогона s1b прошли без потерь.

`s1a` (50 000 апдейтов, без отправки) прошли все четыре бота:
`handled=50000, errors=0, done_handled=50000`, мок завершился по
`/_control/done`. У Telebof здесь нет конкурентного `sendMessage`, поэтому
гонка не проявляется.

### s2

Пропускная способность совпала с моделями по умолчанию:

- TelegramBots и pengrad — один поток обработчика, `50 ms` на апдейт:
  фактические **19.19–19.26** апдейтов/с при потолке ≈20;
- Telebof — два потока обработчиков: **37.71–38.17** апдейтов/с при потолке ≈40;
- baseline с `THREADS=64` — **1 113.96** апдейтов/с, т.е. потолок «голого JDK»
  примерно в 58 раз выше стандартных TelegramBots/pengrad.

Но наивный Telebof достигает высокой пропускной способности ценой
потерь: 10–21 потеря/дубль на 1 000 апдейтов в этой серии
(исторический снимок; в финальной матрице — 45–123). С `numThreads=1` он
работает без потерь, но падает до 19.3 апдейтов/с — как однопоточные
TelegramBots/pengrad.

### s3

Все 16 прогонов отправили 5 000 `sendMessage` с `errors=0`.

- **sync**: один поток, одно соединение, `max_in_flight=1`; длительность
  ровно `5000 × delay` (≈155–157 с при 30 мс).
- **async, библиотеки**: диспетчер OkHttp даёт 5 соединений и 5 in-flight
  при `delay=30`; длительность ≈31 с = `5000 / 5 × 30 ms`. При `delay=0`
  мок отвечает быстрее, чем успевают накопиться 5 запросов, поэтому
  максимум равен 4.
- **async, baseline**: `HttpClient.sendAsync` без ограничения пула
  открывает 3 091–3 740 соединений; при `delay=30` одновременно в полёте
  до 1 114 запросов, поэтому 5 000 отправок занимают 378–384 мс вместо
  30 с. Это потолок JDK, но не модель соединений, сопоставимая с библиотеками.

Telebof в s3 безопасен: `Broadcast` отправляет все асинхронные запросы последовательно
из одного потока, поэтому builder не используется конкурентно; sync-режим
тоже однопоточный.

### Метрики

- baseline ожидаемо самый лёгкий по heap/RSS в s1b (151 MiB кучи,
  335 MiB RSS), но в s2 с 64 потоками и s3 async поднимает пик потоков
  до 96 и 235.
- TelegramBots в s1b самый тяжёлый по RSS (466 MiB) из-за OkHttp и
  пулов по умолчанию; в s2 RSS составляет 280 MiB.
- pengrad и Telebof в s1b/s2 заметно легче (110–187 MiB кучи,
  220–347 MiB RSS).
- CPU-время в s2 у TelegramBots/pengrad/Telebof почти одинаковое
  (4.6–5.3 с), хотя wall различается в 2.6×: потоки в основном спят
  в `Thread.sleep(50)`, а не жгут CPU.
- GC везде короткий: 2–5 сборок, 4–31 мс суммарно.

### Приёмка

- baseline, TelegramBots, pengrad — проходят s1b, s1a, s2, s3.
- Telebof naive — проходит s1a и s3, но **проваливает s1b/s2** по
  lost/duplicates из-за гонки в библиотеке.
- Telebof `numThreads=1` — проходит s1b/s2 в этих прогонах, но это
  смягчение, а не наивное значение по умолчанию, и оно не даёт структурной гарантии при
  плотном опросе.


## 7. Ограничения и расхождения

- В Telebof 2.3.0 есть гонка на общем `Request.Builder` в `Api.java`
  (детали: `docs/TELEBOF_RACE.md`). Поэтому s1b/s2 для наивного бота
  (`numThreads=2`) дают `lost`/`duplicates`, хотя `errors` может быть 0:
  отправки формально успешны, но часть тел отправляется повторно, а часть — нет.
- `numThreads=1` убирает конкуренцию между обработчиками: в приёмке
  3/3 s1b и 3/3 s2 прошли с `lost=0, duplicates=0, errors=0`. Но это не
  структурная гарантия: единственный обработчик всё равно делит builder с
  потоком опроса. В repro с плотным опросом один отправитель дал
  `lost=21, client_errors=13`; при обычном long poll — 0/0.
  Гарантированная работа без потерь без форка требует внешней сериализации всех
  вызовов `Api` (включая `getUpdates`) или режима webhook.
- Telebof не предоставляет `update_id` в API обработчика; используется
  записывающий фильтр с рефлексией по `Filter.update`. Без него
  корреляция `u<update_id>:` невозможна.
- Мок завершает сценарий s1b/s2 по `expectedSends` или по всем ответам.
  При дублях Telebof `completed` может быть `true` при `lost>0`; в отчёте
  используются `counts.unique_replied`, `lost`, `duplicates`, а не только
  флаг `completed`.
- s2 baseline выполнялся с `THREADS=64`, а библиотечные боты — со своей
  моделью по умолчанию. Это разные модели конкурентности; baseline показывает
  потолок «голого JDK», а не значение библиотеки по умолчанию.
- s3 delay=0 на 5 000 отправках — холодный старт/JIT; для стабильной картины
  нужны 50 000 + `WARMUP=5000` (`docs/S3_D0_ANALYSIS.md`). Async может не
  успеть достичь 5 in-flight; при delay=30 картина стабильнее.
- HTTP/1.1, localhost, без TLS; сетевые задержки и потери не моделируются.
- `MODE=tuned` реализован в `bot-*` (правила — `docs/TUNING_RULES.md`);
  эта серия приёмки использовала наивный режим.

## 8. Итог

| Бот | s1b 5000 | s1a 50000 | s2 1000 | s3 5000 |
|---|---|---|---|---|
| baseline | PASS | PASS | PASS (1114/s) | PASS |
| TelegramBots 10.4.0 | PASS | PASS | PASS (19.2/s) | PASS |
| pengrad 10.4.0 | PASS | PASS | PASS (19.3/s) | PASS |
| Telebof 2.3.0 naive (`numThreads=2`) | **FAIL**: 43–96/42–96 (ист.; итог 11–442/10–440) | PASS | **FAIL**: 10–21/10–21 (ист.; итог 45–123) | PASS |
| Telebof 2.3.0 `numThreads=1` (смягчение) | PASS 3/3 | PASS | PASS 3/3 (19.3/s) | PASS |

Вывод: единственный обработчик `bot-common` и baseline работают без потерь во всех
сценариях. TelegramBots и pengrad с наивными настройками по умолчанию проходят приёмку
полностью. Telebof 2.3.0 с наивным значением по умолчанию проваливает s1b/s2 из-за
подтверждённой гонки на общем `Request.Builder`; это проблема библиотеки,
а не ошибка обработчика или мока. Практическая мера без форка —
`numThreads=1` (без потерь в 6/6 прогонах), но при плотном опросе она не
является структурной гарантией; гарантия требует сериализации всех
вызовов `Api` или форка/локального builder.


## 8. Дополнение (2026-12-04): окно метрик, прогрев, tuned, runner

### 8.1 Окно метрик и источник пика кучи

`bot-common/Metrics` теперь вычисляет:

- `wall_ms`, `cpu_ms`, `gc_count`, `gc_time_ms` — дельту от начала окна
  (начала обработки первого события с номером `WARMUP + 1`) до завершения
  сценария;
- `cpu_total_ms`, `gc_count_total`, `gc_time_ms_total` — те же значения
  от старта JVM;
- `heap_peak_bytes` — пик кучи из GC-лога `-Xlog:gc*:file=...`
  (`GC_LOG`), `heap_peak_window_bytes` — пик только внутри окна,
  `heap_peak_sampled_bytes` — старый пик по сэмплированию;
- `heap_peak_source` — `gc-log` или `sampled` (фолбэк, если GC-лог
  недоступен или в нём ещё нет сборок).

Пик кучи берётся из GC-лога, а не из JFR: лог уже пишет runner,
он не требует отдельной записи и не добавляет JFR-поток в горячий
процесс. Разбираются строки вида
`Pause Young ... 123M->45M(2048M)`; значение «до» — это занятая куча перед
сборкой. Для окна читается только хвост файла после смещения, зафиксированного в
`windowStart()`.

Завершение мока для сценариев с апдейтами теперь только по
`unique_replied == updates` (s3 — по `expectedSends`). Поэтому дубли
больше не могут дать `completed=true` при `lost>0`.

### 8.2 Новые метрики baseline, s1b (5 000 апдейтов)

> **УСТАРЕЛО (2026-12-04).** Таблица ниже снята до введения
> нормированных по окну метрик и до финальной матрицы. Она полезна только как
> история перехода от `-Xms256m -Xmx1g` к `-Xms2g -Xmx2g`; не берите
> её числа в статью. Актуальные числа s1b — в `runner/matrix-final.json` и
> `analysis/en/` (колонки `throughput_window`, `cpu_us_per_event`,
> `gc_ms_per_1k_events`).

Медианы 3 прогонов runner (с пиннингом, `-Xms2g -Xmx2g -XX:+UseG1GC`):

| Метрика | До (старый отчёт) | После | Комментарий |
|---|---:|---:|---|
| wall, мс | 497 | **305.7** | окно от первого события, а не от старта опроса |
| CPU, мс | **4 880** | **2 970** | −39%; окно + пиннинг + куча 2g |
| CPU total от старта JVM, мс | — | 3 480 | новый счётчик |
| пик кучи, MiB | 151.4 | 156.0 (GC-log) | сэмплирование давало 130.9 MiB |
| пик RSS, MiB | 335.5 | 284.7 | |
| число/время GC, мс | 3 / 6 | 2 / 5 | окно |
| пик потоков | 35 | 30 | |

Расхождение с прежними 4 880 мс объясняется тремя факторами: (1) старый
`cpu_ms` считался от `Metrics.start()` до конца и включал больше
работы до первого события; (2) новый прогон использует `-Xms2g -Xmx2g` вместо
`-Xms256m -Xmx1g`, отсюда меньше GC/роста кучи; (3) новый прогон
запинен на P-ядра, без конкуренции с моком. `cpu_total_ms` (3 480)
показывает, что даже полный CPU-бюджет процесса ниже старых
4 880 мс.

### 8.3 Прогрев: s1a, WARMUP=0 против WARMUP=5000 (пересчёт)

Baseline, 50 000 апдейтов, 7 прогонов на конфигурацию, `results/20261204-032043`.
Окно метрик открывается на событии `WARMUP + 1`, поэтому у холодного прогона
в окне 50 000 событий, а у прогретого — 45 000. Абсолютный `wall`
сравнивать нельзя: окна разной длины. Сравнение идёт по
`throughput_window` (событий/с),
`cpu_us_per_event` и `gc_ms_per_1k_events`:

| WARMUP | событий в окне | throughput_window, соб/с | CV | cpu_us/событие | CPU окна, мс | gc_ms/1k | wall, мс | CV wall | прогонов |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 0 | 50 000 | 44 225.5 | 1.3% | 41.40 | 2 070 | 0.080 | 1 130.6 | 1.3% | 7/7 |
| 5 000 | 45 000 | **46 479.2** | 0.6% | **35.11** | 1 580 | **0.044** | **968.2** | 0.6% | 7/7 |

Исправленный вывод: по **нормированной пропускной способности** прогрев
даёт **+5.1%** (44.2 → 46.5 тыс. событий/с), по **CPU на событие −15.2%**
(41.4 → 35.1 µs), по **GC на 1k событий −45%** (0.080 → 0.044 мс).
Абсолютный `wall` снизился на 14.4%, но это в основном следствие меньшего окна
(45 000 против 50 000 событий): прежние «−11.5% wall» из старой версии
этого раздела были ровно эффектом меньшего окна, а не ускорением на 11.5%.
Остальное — реальный прогрев JIT/GC: он виден в `cpu_us_per_event`, но
не в пропускной способности, которая укладывается в 5%.

### 8.4 Tuned s2: THREADS=50 и virtual

> **N и WARMUP различаются у naive и tuned.** В финальной матрице
> tuned s2 выполняется с `N=5000`, `WARMUP=500` (10%), а naive s2 — с `N=1000`,
> `WARMUP=100`. Сравнивается установившаяся пропускная способность
> (`throughput_window`), а не абсолютный `wall`: окна и число событий
> разные. Таблица ниже — старый пилот при `N=1000`, `WARMUP=0`; она
> сохранена только как история и не является финальным сравнением.

1 000 апдейтов, `DB_DELAY_MS=50`, `CONCURRENCY=50`, 3 прогона на строку,
`lost=0`, `duplicates=0`:

| Бот | THREADS | DB_POOL | медиана tput, апд/с | медиана wall, мс | CV tput |
|---|---|---:|---:|---:|---:|
| TelegramBots | 50 | 50 | 815.7 | 1 087.7 | 0.6% |
| TelegramBots | virtual | 0 | **3 535.3** | 147.0 | 1.4% |
| pengrad | 50 | 50 | 882.5 | 1 083.6 | 0.6% |
| pengrad | virtual | 0 | **5 361.7** | 131.5 | 1.7% |
| baseline (для контекста) | 50 | 50 | 899.0 | 1 083.3 | — |
| baseline (для контекста) | virtual | 0 | 5 433–5 618 | 163–170 | — |

Для `THREADS=50` теоретический потолок — `50 / 0.05 = 1 000` апдейтов/с;
фактические 816–883 — это 82–88% потолка (остальное — стоимость 1 000
`sendMessage` и границ батчей). Виртуальные потоки с `DB_POOL=0` снимают
ограничение сна, но ограничены не 50 мс, а стоимостью отправки:
1 000 синхронных `sendMessage` занимают ~80–100 мс даже при
`CONCURRENCY=200`, отсюда 3.5–5.4 тыс. апдейтов/с, а не 20 тыс. Если
оставить `DB_POOL=50` для виртуальных потоков, получится ~850–925 апдейтов/с — тот же
узкий участок, что и с фиксированными 50.

Отдельно про pengrad и синхронную отправку с виртуальными потоками: при
`CONCURRENCY=50` мок видит `bot_opened=51` (50 соединений отправки + один
long-poll) и `max_active=52` с учётом управляющего запроса; при `CONCURRENCY=200` —
201/202. Это подтверждает, что `Semaphore(CONCURRENCY)` + `ConnectionPool`
действительно ограничивают sync-путь, в отличие от baseline virtual без
ограничения: 722–841 соединение бота. TelegramBots с `executeAsync().get()` даёт
те же 51/52 через Dispatcher.

### 8.5 Telebof: накладные расходы записывающего фильтра

Микробенчмарк: тот же бот, s1a, 50 000 апдейтов, `numThreads=2`, без
отправок; 7 прогонов с `TELEBOF_FILTER=off` и 7 с `on`.

| Вариант | медиана wall, мс | CV wall | медиана CPU, мс | CV CPU |
|---|---:|---:|---:|---:|
| фильтр off | 1 057.4 | 0.9% | 1 730 | 2.2% |
| фильтр on | 1 065.3 | 0.5% | 1 760 | 2.2% |
| разница | **+0.75%** | — | **+1.7%** | — |

То есть записывающий фильтр (`IdentityHashMap` + рефлексия по
`Filter.update`) стоит менее 1% wall и ~2% CPU на нагрузке, похожей на s1a.
В s1a он теперь не используется: регистрируются тривиальные фильтры и
локальный счётчик; в s1b/s2 он остаётся для корреляции `update_id`.

### 8.6 Runner: серия 3×s1b для каждого бота

`python3 runner/runner.py run --matrix runner/matrix-acceptance.json`
(12 прогонов, свежий мок и JVM для каждого, пауза 3 с, пиннинг).
Артефакты: `results/20261204-030256/`.

| Бот | Валидных | медиана tput, апд/с | медиана wall, мс | медиана CPU, мс | Невалидных |
|---|---:|---:|---:|---:|---|
| baseline | 3/3 | 15 038 | 305.7 | 2 970 | 0 |
| TelegramBots | 3/3 | 6 301 | 656.0 | 2 390 | 0 |
| pengrad | 3/3 | 6 878 | 675.2 | 1 480 | 0 |
| Telebof naive | **0/3** | — | — | — | 3/3 (таймаут, lost 21/35/412, dup 19/35/412) |

Результат: 9/12 валидных, 3/12 (25%) невалидных; вся доля — Telebof naive.
Невалидные прогоны сохраняются и помечаются `valid=false`; они исключаются из
статистики производительности. Runner корректно пометил группу Telebof
как `no valid`, а не как «стабильную» с нулём.

### 8.7 Telebof: отдельные эксперименты

**Обновление 2026-12-04:** установлен JDK 25.0.5.1, эксперимент выполнен.
`useVirtualThread(true)` на JDK 25 **не зависает** (JEP 491): s1a 50 000 —
3/3 валидных, ~48 тыс. апдейтов/с; s1b N=5000 и s2 N=1000 завершаются, но
остаются невалидными из-за гонки на `Request.Builder` (lost 289–349 / dup
241–283 на 5000; lost 45–79 / dup 43–75 на 1000). То есть зависание ушло, но
гонка осталась. Это полный результат на JDK 25.

30 прогонов `numThreads=1` в s1b: 22/30 валидных, 8/30 (26.7%)
невалидных (4 — только дубли, 4 — таймаут с lost/errors).

### 8.8 Нормированные метрики и финальная матрица

С 2026-12-04 `bot-common/Metrics` пишет `events_in_window`,
`sends_in_window`, `throughput_window`, `cpu_us_per_event`,
`gc_ms_per_1k_events` и `alloc_bytes_per_event` (через
`ThreadMXBean.getTotalThreadAllocatedBytes()`); `runner summarize`
агрегирует те же величины и сравнивает группы по ним, а не по абсолютному
`wall`. Для cold/warm и naive/tuned окна разной длины, поэтому старые
проценты `wall` больше не используются. `heap_peak`/`rss_peak` при
`-Xms2g -Xmx2g` остаются только метаданными; для памяти сравнивается
`alloc_bytes_per_event`, а мини-серия `mem256` фиксирует OOM отдельным
статусом.

Финальная матрица — `runner/matrix-final.json` (553 прогона): s1a 50 000,
cold/warm; s1b `N=50000` и `N=5000` (Telebof: 5 и 30 прогонов), s2 naive
`N=1000, WARMUP=100`, tuned `N=500/2000/5000` с `WARMUP=10%`; s3
sync/async/tuned с 0/30 мс, runs=5; отдельная мини-серия `mem256`
(`-Xms256m -Xmx256m`) для s1b и s3 async d30.
Preflight runner требует governor `performance`, отсутствия посторонних
процессов `java` и пишет температуру/частоту в метаданные. Для Telebof
`summary.md` всегда помечает строки `survivor-only (invalid X%)`.

### 8.9 Финальная серия (2026-12-04)

Артефакты: `results/20261204-041344/` (`summary.md`, `summary.csv`,
`PROGRESS.md`) и `analysis/en/` и `analysis/ru/` (`CLAIMS.md`, `plots/`). Матрица —
`runner/matrix-final.json`, 553 прогона: 492 валидных, 61 невалидный
(11.0%). Все невалидные — Telebof naive: s1b `tt1` 21/30 при N=5000 и 0/5
при N=50000, `tt2` 0/30 и 0/5; s2 naive 0/7. OOM не зафиксирован ни в одной
серии, включая `mem256` (`-Xms256m -Xmx256m`). Ранний выход runner
сработал в 59 прогонах. Среди валидных групп нет групп с CV > 10%;
невалидные группы помечены `no valid`/`unstable`.

**Обновление:** JDK 25 был установлен позже; виртуальные потоки Telebof проверены
отдельно (см. §8.7). s3 sync d0 на 5 000 отправках —
холодный старт; в установившемся режиме (50 000, `WARMUP=5000`) TelegramBots 24.3 тыс.
сообщений/с против 28.8 тыс. у pengrad. Анализ — `docs/S3_D0_ANALYSIS.md`.
