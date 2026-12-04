<h3 align="center">Telegram Java bots: long polling под нагрузкой</h3>

<p align="center">
    <strong>
    Пропускная способность, CPU, GC и корректность трёх Java-библиотек
    Telegram Bot API против локального Netty-mock.
    </strong>
</p>

<p align="center">
    <a href="https://github.com/b1sted/telegram-java-bots/actions/workflows/ci.yml">
        <img src="https://img.shields.io/github/actions/workflow/status/b1sted/telegram-java-bots/ci.yml?style=flat-square&label=CI" alt="CI">
    </a>
    <a href="#лицензии">
        <img src="https://img.shields.io/badge/Code-PolyForm--Noncommercial--1.0.0-yellow?style=flat-square" alt="Code license">
    </a>
    <a href="LICENSE-CONTENT">
        <img src="https://img.shields.io/badge/Content-CC%20BY--NC%204.0-lightgrey?style=flat-square" alt="Content license">
    </a>
</p>

<p align="center">
    <a href="#о-бенчмарке">О бенчмарке</a> •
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

В репозитории лежат харнесс, отчёты и агрегированные результаты
long-polling бенчмарка Java-библиотек Telegram Bot API:

- [TelegramBots](https://github.com/rubenlagus/TelegramBots) `10.4.0`;
- [pengrad/java-telegram-bot-api](https://github.com/pengrad/java-telegram-bot-api) `10.4.0`;
- [Telebof](https://github.com/natanimn/telebof) `2.3.0`.

Рядом измеряется baseline на `java.net.http.HttpClient` + Jackson — он нужен
не для того, чтобы «победить» библиотеки, а чтобы показать потолок голого JDK.
В `research/` также разобрана [TeleightBots](https://github.com/Teleight/TeleightBots)
`1.3.0`: она не входит в основную матрицу, потому что требует JDK 25.

> Английская версия README — [`README.md`](README.md).

## О бенчмарке

Вопрос намеренно узкий: какая библиотека быстрее, если бот работает через
long polling, сеть локальная, а TLS и реальные лимиты Telegram не мешают?
Netty-mock отдаёт детерминированный корпус из 50 000 апдейтов Bot API;
каждая библиотека запускается в своей JVM против свежего процесса mock.

Измеряется не только скорость, но и корректность. Каждый `sendMessage`
сопоставляется с `update_id`, поэтому прогон с `errors=0`, но с потерянными
или продублированными апдейтами помечается невалидным. Это решение изменило
вывод: Telebof 2.3.0 быстр на выживших прогонах, но не является стабильной
конфигурацией под конкурентной нагрузкой.

Всё воспроизводится из репозитория: генератор корпуса, mock-сервер, боты,
матрицы прогонов, Python-runner и скрипты анализа.

## Ключевые результаты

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
- **Baseline — это ориентир, а не участник соревнования.** Он показывает, что
  могут JDK HTTP client и Jackson без библиотеки-обёртки.

Полные числа, медианы по группам, доверительные интервалы и оговорки — в
[`bench/docs/BOTS_REPORT.md`](bench/docs/BOTS_REPORT.md). Разбор отказа
Telebof — в [`bench/docs/TELEBOF_RACE.md`](bench/docs/TELEBOF_RACE.md);
upstream-issue —
[#21](https://github.com/natanimn/telebof/issues/21).

## Что измеряется

| Сценарий | Что делает бот | Апдейты | Задержка handler'а | Что изолирует |
| :--- | :--- | ---: | ---: | :--- |
| `s1a` | Читает `UpdateView`, ничего не отправляет | 50 000 | 0 | Потолок разбора и диспетчеризации |
| `s1b` | То же + один `sendMessage` на апдейт | 5 000 / 50 000 | 0 | Стоимость отправки внутри handler'а |
| `s2` | `Thread.sleep(50)` в handler'е | 1 000 naive / 500–5 000 tuned | 50 мс | Потолок модели конкурентности |
| `s3` | Рассылка без входящих апдейтов | 5 000 (1 000 для sync 30 мс); 50 000 с warm-up для d0 | 0 / 30 мс | Sync vs async, dispatcher, cold vs steady |

Каждый прогон проходит validity gate:

- `s1a`: `handled == updates`, `errors == 0`;
- `s1b` / `s2`: `lost == 0`, `duplicates == 0`, `errors == 0`,
  `unique_replied == updates`;
- `s3`: `send_messages == send_count`, `errors == 0`.

Невалидные прогоны исключаются из статистики throughput. Для Telebof это
означает **survivor-only**: опубликованные числа описывают прогоны, которые
не потеряли данные, а не стабильную конфигурацию.

## Структура репозитория

```text
.
├── bench/                     # Gradle-харнесс бенчмарка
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
│   ├── analysis/              # графики, таблицы и claim-таблицы
│   └── results/               # агрегированные summary (сырые артефакты не в git)
├── smoke/                     # протокольные smoke-тесты против JDK-stub
├── research/                  # разбор исходников четырёх библиотек
├── scripts/
│   └── fetch-libs.sh          # фиксированные checkout'ы библиотек для research/
├── .github/
│   ├── workflows/ci.yml       # сборка и unit-тесты
│   └── dependabot.yml         # обновления Gradle и Actions
├── README.md
├── README_RU.md
├── LICENSE                    # PolyForm Noncommercial 1.0.0 (код)
└── LICENSE-CONTENT            # CC BY-NC 4.0 (тексты, графики, результаты)
```

`bench/` и `smoke/` — намеренно отдельные Gradle-сборки: у бенчмарка свои
зависимости и lifecycle, а smoke — небольшой протокольный пробник, который
собирается против тех же версий библиотек.

## Требования

- **JDK 21** (см. `.java-version`). Бенчмарк собирается с `options.release = 21`.
  Сам Gradle 8.13 тоже должен работать на JDK 21; если `java` по умолчанию
  новее, перед `./gradlew` выставьте `JAVA_HOME` на JDK 21.
- **Linux** с native epoll. Mock умеет fallback на NIO, но эталонные числа
  сняты на Linux.
- **Gradle 8.13** через wrapper. Он есть и в `bench/`, и в `smoke/`.
- **Python 3.11+** для runner'а и анализа. Runner использует только stdlib;
  для графиков нужны `matplotlib`, `numpy` и `pandas` (см.
  `bench/analysis/requirements.txt`).
- Машина с фиксированным CPU governor для осмысленных замеров. Preflight
  runner'а проверяет `performance` governor и посторонние `java`-процессы.

## Сборка и тесты

```bash
cd bench
./gradlew build
```

Команда собирает все модули и запускает unit-тесты `corpus-gen` и
`mock-server`. Smoke-набор — отдельная сборка:

```bash
cd smoke
./gradlew build
```

## Воспроизведение прогона

Сгенерировать корпус:

```bash
cd bench
./gradlew :corpus-gen:installDist
corpus-gen/build/install/corpus-gen/bin/corpus-gen \
  --seed 42 --count 50000 --out corpus/corpus-50000.jsonl
```

Собрать ботов и mock:

```bash
./gradlew :mock-server:installDist \
          :bot-baseline:installDist \
          :bot-telegrambots:installDist \
          :bot-pengrad:installDist \
          :bot-telebof:installDist \
          :repro-telebof-race:installDist
```

Запустить один сценарий вручную:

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

Для полной матрицы используйте Python-runner:

```bash
python3 runner/runner.py run --matrix runner/matrix-final.json
python3 runner/runner.py summarize --results results/<timestamp>
```

Формат матриц, preflight, resume и правила агрегации — в
[`bench/docs/RUNNER.md`](bench/docs/RUNNER.md).

## Результаты и анализ

- [`bench/results/`](bench/results/) — агрегированные summary всех
  опубликованных серий, а также сырые `run.json` для каждой из них, чтобы
  опубликованный анализ можно было воспроизвести из исходных данных. Остальные
  сырые логи, dump'ы и JFR-записи в `main` не хранятся: они лежат в
  `review/full-evidence` или восстанавливаются из матриц.
- [`bench/analysis/`](bench/analysis/) — графики (PDF/EPS/SVG/PNG) и
  `CLAIMS.md`. Сгенерированные CSV/Markdown-таблицы, плоские `runs.csv` /
  `groups.csv` и `CLAIMS_EXTRA.md` лежат в `review/full-evidence`.
- [`bench/docs/`](bench/docs/) — отчёт по бенчмарку, отчёт по mock, руководство
  по runner'у, правила тюнинга и разборы GC, лимитов heap, s3 и гонки Telebof.

### Воспроизводимость

В `main` лежат сырые `run.json` всех опубликованных серий и пайплайн анализа,
поэтому публичные графики и claims можно пересобрать из исходных данных.
Производные рабочие материалы — сгенерированные таблицы, плоские данные
прогонов, внутренние матрицы, дополнительные эксперименты Telebof и сырые
диагностические логи/JFR — находятся в ветке `review/full-evidence` для аудита
и дальнейшего анализа.

Пересобрать анализ для каталога результатов:

```bash
python3 -m venv .venv
. .venv/bin/activate
python3 -m pip install -r bench/analysis/requirements.txt
cd bench
python3 analysis/analyze.py --results results/<timestamp> --out analysis
```

Если сырых `run.json` нет, `analyze.py` использует `runs.csv`, сохранённый
предыдущим запуском в каталоге `--out`.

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

- **Код** (`bench/`, `smoke/`, `scripts/`, `.github/`) —
  [PolyForm Noncommercial 1.0.0](LICENSE).
  SPDX: `PolyForm-Noncommercial-1.0.0`.
- **Контент** (README, research-заметки, отчёты, графики, таблицы
  результатов) — [CC BY-NC 4.0](LICENSE-CONTENT). SPDX: `CC-BY-NC-4.0`.

Коммерческое использование без отдельного разрешения автора запрещено.

Автор: **Nikita Mandrykin** · [basted.ru](https://basted.ru)
