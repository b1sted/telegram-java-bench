<h3 align="center">Telegram-боты на Java: long polling и продакшен под нагрузкой</h3>

<p align="center">
    <strong>
    Пропускная способность, CPU, GC, корректность, webhook, TLS/HTTP/2,
    файлы и HTTP 429 для трёх Java-библиотек Telegram Bot API.
    </strong>
</p>

<p align="center">
    <a href="https://github.com/b1sted/telegram-java-bench/actions/workflows/ci.yml">
        <img src="https://img.shields.io/github/actions/workflow/status/b1sted/telegram-java-bench/ci.yml?style=flat-square&label=CI" alt="CI">
    </a>
    <a href="#лицензии">
        <img src="https://img.shields.io/badge/Code-PolyForm--Noncommercial--1.0.0-yellow?style=flat-square" alt="Code license">
    </a>
    <a href="LICENSE-CONTENT">
        <img src="https://img.shields.io/badge/Content-CC%20BY--NC%204.0-lightgrey?style=flat-square" alt="Content license">
    </a>
    <a href="https://basted.ru/blog/java-telegram-bot-api-benchmark/">
        <img src="https://img.shields.io/badge/basted.ru-Part%201%3A%20long%20polling-2f81f7?style=flat-square" alt="Статья: бенчмарк long polling">
    </a>
    <a href="https://basted.ru/blog/java-telegram-bot-webhook-production/">
        <img src="https://img.shields.io/badge/basted.ru-Part%202%3A%20production-2f81f7?style=flat-square" alt="Статья: webhook и продакшен">
    </a>
</p>

<p align="center">
    <a href="#статьи">Статьи</a> •
    <a href="#о-бенчмарках">О бенчмарках</a> •
    <a href="#ключевые-результаты">Результаты</a> •
    <a href="#что-измеряется">Сценарии</a> •
    <a href="#структура-репозитория">Структура</a> •
    <a href="#требования">Требования</a> •
    <a href="#сборка-и-тесты">Сборка</a> •
    <a href="#воспроизведение-прогона">Запуск</a> •
    <a href="#результаты-и-анализ">Анализ</a> •
    <a href="#лицензии">Лицензии</a>
</p>

<hr>

В репозитории лежат два воспроизводимых харнесса и опубликованные evidence
для Java-библиотек Telegram Bot API:

- **Long polling** (`bench/`) — разбор, диспетчеризация, конкурентность
  обработчика и исходящий `sendMessage` против локального Netty-мока.
  Финальная матрица: 553 прогона, 492 валидных.
- **Production-like** (`bench-prod/`) — webhook-серверы, TLS, HTTP/2,
  передача файлов, давление на heap и лимиты Telegram `HTTP 429`.
  Финальная матрица: 689 прогонов, 654 валидных.

