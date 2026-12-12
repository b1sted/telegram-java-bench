# bench-prod: бенчмарк, приближенный к production, для w1..w5

> English version: [README.md](README.md)

`bench-prod` расширяет исходный стенд [`bench/`](../bench/) серверами webhook,
TLS, HTTP/2, передачей файлов и стратегиями 429. Runner оркестрирует
`prod-mock` и ботов `webhook-*` / `prod-*`; модуль анализа строит
академические графики и `CLAIMS.md`.

Опубликованная итоговая матрица содержит **689 запусков, 654 валидных** для
четырёх ботов (`baseline`, TelegramBots 10.4.0, pengrad 10.4.0, Telebof 2.3.0),
четырёх webhook-движков и серий w1..w5. Корневой [`README.md`](../README.md)
объединяет эту серию с бенчмарком long polling.

Сценарии:

| Сценарий | Путь | Что измеряется |
|---|---|---|
| `w1` | webhook | пропускная способность webhook и работоспособность ACK |
| `w2` | webhook | задержка ACK, потери и дубликаты |
| `w3` | outbound | HTTP/1.1 против HTTPS/1.1 против HTTPS/H2 |
| `w4` | webhook + files | `getFile`/скачивание и загрузка через `sendDocument` |
| `w5` | outbound | стратегии 429 `none` / `reactive` / `proactive` |

## Модули

| Модуль | Назначение |
|---|---|
| `prod-mock` | Netty mock с webhook-пушером, TLS/ALPN, файловыми эндпоинтами и глобальным/початовым лимитером 429 |
| `prod-calibrate` | фиктивная цель webhook для калибровки `WebhookPusher` |
| `prod-common` | общие webhook-серверы (Javalin, Tomcat, Netty), ограничение частоты, файлы, метрики |
| `webhook-baseline` | webhook-бот на `java.net.http.HttpClient` + Jackson |
| `webhook-telegrambots` | webhook-бот на TelegramBots 10.4.0 |
| `webhook-pengrad` | webhook-бот на pengrad 10.4.0 |
| `webhook-telebof` | webhook-бот на Telebof 2.3.0 (только Javalin) |
| `prod-baseline` | исходящий бот на `java.net.http.HttpClient` + Jackson |
| `prod-telegrambots` | исходящий бот на TelegramBots 10.4.0 |
| `prod-pengrad` | исходящий бот на pengrad 10.4.0 |
| `prod-telebof` | исходящий бот на Telebof 2.3.0 |
| `runner` | runner на стандартной библиотеке Python, матрицы и агрегация |
| `analysis` | таблицы, утверждения и графики для публикации (`en/`, `ru/`) |

## Требования

- JDK 21 для сборки Gradle. Runner использует `java` из `PATH`, если только
  запись матрицы не задаёт `jdk` (или не экспортирован `PROD_JAVA_HOME`).
- Python 3.11+ для runner. Для анализа дополнительно нужны
  `matplotlib`, `numpy` и `pandas`; закреплённые версии — в
  [`analysis/requirements.txt`](analysis/requirements.txt).
- Linux с `taskset` и CPU-губернатором `performance` для сопоставимых
  абсолютных чисел. Runner отказывается запускаться при другом губернаторе,
  если не передан `--allow-powersave`.
- Генератор корпусов из `../bench/` и Gradle wrapper в этом каталоге.

## Сборка

```bash
cd bench-prod
JAVA_HOME=/path/to/jdk-21 ./gradlew build installDist
```

Это собирает `prod-mock`, `prod-calibrate`, `prod-common`, четыре webhook-бота
и четыре исходящих бота.

## Сертификаты

Сгенерированные TLS-материалы игнорируются git. Создайте локальный CA, серверный
сертификат для `127.0.0.1`/`localhost` и PKCS#12 truststore:

```bash
cd bench-prod
scripts/gen-certs.sh
```

Пароль truststore по умолчанию: `changeit` (переопределяется через `CERT_STORE_PASS`).
Runner добавляет эти JVM-опции боту при `tls: true`:

```text
-Djavax.net.ssl.trustStore=certs/truststore.p12
-Djavax.net.ssl.trustStorePassword=changeit
-Djavax.net.ssl.trustStoreType=PKCS12
```

## Корпус

