# Стенд для бенчмарков

> English version: [README.md](README.md)

Стенд для бенчмарков библиотек Java Telegram Bot API:
TelegramBots 10.4.0, pengrad/java-telegram-bot-api 10.4.0, Telebof 2.3.0.

Этот репозиторий содержит генератор корпусов, валидаторы, mock-сервер,
утилиту калибровки, модуль воспроизведения гонки Telebof и бенчмарк-ботов.
Runner и анализ не включены как отдельные модули; результаты приёмки
и анализ находятся в `docs/BOTS_REPORT.md` и `docs/TELEBOF_RACE.md`.
Полный индекс документации см. в [`docs/README.md`](docs/README.md).

Сопутствующий стенд, приближенный к production (webhook, TLS/HTTP2, файлы и HTTP 429),
находится в [`../bench-prod/`](../bench-prod/README.md).

## Модули

| Модуль | Назначение |
|---|---|
| `corpus-gen` | детерминированный генератор `corpus-<N>.jsonl` + `.meta.json` |
| `corpus-validate-common` | общий каркас валидации (эталон на Gson + нейтральные view-модели) |
| `corpus-validate-telegrambots` | `validate` для TelegramBots / Jackson 3 |
| `corpus-validate-pengrad` | `validate` для pengrad / Gson |
| `corpus-validate-telebof` | `validate` для Telebof / Gson |
| `mock-server` | Netty Bot API + control API + метрики |
| `mock-calibrate` | внешний генератор нагрузки для калибровки mock-сервера |
| `repro-telebof-race` | минимальное воспроизведение гонки `Request.Builder` в Telebof 2.3.0 |
| `bot-common` | общие `UpdateView`, обработчик, конфигурация из env, метрики, завершение работы |
| `bot-baseline` | базовый вариант на `java.net.http.HttpClient` + Jackson |
| `bot-telegrambots` | наивный бот на TelegramBots 10.4.0 |
| `bot-pengrad` | наивный бот на pengrad 10.4.0 |
| `bot-telebof` | наивный/настроенный бот на Telebof 2.3.0 |
| `runner` | runner на стандартной библиотеке Python для матрицы запусков и агрегации (`docs/RUNNER.md`) |

## Требования

- JDK 21 (`options.release = 21`). Gradle 8.13 также должен работать на JDK 21;
  задайте `JAVA_HOME`, если ваш JDK по умолчанию новее.
- Linux с нативным epoll (при недоступности автоматический откат на NIO).
- Gradle wrapper 8.13 уже есть в репозитории.
- Версии библиотек закреплены точно. Версии остальных зависимостей —
  стабильные релизы (Netty 4.1.115.Final, HdrHistogram 2.1.12,
  JUnit 5.11.4, Gson 2.11.0).

## Сборка

```bash
cd bench
./gradlew build
```

`build` компилирует все модули и запускает unit-тесты `corpus-gen` и
`mock-server`.

## Генерация корпуса

```bash
./gradlew :corpus-gen:installDist
corpus-gen/build/install/corpus-gen/bin/corpus-gen \
  --seed 42 --count 50000 --out corpus/corpus-50000.jsonl
```

CLI:

| Опция | По умолчанию | Значение |
|---|---:|---|
| `--seed` | `42` | seed для `java.util.Random` |
| `--count` | `50000` | количество обновлений |
| `--out` | `corpus-<N>.jsonl` | путь к JSONL |
| `--share-message` | `0.60` | доля обычных `message` |
| `--share-reply` | `0.15` | доля `message` с `reply_to_message` |
| `--share-callback` | `0.10` | доля `callback_query` |
| `--share-command` | `0.10` | доля команд `/cmd1..20` |
| `--share-edited` | `0.05` | доля `edited_message` |
| `--profile` | `full` | `full` или `messages` (только верхнеуровневый `message`; удобно для smoke-ботов) |

Рядом записываются метаданные: `corpus-50000.meta.json`. Они включают seed,
count, SHA-256 файла, `sizeBytes`, `avgBytes`, `p50Bytes`, `p95Bytes`,
`maxBytes`, распределение по типам, а также общее число сущностей и команд.

### Формат корпуса

