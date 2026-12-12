# Анализ

> English version: [README.md](README.md)

Постобработка результатов третьего этапа для каталога результатов запусков.

Анализ, приближенный к production (`w1..w5`), находится в
[`../../bench-prod/analysis/`](../../bench-prod/analysis/README.md).

Скрипты и зависимости общие на верхнем уровне; сгенерированный вывод
разделяется по языкам, чтобы английские и русские графики/таблицы лежали рядом:

```
analysis/
├── analyze.py
├── mem_limits.py
├── requirements.txt
├── en/            # English plots, tables and CLAIMS.md
└── ru/            # Russian plots, tables and CLAIMS.md
```

```bash
python3 -m pip install -r analysis/requirements.txt
python3 analysis/analyze.py --results results/<ts> --out analysis/en --lang en
python3 analysis/analyze.py --results results/<ts> --out analysis/ru --lang ru
```

`analyze.py` читает `*/run.json` в каталоге результатов. Если этих файлов
нет, он повторно использует `runs.csv`, записанный предыдущим проходом, из
каталога языка (`--out`).

`--lang` локализует графики, заголовки Markdown-таблиц и `CLAIMS.md`.
`summary.md`/`summary.csv` создаются командой `runner/runner.py summarize`. CSV-
файлы сохраняют канонические английские имена столбцов; локализованный текст
утверждений также хранится в `tables/claims.csv`.

Выходные данные для каждого языка (`analysis/en/` и `analysis/ru/`):

- `plots/` — PDF, EPS, SVG и PNG с разрешением 600 DPI:
  - `s1a_*`, `s1b_*` — `throughput_window` и `cpu_us_per_event`
    (медиана + IQR), парные столбцы: cold/warm для s1a и N=5000/50000 для s1b;
  - `s2_throughput_vs_threads`, `s2_db_pool20*` — настроенный sweep и
    вариант с DB_POOL=20 с парными столбцами THREADS=50/virtual и идеальной
    линией `THREADS/0.05`;
  - `s3_time_by_delay`, `s3_connections_by_delay`,
    `s3_time_vs_concurrency_d0/d30` — время broadcast, TCP-соединения и
    идеальное `N/CONCURRENCY × delay`;
  - `s3_steady` — установившаяся серия 50k sendMessage;
  - `telebof_valid_vs_n` — доля валидных результатов для Telebof s1b при N=5000/50000.
- `tables/` — CSV и Markdown, сгенерированные локально; ветка full-evidence
  хранит их для аудита:
  - `reliability`, `telebof_reliability` — валидные/всего по группе;
  - `s1_memory` — heap/RSS/GC/alloc; heap/RSS приведены только как метаданные;
  - `s2`, связанные с `s2`, `s3`, `s3_plateau`;
  - `claims` — те же утверждения, что и в `CLAIMS.md`.
- `CLAIMS.md` — каждое число из основной матрицы с `runs_glob`,
  указывающим на каталоги запусков в `results/`.
- `CLAIMS_EXTRA.md` — числа из последующих и диагностических серий
  (хранятся в `review/full-evidence`).
- `runs.csv`, `groups.csv` — развёрнутые данные по каждому запуску и группе
  (хранятся в `review/full-evidence`).

`mem_limits.py` — отдельный агрегатор для серии ограничений heap
(`runner/matrix-memlimits.json`): он записывает `docs/MEM_LIMITS.md` с
таблицей OOM/GC/live-set/wall/throughput по каждому запуску и сводкой
bot × heap.

Статистика производительности использует только валидные запуски; `unstable` —
это `CV > 10%` для `throughput_window` или `wall`. Группы Telebof по
построению содержат только выживших. Никаких выводов сверх таблиц и графиков
не добавляется.