Mock-серверу нужен последовательный JSONL-корпус. Сгенерируйте его существующим
модулем `bench/corpus-gen`, записывая в `bench-prod/corpus/`:

```bash
cd bench
JAVA_HOME=/path/to/jdk-21 ./gradlew :corpus-gen:installDist -q
mkdir -p ../bench-prod/corpus
corpus-gen/build/install/corpus-gen/bin/corpus-gen \
  --seed 42 --count 50000 --out ../bench-prod/corpus/corpus-50000.jsonl
```

Матрицы используют `corpus/corpus-50000.jsonl` относительно `bench-prod/`.
Runner также принимает `--corpus /path/to/corpus.jsonl`.

## Калибровка

Откалибруйте webhook-пушер на фиктивной цели в `prod-calibrate` с тем же
разделением P/E-ядер, что и у runner:

```bash
cd bench-prod
python3 runner/runner.py calibrate-webhook \
  --corpus corpus/corpus-50000.jsonl \
  --connections 128 --duration 10 --scenario-updates 50000
```

Mock работает на E-ядрах (`12-19`), а генератор нагрузки — на P-ядрах
(`0-11`). Добавьте `--tls` для калибровки контрольного пути TLS/HTTP1.1. Вывод
записывается в `results/webhook-calibration/calibration.md` и по умолчанию в
`results/calibration-webhook.txt`.

`WebhookPusher` держит пул из `webhook_concurrency` keep-alive соединений
HTTP/1.1 и никогда не открывает соединение на каждый POST. На эталонном хосте
пушер достигает около 61k req/s при 16–128 соединениях против фиктивной цели,
поэтому `w1`/`w2` измеряют бота, а не генератор нагрузки. Итоговая матрица
использует 64 соединения для `w1`, 32 для `w2`, 10k обновлений и прогрев 1k.

## Запуск

Быстрая smoke-матрица (все w1..w5, один запуск на точку):

```bash
cd bench-prod
python3 runner/runner.py run \
  --matrix runner/matrix-prod-smoke.json \
  --allow-powersave
```

Полная матрица для статьи (5 запусков на точку, серии по
engine/library/TLS/file/heap/429):

```bash
python3 runner/runner.py run \
  --matrix runner/matrix-prod-final.json \
  --results results
```

Продолжить прерванную серию:

```bash
python3 runner/runner.py run \
  --matrix runner/matrix-prod-final.json --resume
```

Полезные флаги: `--only w3` (фильтр по подстроке), `--no-pin`, `--allow-java`,
`--allow-powersave`, `--corpus`, `--pause`, `--redo-invalid`.

### Исправленная сборка pengrad / `getFileStream()` (w4)

Опубликованный адаптер `pengrad` скомпилирован против 10.4.0. Чтобы сравнить
API `getFileStream(File)` исправленной библиотеки, не меняя эту базовую версию,
соберите второй install-дистрибутив с исправленным jar:

```bash
# 1. Собрать jar исправленной библиотеки (в рабочей копии java-telegram-bot-api)
(cd ~/src/java-telegram-bot-api && ./gradlew :library:jar)

# 2. Создать prod-pengrad/build/install/prod-pengrad-fixed
cd bench-prod
./gradlew :prod-pengrad:installFixedDist
```

`installFixedDist` по умолчанию использует
`~/src/java-telegram-bot-api/library/build/libs/library.jar`.
Переопределите его через `-PpengradFixedJar=/path/to/library.jar` или
переменную окружения `PENGRAD_FIXED_JAR`.

Runner предоставляет второй дистрибутив как бота `pengrad-fixed`. Его
`file_mode` поддерживает три пути скачивания:

| `file_mode` | pengrad API |
|---|---|
| `bytes` | `getFileContent(File)` — полный `byte[]` |
| `stream` | `getFullFilePath()` + ручное потоковое чтение через OkHttp |
| `stream-api` | `getFileStream(File)` — исправленный потоковый API |

Адаптер по-прежнему скомпилирован против 10.4.0, поэтому `stream-api` ищет
`getFileStream(File)` через рефлексию; он быстро завершается с понятным
сообщением, если jar в дистрибутиве его не содержит.

Запустите отдельное сравнение на 20 MB (baseline `pengrad` + исправленный
`pengrad-fixed`, 3 запуска на точку):