Участники — [TelegramBots](https://github.com/rubenlagus/TelegramBots) `10.4.0`,
[pengrad/java-telegram-bot-api](https://github.com/pengrad/java-telegram-bot-api)
`10.4.0` и [Telebof](https://github.com/natanimn/telebof) `2.3.0`. Рядом
измеряется baseline на `java.net.http.HttpClient` + Jackson — он нужен не для
того, чтобы «победить» библиотеки, а чтобы показать потолок голого JDK.
В `research/` также разобрана [TeleightBots](https://github.com/Teleight/TeleightBots)
`1.3.0`. Она не входит в основную матрицу прежде всего потому, что не
обновлялась с мая 2026 года и выглядит заброшенной; кроме того, она требует
JDK 25.

<p align="center">
  <img src="bench-prod/analysis/en/plots/w3_tls_h2_throughput.png" alt="Пропускная способность отправки через HTTP/1.1, HTTPS/1.1 и HTTPS/2" width="760">
  <br>
  <em>Пропускная способность исходящего <code>sendMessage</code>: HTTP/1.1,
  HTTPS/1.1 и HTTPS/2 при 5 и 64 одновременных запросах. Медиана, усы — IQR.</em>
</p>

> Английская версия README — [`README.md`](README.md).

## Статьи

Результаты опубликованы в виде цикла из двух статей:

- **[Telegram-боты на Java: сравнение TelegramBots, pengrad и Telebof](https://basted.ru/blog/java-telegram-bot-api-benchmark/)**
  — long polling: разбор JSON, очереди обработчиков, пулы потоков, лимиты heap
  и гонка данных в Telebof.
- **[Telegram-боты на Java: Webhook, TLS, HTTP/2, файлы и лимиты 429](https://basted.ru/blog/java-telegram-bot-webhook-production/)**
  — production-харнесс: стратегии ACK в webhook, TLS и HTTP/2, потоковая
  передача файлов до 20 МБ и лимиты HTTP 429.

## О бенчмарках

Вопросы намеренно узкие.

**Long polling** отвечает на вопрос, какая библиотека быстрее, когда сеть
локальная, а TLS и реальные лимиты Telegram не мешают. Netty-мок отдаёт
детерминированный корпус из 50 000 апдейтов Bot API; каждая библиотека
запускается в своей JVM против свежего процесса mock.

**Production-like** показывает, что меняется, когда бот принимает webhook
через Javalin, Tomcat или Netty, отправляет по TLS и HTTP/2, скачивает и
загружает файлы до 20 МБ, работает на сжатой куче и должен пережить шторм
`HTTP 429`.

Оба харнесса измеряют не только скорость, но и корректность. Каждый
`sendMessage` сопоставляется с `update_id`, поэтому прогон с `errors=0`, но с
потерянными или продублированными апдейтами помечается невалидным. Это
решение изменило вывод: Telebof 2.3.0 быстр на выживших прогонах, но не
является стабильной конфигурацией под конкурентной нагрузкой.

Всё воспроизводится из репозитория: генератор корпуса, mock-серверы,
адаптеры ботов, матрицы прогонов, Python-runner'ы и скрипты анализа. В `main`
лежит всё необходимое, чтобы пересобрать опубликованные таблицы и графики,
включая сырые `run.json` финальных серий. Сырые логи и dump'ы —
диагностические серии и полные артефакты прогонов опубликованной
production-матрицы — вынесены в ветку
[`review/full-evidence`](https://github.com/b1sted/telegram-java-bench/tree/review/full-evidence).
Её [`EVIDENCE.md`](https://github.com/b1sted/telegram-java-bench/blob/review/full-evidence/EVIDENCE.md)
сопоставляет каждую диагностическую серию с матрицей, числом валидных
прогонов и командой воспроизведения. В ветке `run.json`, матрицы,
host-метаданные и summary остаются распакованными, а логи, dump'ы и метрики
каждой серии упакованы в `raw-artifacts.tar.zst` с SHA-256-манифестом. Пути
внутри `run.json` относительны каталога харнесса (`bench/` или
`bench-prod/`), поэтому evidence переносим между машинами.

## Ключевые результаты

### Long polling

- **Без `sendMessage` все три библиотеки разбирают и диспетчеризуют 45–49 тыс.
  апдейтов/с.** Warm-up добавляет 4–6%. TelegramBots тратит больше CPU на
  событие, но меньше аллоцирует, чем pengrad.
- **При `Thread.sleep(50)` в handler'е потолок задаёт модель конкурентности.**
  Пропускная способность упирается в `THREADS / 0,05`: у TelegramBots и
  pengrad по умолчанию один handler-поток, у Telebof — два. Tuned-варианты
  сходятся на одной линии.
- **При `sendMessage` дефолтный async-путь упирается в OkHttp
  `maxRequestsPerHost = 5`.** В steady state на 50 тыс. отправок TelegramBots
  даёт 24,3 тыс. сообщений/с против 28,8 тыс. у pengrad — разрыв 15,6%.
  Около 5 µs на отправку — sync-over-async, ещё примерно 1,4 µs — Jackson и
  прочие накладные расходы.
- **Telebof 2.3.0 теряет и дублирует апдейты под нагрузкой.** В финальной
  матрице все 61 невалидных прогонов из 553 — Telebof; валидных 492. Причина —
  один общий mutable `Request.Builder` в `Api`, который одновременно
  используют handler-потоки и polling-поток.
- **JDK 25 убирает зависание virtual threads, но не гонку.** Прогоны Telebof
  s1b и s2 на JDK 25 всё равно невалидны из-за потерянных и продублированных
  апдейтов.

### Production-like

- **В webhook-режиме способ подтверждения важнее выбранной библиотеки.**
  Ответ прямо в теле `200 OK` даёт 15,7–19,9 тыс. событий/с при p95
  2,5–4,3 мс. Передача задачи в фоновый пул роняет скорость до
  7,8–8,5 тыс./с; только встроенный сервер TelegramBots возвращается к
  16,4 тыс./с.
- **HTTP/2 не ускоряет массовую отправку на быстром локальном канале, а режет
  её вдвое.** Без шифрования клиенты доходят до 64–66 тыс. сообщений/с,
  HTTPS/1.1 опускает потолок до 34–35 тыс./с, а HTTPS/2 — ещё вдвое, до
  16,5–17,4 тыс./с, потому что все запросы мультиплексируются в одном
  TCP-соединении.
- **Потоковая передача файлов экономит до 18× памяти и добавляет 40–47%
  скорости.** На куче 512 МиБ TelegramBots не завершает ни одного прогона с
  загрузкой 20 МБ (`0/5`), а streamed-скачивание держит меньше 1 МиБ буферов.
- **Строгий проактивный лимитер под 429 доставляет 100% сообщений с нулём
  отказов, но примерно вдвое медленнее простого повтора по `retry_after`**
  (23,1 с против 11,9 с). Без защиты рассылка теряет 89% сообщений.
- **Webhook не лечит гонку Telebof.** Любая многопоточная работа с API,
  включая параллельное скачивание файлов, продолжает терять и дублировать
  запросы.

Baseline — это ориентир, а не участник соревнования: он показывает, что могут
JDK HTTP client и Jackson без библиотеки-обёртки.

## Что измеряется

### Long polling (`bench/`)

| Сценарий | Что делает бот | Апдейты | Задержка handler'а | Что изолирует |
| :--- | :--- | ---: | ---: | :--- |
| `s1a` | Читает `UpdateView`, ничего не отправляет | 50 000 | 0 | Потолок разбора и диспетчеризации |
| `s1b` | То же + один `sendMessage` на апдейт | 5 000 / 50 000 | 0 | Стоимость отправки внутри handler'а |
| `s2` | `Thread.sleep(50)` в handler'е | 1 000 naive / 500–5 000 tuned | 50 мс | Потолок модели конкурентности |
| `s3` | Рассылка без входящих апдейтов | 5 000 (1 000 для sync 30 мс); 50 000 с warm-up для d0 | 0 / 30 мс | Sync vs async, dispatcher, cold vs steady |

Validity gate: `s1a` требует `handled == updates` и `errors == 0`;
`s1b`/`s2` — `lost == 0`, `duplicates == 0`, `errors == 0` и
`unique_replied == updates`; `s3` — `send_messages == send_count` и
`errors == 0`.

### Production-like (`bench-prod/`)

| Сценарий | Путь | Что измеряется |
| :--- | :--- | :--- |
| `w1` | webhook | Пропускная способность webhook и здоровье ACK с фоновым пулом |
| `w2` | webhook | Задержка ACK, потери и дубли при ответе прямо в `200 OK` |
| `w3` | outbound | HTTP/1.1 vs HTTPS/1.1 vs HTTPS/2, конкурентность 5 и 64 |
| `w4` | webhook + files | Скачивание `getFile` и загрузка `sendDocument`, `bytes` vs `stream` |
| `w5` | outbound | Стратегии `none` / `reactive` / `proactive` против `HTTP 429` |

Каждый прогон отбраковывается, если он теряет данные, возвращает non-200 на
webhook, использует неожиданную версию HTTP или передаёт неверное число байт
файла. Для Telebof опубликованные числа — **survivor-only**: они описывают
прогоны, которые не потеряли данные, а не стабильную конфигурацию.

## Структура репозитория

```text
.
├── bench/                     # Gradle-харнесс long polling
│   ├── corpus-gen/            # детерминированный генератор корпуса Update
│   ├── corpus-validate-*/     # проверки десериализации для каждой библиотеки
│   ├── mock-server/           # Netty Bot API + control API + метрики
│   ├── mock-calibrate/        # внешний генератор нагрузки для калибровки mock
│   ├── bot-common/            # общие UpdateView, handler, метрики, lifecycle
│   ├── bot-baseline/          # java.net.http.HttpClient + Jackson
│   ├── bot-telegrambots/      # TelegramBots 10.4.0
│   ├── bot-pengrad/           # pengrad 10.4.0
│   ├── bot-telebof/           # Telebof 2.3.0
│   ├── repro-telebof-race/    # минимальное воспроизведение гонки Request.Builder
│   ├── runner/                # Python-runner и матрицы прогонов
│   ├── scripts/               # корпус, валидация, калибровка, приёмка
│   ├── docs/                  # отчёты и методика
│   ├── analysis/              # общие скрипты + en/ru графики, таблицы и claims
│   └── results/               # summary + сырые run.json опубликованных серий
├── bench-prod/                # Gradle-харнесс production-like
│   ├── prod-mock/             # Netty-мок: webhook pusher, TLS/H2, файлы, 429
│   ├── prod-calibrate/        # цель калибровки webhook-генератора
│   ├── prod-common/           # webhook-серверы, rate limiting, файлы и метрики
│   ├── webhook-*/             # webhook-боты для w1/w2/w4
│   ├── prod-*/                # outbound-боты для w3/w5
│   ├── runner/                # Python-runner и smoke/final-матрицы
│   ├── scripts/gen-certs.sh   # локальный CA и TLS-материалы
│   ├── analysis/              # общие скрипты + en/ru графики, таблицы, claims, summary
│   └── results/               # финальный summary + сырые run.json опубликованной серии
├── smoke/                     # протокольные smoke-тесты против JDK-stub
├── research/                  # разбор исходников четырёх библиотек
├── scripts/
│   └── fetch-libs.sh          # фиксированные checkout'ы библиотек для research/
├── .github/
│   ├── workflows/ci.yml       # сборка и unit-тесты всех трёх сборок
│   └── dependabot.yml         # обновления Gradle и Actions
├── README.md
├── README_RU.md
├── LICENSE                    # PolyForm Noncommercial 1.0.0 (код)
└── LICENSE-CONTENT            # CC BY-NC 4.0 (тексты, графики, результаты)
```

`bench/`, `bench-prod/` и `smoke/` — намеренно отдельные Gradle-сборки: у
каждой свои зависимости и lifecycle. `bench-prod/` переиспользует генератор
корпуса из `bench/`.

### Соглашение о языках

Русские документы получают суффикс `_RU` (например, `README_RU.md`).
Сгенерированный анализ разделён по языкам на `analysis/en/` и `analysis/ru/`;
язык задаётся каталогом, а не именем файла.

## Требования

- **JDK 21** (см. `.java-version`). Обе Gradle-сборки целятся в
  `options.release = 21`. Сам Gradle 8.13 тоже должен работать на JDK 21;
  если `java` по умолчанию новее, перед `./gradlew` выставьте `JAVA_HOME` на
  JDK 21.
- **Linux** с native epoll. Mock'и умеют fallback на NIO, но эталонные числа
  сняты на Linux.
- **Gradle 8.13** через wrapper'ы в `bench/`, `bench-prod/` и `smoke/`.
- **Python 3.11+** для runner'ов и анализа. Runner'ы используют только
  stdlib; для графиков нужны `matplotlib`, `numpy` и `pandas` (см.
  `bench/analysis/requirements.txt` или
  `bench-prod/analysis/requirements.txt`).
- Машина с фиксированным CPU governor для осмысленных замеров. Оба runner'а
  проверяют `performance` governor и посторонние `java`-процессы.
- Для `bench-prod/` TLS-материалы не хранятся в git; создайте их через
  `bench-prod/scripts/gen-certs.sh`.

## Сборка и тесты

```bash
./bench/gradlew -p bench build
./bench-prod/gradlew -p bench-prod build
./smoke/gradlew -p smoke build
```

`bench` собирает все модули и запускает unit-тесты `corpus-gen` и
`mock-server`. `bench-prod` собирает mock, webhook-серверы, адаптеры ботов и
запускает unit-тесты `prod-mock`. `smoke` — отдельный протокольный пробник
против JDK-stub.

CI собирает все три проекта. Он намеренно **не воспроизводит** числа из
статей: у shared runner'ов другие CPU, соседи и поведение частот. Абсолютные
значения требуют своей машины, фиксированного governor и минимального фона.

## Воспроизведение прогона

### Long polling

Сгенерировать корпус и собрать харнесс:

```bash
cd bench
./gradlew :corpus-gen:installDist
corpus-gen/build/install/corpus-gen/bin/corpus-gen \
  --seed 42 --count 50000 --out corpus/corpus-50000.jsonl

./gradlew :mock-server:installDist \
          :bot-baseline:installDist \
          :bot-telegrambots:installDist \
          :bot-pengrad:installDist \
          :bot-telebof:installDist \
          :repro-telebof-race:installDist
```

Запустить полную матрицу:

```bash
python3 runner/runner.py run --matrix runner/matrix-final.json
python3 runner/runner.py summarize --results results/<timestamp>
```

Формат матриц, preflight, resume и правила агрегации — в
[`bench/docs/RUNNER.md`](bench/docs/RUNNER.md).

### Production-like

Создать TLS-материалы и корпус, затем собрать харнесс:

```bash
cd bench-prod
scripts/gen-certs.sh

cd ../bench
./gradlew :corpus-gen:installDist -q
mkdir -p ../bench-prod/corpus
corpus-gen/build/install/corpus-gen/bin/corpus-gen \
  --seed 42 --count 50000 --out ../bench-prod/corpus/corpus-50000.jsonl

cd ../bench-prod
./gradlew build installDist
```

Откалибровать webhook-генератор, затем запустить smoke- или финальную матрицу:

```bash
python3 runner/runner.py calibrate-webhook \
  --corpus corpus/corpus-50000.jsonl \
  --connections 128 --duration 10 --scenario-updates 50000

python3 runner/runner.py run \
  --matrix runner/matrix-prod-smoke.json \
  --allow-powersave

python3 runner/runner.py run \
  --matrix runner/matrix-prod-final.json \
  --results results
```

Прерванную серию можно продолжить с `--resume`; отфильтровать сценарии —
`--only w3`. Поля матриц, правила валидности, изоляция CPU и preflight — в
[`bench-prod/README.md`](bench-prod/README.md).

## Результаты и анализ

- [`bench/results/`](bench/results/) — агрегированные summary и сырые
  `run.json` всех опубликованных long-polling-серий.
- [`bench/analysis/`](bench/analysis/) — общие `analyze.py`/`mem_limits.py`
  и вывод по языкам в `en/` и `ru/` (графики PDF/EPS/SVG/PNG и `CLAIMS.md`).
- [`bench/docs/`](bench/docs/) — отчёт по long polling, отчёт по mock,
  руководство по runner'у, правила тюнинга и разборы GC, лимитов heap, s3 и
  гонки Telebof.
- [`bench-prod/results/`](bench-prod/results/) — финальный production-summary,
  матрица, метаданные хоста и сырые `run.json` всех 689 прогонов.
- [`bench-prod/analysis/`](bench-prod/analysis/) — общие скрипты и вывод по
  языкам в `en/` и `ru/`: `CLAIMS.md`, `summary.md`, сгенерированные таблицы и
  графики для публикации в четырёх форматах.
- [`bench-prod/README.md`](bench-prod/README.md) — руководство по production-
  харнессу.

В ветке `review/full-evidence` тяжёлые логи и dump'ы прогонов лежат по сериям
в `raw-artifacts.tar.zst`; при необходимости их распаковывает
`python3 scripts/results.py restore --series <path>`.

### Воспроизводимость

В `main` лежат пайплайн анализа, матрицы прогонов, сырые `run.json` финальных
серий и сгенерированные таблицы/графики. Публичные результаты можно
пересобрать из исходных данных. `analyze.py` умеет также работать из
кэшированного `runs.csv` в `--out`: в `bench-prod` он уже лежит, а `bench`
записывает его при первом прогоне.

Пересобрать long-polling-анализ:

```bash
python3 -m venv .venv
. .venv/bin/activate
python3 -m pip install -r bench/analysis/requirements.txt
cd bench
python3 analysis/analyze.py --results results/<timestamp> --out analysis/en --lang en
python3 analysis/analyze.py --results results/<timestamp> --out analysis/ru --lang ru
```

Пересобрать production-анализ:

```bash
python3 -m pip install -r bench-prod/analysis/requirements.txt
cd bench-prod
python3 analysis/analyze.py --results results/<timestamp> --out analysis/en --lang en
python3 analysis/analyze.py --results results/<timestamp> --out analysis/ru --lang ru
```

Если сырых `run.json` нет, передайте в `--out` каталог языка с сохранённым
`runs.csv` (`analysis/en` или `analysis/ru`). `--lang` локализует графики,
Markdown-таблицы и `CLAIMS.md`; в CSV остаются канонические английские имена
колонок. `summary.md` создаёт `runner/runner.py summarize` для long polling и
`analyze.py` для production-like серий.

Производные рабочие материалы — сгенерированные таблицы, плоские данные
прогонов, внутренние матрицы, дополнительные эксперименты Telebof и
заархивированные диагностические логи — находятся в ветке
[`review/full-evidence`](https://github.com/b1sted/telegram-java-bench/tree/review/full-evidence)
для аудита и дальнейшего анализа. Эта ветка намеренно не вливается в `main`.

Upstream-issue Telebof не дублируется здесь; это
[#21](https://github.com/natanimn/telebof/issues/21). Черновики статей и
внутренние status-заметки намеренно исключены: репозиторий — про evidence и
воспроизводимые измерения, а не про прозу.

## Эталонный стенд

| Параметр | Значение |
| :--- | :--- |
| CPU | Intel Core i5-14600KF, 14 ядер / 20 потоков |
| Ядра | P-ядра `0–11` до 5,3 ГГц, E-ядра `12–19` около 4,0 ГГц |
| Память | 32 ГиБ установлено (ОС видит 31 ГиБ) |
| Модули памяти | 2 × 16 ГиБ Kingston FURY Beast DDR4-3600 CL18, двухканальные, разогнаны до 3800 MT/s (CL18) |
| ОС | Arch Linux, ядро `7.3.5-arch1-1` |
| JDK | OpenJDK `21.0.13.1` LTS, G1, свежий JVM на каждый прогон |
| Куча | `-Xms2g -Xmx2g`, если сценарий явно не меняет `-Xmx` |
| Mock | Netty `4.1.115.Final` с native epoll, 4 event loop, `-Xmx2g` |
| Сеть | `localhost`, HTTP/1.1, без TLS |
| Изоляция | Бот на P-ядрах `0–11`, mock и runner на E-ядрах `12–19` (`taskset`) |
| Governor | `performance` |

Подробная методика, калибровка и правила валидности — в
[`bench/docs/RUNNER.md`](bench/docs/RUNNER.md) и
[`bench/docs/MOCK_REPORT.md`](bench/docs/MOCK_REPORT.md).

Абсолютные значения зависят от железа, сборки JDK и фоновой нагрузки;
ценность представляют относительные сравнения внутри одной серии.

## Research-заметки

В [`research/`](research/) лежит разбор исходников четырёх библиотек: модели
конкурентности, поддержка подмены URL, HTTP-клиенты, JSON-парсеры, retry,
запросы на старте и риски, которые каждый из них создаёт для бенчмарка.
Заметки ссылаются на `libs/<library>/...`; чтобы получить эти исходники,
выполните

```bash
./scripts/fetch-libs.sh
```

Скрипт разложит точные теги и коммиты в git-ignored каталог `libs/`.

## Лицензии

- **Код** (`bench/`, `bench-prod/`, `smoke/`, `scripts/`, `.github/`) —
  [PolyForm Noncommercial 1.0.0](LICENSE).
  SPDX: `PolyForm-Noncommercial-1.0.0`.
- **Контент** (README, research-заметки, отчёты, графики, таблицы
  результатов) — [CC BY-NC 4.0](LICENSE-CONTENT). SPDX: `CC-BY-NC-4.0`.

Коммерческое использование без отдельного разрешения автора запрещено.

Автор: **Nikita Mandrykin** · [basted.ru](https://basted.ru)
