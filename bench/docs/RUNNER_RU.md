# Runner: воспроизводимая серия прогонов

> English version: [RUNNER.md](RUNNER.md)

Дата: 2026-12-04. Модуль: `runner/runner.py` (Python 3, только stdlib).

Python выбран потому, что задача — оркестрация процессов и обработка
JSON/CSV; stdlib `subprocess`/`json`/`statistics` даёт это без зависимостей
и без отдельной JVM, которая конкурировала бы с ботом за CPU. Java дала бы
типизацию, но потребовала бы ещё один процесс и сборку.

## 1. Запуск

```bash
cd bench
./gradlew :mock-server:installDist :mock-calibrate:installDist \
          :bot-baseline:installDist :bot-telegrambots:installDist \
          :bot-pengrad:installDist :bot-telebof:installDist

python3 runner/runner.py run --matrix runner/matrix-acceptance.json
python3 runner/runner.py summarize --results results/<timestamp>
python3 runner/runner.py calibrate --cpus-system 12-19 --cpus-load 0-11
```

`runner/matrix.json` — пример полной матрицы (все сценарии из
`docs/BOTS_REPORT.md` + перебор `THREADS ∈ {1,10,50,200,virtual}` для настроенных
TelegramBots/pengrad/baseline). `runner/matrix-acceptance.json` — короткая
серия из 3×s1b для каждого бота. `runner/matrix-final.json` — итоговая
матрица для статьи (553 прогона: s1a cold/warm; s1b N=50000/5000; s2 naive
N=1000 и tuned N=500/2000/5000; s3 0/30 мс; DB_POOL=20; мини-серия
`mem256` с `-Xms256m -Xmx256m`).

Дополнительные матрицы: `matrix-jdk25-telebof-virtual.json` (JDK 25),
`matrix-memlimits.json` (s1b N=50000, WARMUP=0, `-Xms=-Xmx`
256m/512m/1g, 3 бота × 3 heap × 5 прогонов),
`matrix-s3-sync-d0-50k-w5000.json`, `matrix-s3-async-d0-50k.json`,
`matrix-s3-tb-direct-50k.json`, `matrix-s3-okhttp5-50k.json` (анализ s3 d0).
Каждая опубликованная серия также хранит копию своей матрицы в
`results/<timestamp>/matrix.json`.

Запись матрицы:

```json
{"bot":"telegrambots","mode":"tuned","scenario":"s2",
 "threads":50,"concurrency":50,"db_pool":50,"delay_ms":50,
 "updates":1000,"warmup":0,"runs":3}
```

`delay_ms` — это `DB_DELAY_MS` для s1/s2; для s3 задержка mock-сервера задаётся
отдельным полем `mock_send_delay_ms`. `threads` может быть числом или
`"virtual"`. Для Telebof `telebof_num_threads` задаёт `numThreads`, а
`telebof_virtual: true` включает `TELEBOF_VIRTUAL=true` (только вне
`MODE=tuned`). `telegrambots_direct_dispatcher: true` — диагностический
режим: `AsyncCall` выполняется в вызывающем потоке, чтобы измерить вклад
перехода через диспетчер в s3 d0; он не входит в основную матрицу. Поле `jdk`
переопределяет JDK для бота; чтобы mock-сервер работал на том же JDK,
запускайте runner с нужными `JAVA_HOME`/`PATH`.

## 2. Что делает каждый прогон

1. Свободный порт, свежий процесс mock-сервера, `POST /_control/reset`,
   `POST /_control/scenario` с `updates`, `expectedSends`,
   `sendMessageDelayMs`, `holdMaxSeconds`, `warmupUpdates`.
2. Свежая JVM из `installDist`; env-переменные точки входа (`SCENARIO`, `EXPECTED`,
   `THREADS`, `CONCURRENCY`, `DB_POOL`, `WARMUP`, `MODE`, ...).
   `JAVA_OPTS`: `-Xms2g -Xmx2g -XX:+UseG1GC` +
   `-Xlog:gc*:file=<run>/gc.log`.
3. `GET /_control/await?timeoutSec=<expected×3>` опрашивается раз в секунду.
   Если процесс бота завершился, но mock-сервер не закончил в течение следующих 5 с,
   прогон закрывается как невалидный с причиной
   `bot_exited_mock_incomplete` (полный таймаут остаётся на случай, когда
   бот ещё жив). При полном таймауте бот и mock-сервер убиваются, а прогон
   помечается как `timeout`.
4. Сбор: `/_control/stats`, `/_control/dump`, `METRICS_OUT`, код выхода,
   `gc.log`, версии JDK/библиотек/git, метаданные хоста.
5. Валидность:
   - s1a: `handled == expected`, `errors == 0`, `completed`, `exit == 0`;
   - s1b/s2: `lost == 0 && duplicates == 0 && errors == 0 && completed &&
     exit == 0`;
   - s3: `send_messages == send_count && errors == 0 && completed &&
     exit == 0`.
   Невалидные прогоны сохраняются, но исключаются из статистики
   производительности; их доля считается отдельно.
6. Пауза (3 с по умолчанию) и `pgrep` на оставшиеся процессы.