```bash
python3 runner/runner.py run \
  --matrix runner/matrix-prod-w4-stream-api.json \
  --allow-powersave --allow-java
```

### Поля матрицы

Общие поля:

```json
{"bot": "baseline", "mode": "prod", "scenario": "w1",
 "threads": 16, "updates": 10000, "warmup": 1000,
 "webhook_concurrency": 64, "runs": 5}
```

- `bot`: `baseline`, `telegrambots`, `pengrad`, `pengrad-fixed`, `telebof`.
  Runner выбирает `webhook-<bot>` для `w1`/`w2` и `prod-<bot>` для
  `w3`/`w4`/`w5`.
- `scenario`: `w1`..`w5`.
- `tls`, `http_protocol`: `h1` или `h2`. `h2` требует `tls: true`.
- `webhook_engine`: `javalin`, `tomcat`, `tomcat-vt`, `netty`. TelegramBots
  использует собственный сервер; Telebof поддерживает только Javalin.
- `webhook_ack_mode`: `sync`, `async`, `reply`.
- `webhook_threads`: `same` (по умолчанию, повторно использует `threads`),
  `default` (оставить собственный пул Javalin/Jetty без изменений) или
  положительное целое число.
- `webhook_concurrency`, `webhook_target_rps`, `secret_token`.
- `file_op`: `none`, `download`, `upload`; `file_size_bytes`, `file_mode`
  (`stream`, `bytes` или `stream-api` для исправленной сборки pengrad).
- `rate_limit_mode`: `none`, `reactive`, `proactive`; `rate_global`,
  `rate_per_chat` (проактивные бакеты на стороне бота);
  `rate_limit_global_mock`, `rate_limit_per_chat_mock`, `rate_limit_burst`,
  `rate_limit_burst_global`, `rate_limit_burst_per_chat`, `retry_after_sec`
  (политика 429 на стороне mock). Два новых поля burst переопределяют устаревшее
  `rate_limit_burst` отдельно для глобального бакета и бакета на чат.
- `send_count`, `send_mode` (`sync`/`async`), `concurrency`,
  `max_requests_per_host` (необязательное переопределение диспетчера OkHttp),
  `db_pool`, `delay_ms`, `mock_send_delay_ms`, `java_opts`, `tag`, `jdk`,
  `timeout_sec`, `timeout_factor`.

Runner записывает `results/<timestamp>/<run-name>/run.json` плюс `metrics.json`,
`gc.log`, `dump.csv`, `bot.log` и `mock.log`. `matrix.json`, `host.json` и
`PROGRESS.md` хранятся в корне серии.

### Правила валидности

- `w1`: `webhook_errors == 0`, `webhook_non_200 == 0`,
  `webhook_ack_ok == updates`, `errors == 0`, код выхода 0.
- `w2`: проверки w1 плюс `lost == 0`, `duplicates == 0`,
  `unique_replied == updates`.
- `w3`: `send_messages == send_count`, `errors == 0`, завершён, код выхода 0,
  и ожидаемая версия HTTP (`HTTP/2` для `h2`, иначе `HTTP/1.1`)
  преобладает в `stats.requests.http_versions`.
- `w4`: `errors == 0`, завершён, код выхода 0, и
  `bytes_downloaded`/`bytes_uploaded` равно `file_size_bytes * updates`.
- `w5`: `reactive`/`proactive` требуют `send_messages == send_count` и
  `errors == 0`. `none` сохраняется как валидная диагностика уровня потерь; его
  `loss`, `rate_limited_429` и число доставленных записываются, не проваливая
  серию.

Невалидные запуски сохраняются с `valid: false` и `invalid_reasons` и
исключаются анализом из статистики производительности.

### Замечания перед запуском

- `w3` использует 20k отправок и прогрев 2k для `delay=0`, а также 10k отправок
  с прогревом 1k для `delay=30 ms`, при конкурентности 5 и 64. Более ранняя
  точка 2.6k msg/s HTTPS/H2 была в основном холодным стартом: с большим окном
  тот же клиент достигает около 13k msg/s. H2 остаётся медленнее HTTP/1.1,
  потому что и `java.net.http.HttpClient`, и OkHttp мультиплексируют все потоки
  через одно TLS-соединение, которое обслуживается одним event loop Netty; это
  реальное ограничение одного соединения, а не отсутствующее окно управления
  потоком. Mock теперь объявляет окно потока 1 MiB, 1024 конкурентных потока и
  список заголовков 64 KiB и корректно считает соединения H2.
