# Series `20261211-181207`: w3 over a shaped network

> Русская версия: [README_RU.md](README_RU.md)

Production-like w3 diagnostic with the mock moved into an isolated Linux
network namespace and `tc netem` applied to both veth legs. This is the series
behind the "RTT 15 ms, 0.5% loss, concurrency 64" table and the netem discussion
in the article.

- matrix: `bench-prod/runner/matrix-prod-netem-10of10.json`
- runs: 30 (6 groups × 5 runs), all 30 valid
- bots: `baseline`, `pengrad`, `telegrambots`
- protocols: HTTPS/1.1 (`h1`) and HTTPS/H2 (`h2`)
- sends: 5,000 per run, warm-up 500, `CONCURRENCY = 64`, server delay 0 ms
- heap: `-Xms2g -Xmx2g -XX:+UseG1GC`
- network: end-to-end RTT ≈ 15 ms (± 3 ms jitter), ≈ 0.5% packet loss
  (the script applies half of the delay/jitter/loss on each leg)

## Exact commands

All commands are run from `bench-prod/`. `up` recreates the
`tgbench-mock` namespace and the `veth-bot` ↔ `veth-mock` pair, so the mock is
reachable at `10.200.1.2`; the defaults of the script are already
`15 ms / 3 ms / 0.5%`.

```bash
cd bench-prod

sudo scripts/netem-ns.sh up --delay-ms 15 --jitter-ms 3 --loss-pct 0.5
sudo scripts/netem-ns.sh status
sudo -E python3 runner/runner.py run --matrix runner/matrix-prod-netem-10of10.json
sudo scripts/netem-ns.sh down
```

`sudo -E` keeps the caller environment (in particular `JAVA_HOME` and `PATH`)
for the runner; without it the runner may pick a different JDK. The series
directory is chosen by the runner; to reproduce into a separate directory, add
`--run-dir results/20261211-181207-repro` to the `runner.py run` command.

## Result

Medians from [`summary.md`](summary.md):

| bot | HTTPS/1.1, msg/s | HTTPS/H2, msg/s | H2 loss |
| :--- | ---: | ---: | ---: |
| `baseline` | 3,460 (CV 4.1%) | 2,500 (CV 4.5%) | −27.7% |
| `pengrad` | 3,320 (CV 1.8%) | 2,820 (CV 1.7%) | −15.1% |
| `telegrambots` | 3,300 (CV 7.7%) | 2,890 (CV 2.5%) | −12.4% |

Raw `run.json`, `matrix.json`, `host.json` and `PROGRESS.md` are stored
unpacked; the per-run logs and dumps are in `raw-artifacts.tar.zst`.
