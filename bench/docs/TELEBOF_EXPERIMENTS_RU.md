# Telebof 2.3.0: отдельные эксперименты

> English version: [TELEBOF_EXPERIMENTS.md](TELEBOF_EXPERIMENTS.md)

Дата: 2026-12-04. Основная tuned-матрица исключает Telebof
(`tuned_supported=false`, `numThreads=1`). Здесь — два эксперимента вне
матрицы: виртуальные потоки на JDK 25 и 30 прогонов `numThreads=1` в s1b.

## (a) `useVirtualThread(true)` на JDK 25

**Статус: завершено 2026-12-04 на JDK 25.0.5.1.**
Окружение: системный JDK 25.0.5.1 (2026-11-17 LTS), `TELEBOF_VIRTUAL=true`,
`TELEBOF_NUM_THREADS=200`, `MODE=naive`, `-Djdk.tracePinnedThreads=full`.
Матрица: `runner/matrix-jdk25-telebof-virtual.json`; результаты:
`results/20261204-jdk25-telebof-virtual`.

| Сценарий | Валидно | wall | tput | lost | dup | errors | timeout |
|---|---:|---:|---:|---:|---:|---:|---:|
| s1a, 50 000, без отправки | **3/3** | 1.03–1.05 с | 47.5–48.5k/s | 0 | 0 | 0 | false |
| s1b, N=200 (smoke) | 0/1 | 46 мс | 4.3k/s | 12 | 10 | 0 | false |
| s1b, N=5000 | 0/3 | 0.40–0.41 с | 12.1–12.4k/s | 289–349 | 241–283 | 2–4 | false |
| s2, N=1000, 50 мс | 0/3 | 0.14 с | 6.9–7.3k/s | 45–79 | 43–75 | 0 | false |

**Вывод.** Гипотеза о JEP 491 подтверждается в части зависания: на JDK 25
`useVirtualThread(true)` не зависает, все 10 прогонов завершились,
`timed_out=false`, и в логах нет `reason:MONITOR`/`onPinned`. s1a 50 000
без отправки — 3/3 валидных, ~48k апдейтов/с. Но гонка `Request.Builder`
остаётся: s1b/s2 невалидны по lost/dup, и при 200 конкурентных обработчиках
потери больше, чем при 2 потоках (289–349 против 43–96 на 5000). Виртуальные
потоки убирают пиннинг, но не делают builder потокобезопасным.

Воспроизведение:

```bash
cd bench
python3 runner/runner.py run \
  --matrix runner/matrix-jdk25-telebof-virtual.json \
  --run-dir results/20261204-jdk25-telebof-virtual
```

## (b) 30 прогонов `numThreads=1` в s1b

Серия: `runner/matrix-experiments.json`, запись
`{"bot":"telebof","mode":"tuned","scenario":"s1b","threads":1,
"updates":5000,"runs":30}`. Свежий мок и свежая JVM на каждом прогоне,
мок привязан к E-ядрам, бот — к P-ядрам, `WARMUP=0`, `DB_DELAY_MS=0`,
`JAVA_OPTS=-Xms2g -Xmx2g -XX:+UseG1GC`, GC-лог включён.

Результат (`results/20261204-025826/summary.md`):

| Метрика | Значение |
|---|---:|
| Прогонов | 30 |
| Валидных | **22** |
| Невалидных | **8 (26.7%)** |
| Из них только `duplicates>0` | 4 |
| Из них `timeout` + `lost` + `errors` | 4 |
| `lost` в невалидных | 1, 1, 1, 2 |
| `duplicates` в невалидных | 1, 1, 2, 2 |
| `errors` в невалидных | 1, 1, 1, 2 |
| Медиана пропускной способности (валидные) | 8,041 апдейтов/с |
| Медиана wall (валидные) | 579.8 мс |
| CV пропускной способности / wall | 3.0% / 3.3% |

Вывод: `numThreads=1` **не даёт структурной гарантии**. Даже единственный
поток-обработчик делит `Request.Builder` с потоком поллинга; в 8/30 прогонах
появились дубликаты или потери/ошибки, и в 4 из них мок не завершился на
уникальных ответах, а прогон был помечен `timeout`. Это уточняет прежний
вывод «3/3 без потерь» из `docs/TELEBOF_RACE.md`: на короткой серии потерь не было,
тогда как на 30 прогонах доля невалидных составляет 27%.

Для сравнения, naive `numThreads=2` в s1b стабильно даёт десятки
`lost`/`duplicates` (см. `docs/BOTS_REPORT.md`), тогда как tuned-режим Telebof
(`numThreads=1`, `tuned_supported=false`) остаётся единственным
относительно безопасным, но не гарантированным вариантом без форка или
внешней сериализации всех вызовов `Api`.