- Загрузки `w4` выполняются с 32 потоками обработчика для 100 KB/5 MB и 16
  потоками для 20 MB, поэтому `bytes` и `stream` перекрываются, а не
  обрабатывают по одному файлу за раз. При 20 MB это заставляет `bytes`
  достигать пика около heap в 512 MiB и создавать заметное давление на GC,
  тогда как `stream` остаётся небольшим.
- Ожидается, что Telebof 2.3.0 будет терять или дублировать обновления при
  многопоточном webhook (гонка в upstream #21). Runner ограничивает таймауты
  webhook `telebof` до 90 с (`w1`/`w2`) или 120 с (`w4`) и добавляет
  `telebof_race_expected` в `invalid_reasons`, чтобы эти точки не упирались в
  общий 5-минутный таймаут.

### Изоляция CPU

Runner использует то же разделение, что и `bench/`: бот на P-ядрах `0-11`,
mock и runner на E-ядрах `12-19`, применяемое через `taskset` и
`sched_setaffinity`. Матрица может переопределить разделение через `cpu.bot` /
`cpu.system`.

## Результаты и доказательства

Опубликованная серия — `results/20261205-144354` (689 запусков, 654 валидных,
148 групп). В `main` хранятся:

- `results/20261205-144354/{summary.md,matrix.json,host.json}`;
- сырые `results/20261205-144354/*/run.json` для всех 689 запусков;
- сгенерированные таблицы и графики в `analysis/en/` и `analysis/ru/`;
- итоговая и smoke-матрицы в `runner/`.

Пофайловые логи `bot.log`, `mock.log`, `gc.log`, `dump.csv`, `metrics.json`
каждого запуска и ранние smoke/диагностические серии хранятся в ветке
[`review/full-evidence`](https://github.com/b1sted/telegram-java-bench/tree/review/full-evidence).
Сводки калибровки остаются в `results/`. Карту серий см. в
[`results/README.md`](results/README.md), а серии только для ревью, их матрицы,
число запусков и команды воспроизведения — в [`EVIDENCE.md`](../EVIDENCE.md).

## Анализ

```bash
cd bench-prod
python3 -m pip install -r analysis/requirements.txt
python3 analysis/analyze.py \
  --results results/<timestamp> \
  --out analysis/en --lang en
python3 analysis/analyze.py \
  --results results/<timestamp> \
  --out analysis/ru --lang ru
```

Анализ читает `*/run.json` в каталоге результатов. Если этих файлов нет, он
повторно использует `runs.csv`, записанный предыдущим проходом, из каталога
`--out`, поэтому опубликованные таблицы и графики можно пересобрать из `main`
даже без сырых логов. Каждая команда перезаписывает `runs.csv`, `groups.csv`,
`tables/` и `plots/` внутри `analysis/en/` или `analysis/ru/`.

Анализ записывает для каждого языка:

- `runs.csv`, `groups.csv`;
- `tables/reliability`, `tables/w1_w2`, `tables/w3`, `tables/w4`,
  `tables/w5`, `tables/claims`;
- `CLAIMS.md`, `summary.md`;
- `plots/w1_w2_webhook_throughput`, `plots/w2_ack_latency_p95`,
  `plots/w3_tls_h2_throughput`, `plots/w4_files_throughput`,
  `plots/w4_files_gc_memory`, `plots/w4_files_20mb_by_bot_throughput`,
  `plots/w4_files_20mb_by_bot_memory`, `plots/w5_429_strategies` в
  `pdf`, `eps`, `svg` и 600 DPI `png`.

`--lang` применяется к графикам, заголовкам Markdown-таблиц, `CLAIMS.md` и
`summary.md`. CSV-файлы сохраняют канонические английские имена столбцов;
локализованный текст утверждений также записывается в `tables/claims.csv`.

Стиль — академический стиль из `bench/analysis`: шрифты с засечками,
цвета, читаемые в чёрно-белом виде, с штриховкой, усы ошибок IQR, подписи
значений над усами и легенды вне области графика, чтобы они не перекрывали
данные.
