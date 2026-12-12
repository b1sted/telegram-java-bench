# Серия `20261211-181207`: w3 на профилированной сети

> English version: [README.md](README.md)

Диагностика w3, приближенная к production, с моком, перенесённым в
изолированное сетевое пространство имён Linux, и `tc netem`, применённым к
обоим плечам veth. Это серия, лежащая в основе таблицы «RTT 15 ms, 0.5% loss,
concurrency 64» и обсуждения netem в статье.

- матрица: `bench-prod/runner/matrix-prod-netem-10of10.json`
- запуски: 30 (6 групп × 5 запусков), все 30 валидны
- боты: `baseline`, `pengrad`, `telegrambots`
- протоколы: HTTPS/1.1 (`h1`) и HTTPS/H2 (`h2`)
- отправки: 5,000 на запуск, прогрев 500, `CONCURRENCY = 64`, задержка сервера 0 мс
- heap: `-Xms2g -Xmx2g -XX:+UseG1GC`
- сеть: сквозной RTT ≈ 15 мс (± 3 мс джиттер), ≈ 0.5% потерь пакетов
  (скрипт применяет половину задержки/джиттера/потерь на каждое плечо)

## Точные команды

Все команды выполняются из `bench-prod/`. `up` пересоздаёт пространство имён
`tgbench-mock` и пару `veth-bot` ↔ `veth-mock`, так что мок доступен по адресу
`10.200.1.2`; значения по умолчанию в скрипте уже
`15 ms / 3 ms / 0.5%`.

```bash
cd bench-prod

sudo scripts/netem-ns.sh up --delay-ms 15 --jitter-ms 3 --loss-pct 0.5
sudo scripts/netem-ns.sh status
sudo -E python3 runner/runner.py run --matrix runner/matrix-prod-netem-10of10.json
sudo scripts/netem-ns.sh down
```

`sudo -E` сохраняет окружение вызывающего пользователя (в частности
`JAVA_HOME` и `PATH`) для раннера; без него раннер может выбрать другой JDK.
Каталог серии выбирается раннером; чтобы воспроизвести в отдельный каталог,
добавьте `--run-dir results/20261211-181207-repro` к команде `runner.py run`.

## Результат

Медианы из [`summary.md`](summary.md):

| бот | HTTPS/1.1, msg/s | HTTPS/H2, msg/s | Потери H2 |
| :--- | ---: | ---: | ---: |
| `baseline` | 3,460 (CV 4.1%) | 2,500 (CV 4.5%) | −27.7% |
| `pengrad` | 3,320 (CV 1.8%) | 2,820 (CV 1.7%) | −15.1% |
| `telegrambots` | 3,300 (CV 7.7%) | 2,890 (CV 2.5%) | −12.4% |

Сырые `run.json`, `matrix.json`, `host.json` и `PROGRESS.md` хранятся
распакованными; логи и дампы по каждому запуску находятся в
`raw-artifacts.tar.zst`.