- Один `Update` Bot API на строку, без pretty-printing.
- `update_id` начинается с `1_000_000` и строго возрастает без пропусков.
- Текст длиной 300–4000 символов (кроме коротких команд); латиница, кириллица,
  эмодзи (суррогатные пары), переводы строк.
- `entities[].offset/length` заданы в кодовых единицах UTF-16, как в Telegram.
- Около 5000 чатов: положительный `chat.id` для private, отрицательный для
  group/supergroup. Распределение по чатам близко к закону Ципфа.
- `from.id` берётся из ~5000 пользователей.
- Только поля схемы Bot API; неизвестных полей нет.
- Текст обычных сообщений начинается с `u<update_id>:`. Команды выглядят как
  `/cmdN u<update_id>: ...`, чтобы smoke-бот, эхом возвращающий текст,
  сохранял префикс корреляции.

Детерминизм проверяется тестом: два запуска с одним и тем же seed дают
одинаковый SHA-256.

## Валидация

```bash
./gradlew validateAll -Pcorpus=corpus/corpus-50000.jsonl
# или по отдельности:
./gradlew :corpus-validate-telegrambots:validate -Pcorpus=corpus/corpus-50000.jsonl
./gradlew :corpus-validate-pengrad:validate      -Pcorpus=corpus/corpus-50000.jsonl
./gradlew :corpus-validate-telebof:validate      -Pcorpus=corpus/corpus-50000.jsonl
```

Каждая задача:

- читает каждую строку и десериализует её моделью своей библиотеки;
- сравнивает число обновлений с числом строк;
- на выборке (по умолчанию 1000) независимо разбирает JSON с помощью Gson и проверяет
  `update_id`, длину текста, число сущностей, а также наличие и содержимое
  `reply_to_message` / `callback_query`;
- печатает строку таблицы
  `library × updates × errors × deserialize_ms × total_ms × sample_errors`
  и `VALIDATE_ROW ...` для машинного сбора.

Задача завершается с ошибкой при наличии ошибок десериализации или несовпадений
на выборке.

## Mock-сервер

```bash
./gradlew :mock-server:installDist
mock-server/build/install/mock-server/bin/mock-server \
  --port=8080 \
  --corpus=corpus/corpus-50000.jsonl \
  --event-loops=4 \
  --hold-max-seconds=1
```

CLI/env:

| CLI | Env | По умолчанию |
|---|---|---:|
| `--port` | `MOCK_PORT` | `8080` |
| `--corpus` | `MOCK_CORPUS` | `corpus/corpus-50000.jsonl` |
| `--event-loops` | `MOCK_EVENT_LOOPS` | `4` |
| `--hold-max-seconds` | `MOCK_HOLD_MAX_SECONDS` | `0` (без ограничения) |
| `--host` | `MOCK_HOST` | `0.0.0.0` |

`MOCK_DEBUG=1` включает диагностический лог запросов (не используйте его
при нагрузочных запусках).

Mock-сервер:

- загружает JSONL в `byte[][]` при старте;
- собирает ответ `getUpdates` через `CompositeByteBuf` из заранее подготовленных
  байтов, без повторной сериализации;
- использует epoll на Linux, иначе NIO;
- не выполняет `Thread.sleep` или блокирующие вызовы в event loop; задержки
  `sendMessage` и long-poll реализованы таймерами event loop.

### Bot API

Путь: `POST /bot<token>/<method>`, имя метода без учёта регистра.
Поддерживаются и `application/json`, и `application/x-www-form-urlencoded`.

| Метод | Ответ |
|---|---|
| `getMe` | `{"ok":true,"result":{User}}` |
| `deleteWebhook`, `setWebhook`, `setMyCommands`, `deleteMyCommands`, `setMyDescription`, `setMyName`, `setMyProfilePhoto`, `setChatMenuButton` | `{"ok":true,"result":true}` |
| `getUpdates` | `{"ok":true,"result":[Update,...]}` |
| `sendMessage` | корректный `Message`, отражающий `chat_id`/`text` |
| неизвестный метод | HTTP 404 `{"ok":false,"error_code":404,"description":"Not Found"}` |
| ошибка разбора запроса | HTTP 400 в формате Telegram, `protocolErrors++` |

Семантика `getUpdates`:

- `offset` подтверждает все обновления с `update_id < offset`;
- `offset=-1` → пустой результат, состояние не меняется;
- `limit` — по умолчанию 100, максимум 100;
- `timeout` — long polling: если обновлений нет, запрос удерживается до
  `min(timeout, --hold-max-seconds)` и возвращает пустой массив; при появлении
  данных (смене сценария) ожидающие запросы пробуждаются;
- после завершения сценария пустые запросы `getUpdates` отвечают сразу.

`sendMessage`:

- `sendMessageDelayMs` — задержка ответа через таймер event loop;
- `retryAfterRatio` — доля запросов, получающих HTTP 429 с
  `parameters.retry_after`;
- `message_id` монотонно возрастает;
- `date` — текущая Unix-секунда;
- `chat.type` — `private` при `id >= 0`, иначе `group`.

Корреляция: mock ищет `u<update_id>:` в первых 64 символах текста
`sendMessage`. Обычные сообщения начинаются с этого префикса; команды
выглядят как `/cmdN u<id>: ...`. Если префикса нет, ответ считается обычным
`sendMessage` (сценарий s3).

### Control API

Все ответы — JSON. Запросы control API не включаются в `requests.by_method` и не
считаются трафиком Bot API.

```bash
# сбросить состояние и метрики
curl -X POST http://127.0.0.1:8080/_control/reset

# сценарий s1: отдать первые 50000 обновлений
# warmupUpdates исключает первые N update_id из пропускной способности и задержек
curl -X POST http://127.0.0.1:8080/_control/scenario \
  -H 'Content-Type: application/json' \
  -d '{"name":"s1","updates":50000,"expectedSends":50000,"warmupUpdates":5000,"holdMaxSeconds":1}'

# сценарий s3: без обновлений, ждать 2000 sendMessage
curl -X POST http://127.0.0.1:8080/_control/scenario \
  -H 'Content-Type: application/json' \
  -d '{"name":"s3","updates":0,"expectedSends":2000,"holdMaxSeconds":1}'

# текущие метрики
curl http://127.0.0.1:8080/_control/stats

# блокирующее ожидание завершения (возвращает completed=false по таймауту)
curl 'http://127.0.0.1:8080/_control/await?timeoutSec=60'

# вариант без sendMessage: бот сообщает, сколько обработал
curl -X POST http://127.0.0.1:8080/_control/done \
  -H 'Content-Type: application/json' -d '{"handled":50000}'

# подробный CSV-лог
curl 'http://127.0.0.1:8080/_control/dump?path=/tmp/run.csv'
```

Сценарий считается завершённым, когда:

- все `updates` получили хотя бы один уникальный коррелированный ответ
  (`unique_replied == updates`), или
- для s3 (без обновлений) накоплено `expectedSends` успешных вызовов `sendMessage`, или
- получен `/_control/done`.

Для сценариев с обновлениями `expectedSends` больше не завершает запуск:
иначе дубликаты могли бы дать `completed=true` при `lost>0`. `warmupUpdates`
исключает первые N `update_id` из пропускной способности `window_*` и из
гистограммы задержек; счётчики (`unique_replied`, `lost`, `duplicates`)
по-прежнему включают прогрев.

`/_control/dump` записывает CSV:

```text
update_id,t_delivered_ns,t_first_reply_ns,deliveries,replies
```

Время в наносекундах относительно начала запуска; `-1` означает «событие
не произошло».

### Метрики

`/_control/stats` содержит:

- `counts`: `updates`, `delivered_unique`, `unique_replied`, `lost`,
  `duplicates`, `redeliveries`, `updates_redelivered`, `send_messages`,
  `send_attempts`, `uncorrelated_sends`, `done_handled`;
- `time`: первая/последняя доставка, первый/последний ответ, длительности,
  пропускная способность на интервалах `[first delivery, last reply]` и
  `[first delivery, last delivery]`;
- `latency_ns` / `latency_ms`: HdrHistogram p50/p90/p95/p99/max;
- `requests`: всего, по методам, по регистру пути (`lower/upper/mixed`),
  `protocol_errors`, версии HTTP;