Результат: `results/<timestamp>/<bot>-<mode>-<scenario>-t<threads>-c<conc>-p<db_pool>-w<warmup>-n<updates>[-tt<telebof_num_threads>][-f<filter>][-sc<send_count>-sm<send_mode>-sd<delay>][-<tag>]-<n>/`
с `run.json`, `metrics.json`, `gc.log`, `dump.csv`, `bot.log`, `mock.log`.
Параметры в имени нужны, чтобы перебор `THREADS=1/10/50/200/virtual`, разные
N/warmup, `telebof_num_threads` и задержки s3 не перезаписывали прогоны.

## 3. Агрегация

`runner summarize` группирует по
`(bot, mode, scenario, threads, concurrency, db_pool, delay, updates, warmup,
filter, send_mode, send_delay, send_count, tag, jdk)` и по валидным прогонам
вычисляет медиану, p95, min/max, IQR и CV; отдельно — `runs_valid/runs_total`
и `invalid_fraction`. Он пишет `summary.csv` и `summary.md`.

Сравнение основано на нормированных по окну значениях, которые записывают и
`bot-common/Metrics`, и `runner summarize`:

- `events_in_window` (`updates_in_window`) — число событий после `WARMUP`;
  для s3 рядом показывается `sends_in_window`;
- `throughput_window` — `events_in_window / wall` (событий/с);
- `cpu_us_per_event` — `cpu_ms` окна / `events_in_window`, мкс;
- `gc_ms_per_1k_events` — `gc_time_ms` окна / `events_in_window` × 1000;
- `alloc_bytes_per_event` — дельта `com.sun.management.ThreadMXBean
  .getTotalThreadAllocatedBytes()` за окно / `events_in_window`.
  `alloc_source` = `threadmxbean` (или `unavailable`, если JVM это не
  поддерживает). Это единственный источник для сравнения аллокаций:
  `heap_peak`/`rss_peak` с `-Xms2g -Xmx2g` остаются в `run.json`/CSV как
  метаданные и не используются для сравнения библиотек.

Абсолютный `wall` остаётся в таблице для диагностики, но не является
метрикой сравнения: у cold/warm и naive/tuned окна разной длины.
Группа помечается `unstable`, если CV `throughput_window` или wall > 10%.
Для Telebof в `summary.md` всегда указано `survivor-only (invalid X%)`:
статистика считается только по валидным прогонам, а доля невалидных
показывается рядом.

### Плато s3 и память

Для s3 с `mock_send_delay_ms=30` и `CONCURRENCY>0` `summary.md` вычисляет
`ratio = throughput_window / (CONCURRENCY / 0.03)`; `< 0.8` помечается как
`ramp-limited`. Отдельная таблица `## s3 plateau check` показывает
фактическую и идеальную пропускную способность.

Запись матрицы может переопределить `java_opts` (поле `java_opts`) и
получить `tag` для имени прогона. Мини-серия `mem256` использует
`-Xms256m -Xmx256m -XX:+UseG1GC` и тег `mem256`; OOM записывается в
`run.json` как `oom=true` и `status="oom"` (иначе `status="ok"` или
`"invalid"`). В `summary.md` есть столбец `OOM`.

Серия `matrix-memlimits.json` расширяет это до `-Xms=-Xmx ∈ {256m, 512m,
1g}`. `run.json` дополнительно записывает:

- `oom_threads` / `oom_messages` — поток(и) и текст `OutOfMemoryError`
  (из `Exception in thread "..."` или префикса slf4j `[thread]`);
- `gc_log` — число и суммарное время строк пауз, `after_gc_max/last/
  median`, последний `Old regions`, `mixed_or_full`;
- `partial_metrics` — окно mock-сервера, если `metrics.json` не был записан
  (например, при OOM; помечается `†` в отчёте);
- `heap_mib` — фактический `-Xmx` (последний `-Xmx` в `java_opts`).

При OOM runner ждёт 5 с, затем останавливает прогон, чтобы поток, умерший
в библиотеке, не сжигал весь таймаут. Агрегация серии —
`python3 analysis/mem_limits.py --results <dir> --out docs/MEM_LIMITS.md`.

### Preflight перед серией

`runner run` проверяет перед первым прогоном:

1. все CPU находятся в governor `performance`; иначе останавливается с ошибкой
   (обход — `--allow-powersave`);
2. нет посторонних процессов `java` (например, Gradle daemon); иначе
   останавливается с подсказкой `./gradlew --stop` (обход — `--allow-java`);
3. температура и текущая частота читаются из `/sys/class/thermal` и
   `/sys/devices/system/cpu/*/cpufreq/scaling_cur_freq` и записываются в
   `host.json` и в `sensors` каждого `run.json`.

Все факты preflight (governor, версия JDK, число логических CPU на bot/mock,
посторонние `java`, наличие `JAVA_HOME_25`) добавляются в
`PROGRESS.md` перед первым прогоном.

### JDK 25

