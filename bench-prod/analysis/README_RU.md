# Анализ

> English version: [README.md](README.md)

Постобработка для каталога результатов запусков `bench-prod`.

Скрипты и зависимости общие на верхнем уровне; сгенерированный вывод
разделяется по языкам, чтобы английские и русские графики/таблицы лежали рядом:

```
analysis/
├── analyze.py
├── requirements.txt
├── en/            # English plots, tables, CLAIMS.md and summary.md
└── ru/            # Russian plots, tables, CLAIMS.md and summary.md
```

```bash
python3 -m pip install -r analysis/requirements.txt
python3 analysis/analyze.py --results results/<timestamp> --out analysis/en --lang en
python3 analysis/analyze.py --results results/<timestamp> --out analysis/ru --lang ru
```

`analyze.py` читает `*/run.json` в каталоге результатов. Если этих файлов
нет, он повторно использует `runs.csv`, записанный предыдущим проходом, из
каталога языка (`--out`), поэтому опубликованные таблицы и графики можно
пересобрать из `main` даже без сырых логов.

`--lang` локализует графики, заголовки Markdown-таблиц, `CLAIMS.md` и
`summary.md`. CSV-файлы сохраняют канонические английские имена столбцов;
локализованный текст утверждений также хранится в `tables/claims.csv`.

Выходные данные для каждого языка (`analysis/en/` и `analysis/ru/`):

- `runs.csv`, `groups.csv` — развёрнутые данные по каждому запуску и группе;
- `tables/` — `reliability`, `w1_w2`, `w3`, `w4`, `w5` и `claims` в CSV и
  Markdown;
- `CLAIMS.md` — каждое опубликованное число с `runs_glob`, которое его дало;
- `summary.md` — медианы по сценариям, CV и количество валидных запусков;
- `plots/` — PDF, EPS, SVG и PNG с разрешением 600 DPI:
  - `w1_w2_webhook_throughput` — пропускная способность webhook для библиотек и движков;
  - `w2_ack_latency_p95` — p95 задержки ACK webhook;
  - `w3_tls_h2_throughput` — HTTP/1.1 против HTTPS/1.1 против HTTPS/2;
  - `w4_files_throughput` и `w4_files_gc_memory` — передача файлов и давление
    на heap для каждой библиотеки в режимах `bytes`, `stream` и пропатченном
    `stream-api`;
  - `w4_files_20mb_by_bot_throughput` и `w4_files_20mb_by_bot_memory` —
    передача 5 MB / 20 MB по библиотеке, режиму и лимиту heap, с явными
    маркерами `0/N (fail)` и `n/a` для неудавшихся или отсутствующих серий;
  - `w5_429_strategies` — `none`, `reactive` и `proactive` при 429.

Статистика производительности использует только валидные запуски. Группы, у
которых CV пропускной способности или wall time превышает 10%, помечаются как
`unstable` в `summary.md`; их медианы всё равно приводятся, но их следует
считать шумными. Группы Telebof по построению содержат только выживших.
Никаких выводов сверх таблиц и графиков не добавляется.