- `connections`: `opened`, `bot_opened`, `active`, `max_active`,
  `max_in_flight`, `requests_per_connection`,
  `bot_requests_per_connection`;
- `bytes`: входящие/исходящие;
- `server`: транспорт, event loop, порт, корпус, базовый update id.

Всё время используется из `System.nanoTime()` mock-сервера.

## Калибровка

```bash
./gradlew :mock-calibrate:installDist
# mock уже запущен, например на 18080
mock-calibrate/build/install/mock-calibrate/bin/mock-calibrate \
  --url=http://127.0.0.1:18080 --mode=sendMessage \
  --connections=128 --duration=10 --warmup=2 --mock-pid=<pid>

mock-calibrate/build/install/mock-calibrate/bin/mock-calibrate \
  --url=http://127.0.0.1:18080 --mode=getUpdates \
  --connections=128 --duration=10 --warmup=2 --mock-pid=<pid>
```

Или одной командой:

```bash
scripts/calibrate.sh
```

Калибровка `getUpdates` использует `offset=0&limit=100&timeout=0`, поэтому
ответ всегда содержит первые 100 обновлений. RPS умножается на 100 для
оценки «updates/s».

## Smoke-приёмка

```bash
scripts/generate-corpora.sh
scripts/acceptance-smoke.sh
```

Скрипт собирает `smoke/`, запускает mock на 8080 и выполняет:

- запуск всех трёх библиотек;
- `handler200`;
- `async2000` с `sendMessageDelayMs=20`;
- s1 на 50 000 обновлениях только с сообщениями с TelegramBots (`mode=custom`,
  `threads=128`).

Подробные результаты — в `docs/MOCK_REPORT.md`.

## Боты

```bash
./gradlew :bot-baseline:installDist :bot-telegrambots:installDist \
          :bot-pengrad:installDist :bot-telebof:installDist \
          :repro-telebof-race:installDist
```

Боты читают конфигурацию из env (`MOCK_URL`, `TOKEN`, `SCENARIO`,
`DB_DELAY_MS`, `EXPECTED`, `SEND_COUNT`, `SEND_MODE`, `MODE`, `THREADS`,
`EXECUTOR`, `CONCURRENCY`, `DB_POOL`, `WARMUP`, `METRICS_OUT`) и
используют общий обработчик `bot-common`. `MODE=tuned` для TelegramBots,
pengrad и baseline описан в `docs/TUNING_RULES.md`; для Telebof tuned — это
`numThreads=1` с `tuned_supported=false`. Приёмка, таблицы bot × scenario,
метрики JVM и расхождения — в `docs/BOTS_REPORT.md`.
Воспроизведение и смягчение гонки Telebof — в `docs/TELEBOF_RACE.md`.

## Воспроизведение гонки Telebof

```bash
scripts/repro-telebof-race.sh [output-dir]
```

Скрипт выполняет 20 000 вызовов `sendMessage` на 2/4/16 потоках (только отправка,
плотный polling и long polling на 2 с) для Telebof, pengrad и TelegramBots.
По умолчанию он записывает логи и `results.txt` в
`results/repro-telebof-race/<timestamp>/`; в этом репозитории хранятся только
сводки, а сырые артефакты отдельных запусков не сохраняются в git. Числа
варьируются от запуска к запуску; в статье используется диапазон, см.
`docs/TELEBOF_RACE.md` §3.4.

## Ограничения

- Smoke-приложения из `smoke/` обрабатывают только верхнеуровневый `message`;
  поэтому для них используется профиль `messages`. Полный смешанный корпус
  проверяется валидаторами.
- `callback_query` и `edited_message` игнорируются smoke-ботами; s1 без потерь
  на смешанном корпусе требует бота, который их обрабатывает.
- В Telebof 2.3.0 есть гонка в `Api.Request.Builder` при конкурентном
  `sendMessage`: даже 2 потока могут дублировать/терять текст. Это
  проблема библиотеки; воспроизведение, числа и смягчение — в
  `docs/TELEBOF_RACE.md`, а результаты ботов — в `docs/BOTS_REPORT.md`.
- Mock не генерирует новые обновления во время запуска; «появление данных»
  реализуется через смену/сброс сценария.
- HTTP/1.1, без TLS; HTTP/2 не согласуется.