Если задан `JAVA_HOME_25`, runner копирует путь в `matrix.json` (поле
`jdk`), запускает бота с этим `JAVA_HOME`/`PATH` и записывает версию JDK в
`jdk` каждого `run.json`. Запись матрицы может переопределить JDK полем
`"jdk": "/path/to/jdk"`. Без `JAVA_HOME_25` используется JDK из `PATH`
(сейчас 21.0.13.1).

### Прогресс и возобновление

Каждый прогон добавляет строку в `results/<ts>/PROGRESS.md`. Прерванную
серию можно возобновить:

```bash
python3 runner/runner.py run --matrix runner/matrix-final.json --resume
# или явно:
python3 runner/runner.py run --matrix runner/matrix-final.json \
  --resume --run-dir results/<ts>
```

`--resume` берёт последний каталог с `matrix.json` (или `--run-dir`) и
пропускает прогоны, у которых уже есть `run.json`. `--redo-invalid` перезапускает только невалидные.
Имена прогонов включают `updates`, `warmup`, `telebof_num_threads`, а для s3 —
`send_count`, `send_mode`, `mock_send_delay_ms`, поэтому перебор по N/задержке не перезаписывает соседние
записи.

## 4. Изоляция CPU

`lscpu --extended` на хосте (i5-14600KF, 20 логических CPU):

| CPU | Тип | CORE | MAXMHZ |
|---|---|---|---:|
| 0–11 | P-ядра, 6 физических × SMT | 0–5 | 5300 |
| 12–19 | E-ядра, 8 физических | 6–13 | 4000 |

Раскладка runner:

- бот: `0-11` (все логические потоки P-ядер, включая SMT);
- mock-сервер и сам runner: `12-19` (E-ядра);
- `taskset -c` применяется к mock-серверу и боту; runner дополнительно
  делает `sched_setaffinity` на E-ядра.

Это компромисс: P-ядра дают боту максимальную частоту, E-ядра остаются для
mock-сервера. При `THREADS=200` 12 логических P-CPU — намеренное ограничение,
которое видно в метриках.

### Калибровка mock-сервера при привязке

`MOCK_CPUS=12-19 LOAD_CPUS=0-11 scripts/calibrate.sh` (128 соединений,
10 с после 2 с прогрева, 4 event loop, epoll):

| Режим | RPS | Updates/s | p50, мс | p99, мс | Ошибки |
|---|---:|---:|---:|---:|---:|
| `sendMessage` | **149 210.9** | — | 0.602 | 5.702 | 0 |
| `getUpdates` limit=100 | **27 359.6** | **2 735 959** | 4.461 | 11.174 | 0 |

Для сравнения: самый быстрый бот в серии — baseline s1a, ~50 000
обновлений/с (50 000 примерно за 1 с). Mock-сервер выдаёт ~2,74 млн обновлений/с, то есть
**≥ 50×**; требование ≥10× выполнено с запасом. `sendMessage` 149k/с
против ~5–7k/с у настроенных ботов в s2 — тоже >20×.

### Governor

Runner сам не переключает governor (нужен root), но перед серией требует
`performance` на всех CPU и останавливается, если это не так. Обход для
отладочных прогонов — `--allow-powersave`; тогда в `host.json` сохраняется
`governor_warning`, и абсолютные числа серии несопоставимы с эталонными.
На текущем хосте governor — `performance` (проверяется preflight).
Температура/частота записываются в `host.json` и `run.json` (`sensors`).

## 5. Ограничения

- Один хост, localhost, HTTP/1.1, без TLS.
- Mock-сервер и бот — разные процессы, но делят сокет CPU; привязка снижает,
  но не устраняет влияние JIT/GC и фоновых процессов.
- `expected_seconds` — оценка, а не точное предсказание; таймаут
  срабатывает только на явно аномальных прогонах.
- `summary` не фильтрует по времени: указывайте конкретный каталог
  `results/<timestamp>`.

## 6. Приёмка runner

Серия `runner/matrix-acceptance.json` (3×s1b на бота) была выполнена одной
командой, без ручных шагов. Результаты: `results/20261204-030256/`.

| Бот | valid/total | медиана tput | медиана wall | медиана CPU |
|---|---:|---:|---:|---:|
| baseline | 3/3 | 15 038 upd/s | 305.7 мс | 2 970 мс |
| TelegramBots | 3/3 | 6 301 upd/s | 656.0 мс | 2 390 мс |
| pengrad | 3/3 | 6 878 upd/s | 675.2 мс | 1 480 мс |
| Telebof naive | 0/3 | — | — | — |

Всего 9/12 валидных, 3/12 (25%) невалидных. Невалидные — только Telebof
naive: timeout и `lost/duplicates` 21/19, 35/35, 412/412. Они сохраняются,
помечаются `valid=false` и исключаются из статистики; в `summary.md` группа
Telebof помечена `no valid`. Это проверка требования «невалидный
прогон Telebof naive помечается и учитывается в доле невалидных».

`run.json` каждого прогона содержит поля `host` и `versions` (они также
дублируются в `host.json` серии): модель CPU, governor, отображение P/E,
версии JDK и библиотек, git-коммит библиотек. Предупреждение `powersave`
записывается в `governor_warning`.
