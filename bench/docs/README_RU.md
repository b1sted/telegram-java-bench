# Документация бенчмарка

> English version: [README.md](README.md)

| Документ | Содержание |
| :--- | :--- |
| [`BOTS_REPORT.md`](BOTS_REPORT.md) | Основной отчёт: стенд, архитектура, сценарии, итоговая матрица, результаты по ботам, ограничения |
| [`MOCK_REPORT.md`](MOCK_REPORT.md) | Мок-сервер, генерация корпуса, валидация десериализации, калибровка, приёмка |
| [`RUNNER.md`](RUNNER.md) | Python-раннер: формат матрицы, preflight, возобновление, агрегация |
| [`TELEBOF_RACE.md`](TELEBOF_RACE.md) | Гонка на общем `Request.Builder` в Telebof 2.3.0: симптомы, воспроизведение, первопричина, меры смягчения |
| [`TELEBOF_EXPERIMENTS.md`](TELEBOF_EXPERIMENTS.md) | Эксперименты с Telebof 2.3.0 вне основной матрицы: виртуальные потоки на JDK 25 и 30 прогонов с одним потоком обработчика |
| [`GC_ANALYSIS.md`](GC_ANALYSIS.md) | Анализ GC и live-set для TelegramBots в s1b |
| [`MEM_LIMITS.md`](MEM_LIMITS.md) | Серия ограничений кучи: `-Xmx256m`, поведение при OOM, live set |
| [`S3_D0_ANALYSIS.md`](S3_D0_ANALYSIS.md) | Почему TelegramBots медленнее в s3 sync при нулевой задержке мока |
| [`TUNING_RULES.md`](TUNING_RULES.md) | Точки тюнинга, применяемые единообразно к каждой библиотеке |
| [`TUNING_SNIPPETS.md`](TUNING_SNIPPETS.md) | Минимальные фрагменты тюнинга, использованные для сравнения размера в статье |

Агрегированные числа находятся в [`../results/`](../results/); графики и
таблица утверждений — в [`../analysis/en/`](../analysis/en/) и
[`../analysis/ru/`](../analysis/ru/). Диагностическая серия только для ревью и
её матрицы перечислены в [`../../EVIDENCE.md`](../../EVIDENCE.md).
