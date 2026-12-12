# Progress

- matrix: `runner/matrix-prod-smoke.json`
- started: 20261205-143000
- jdk: `/usr/lib/jvm/java-21-openjdk`
- resume: `python3 runner/runner.py run --matrix runner/matrix-prod-smoke.json --resume --run-dir results/20261205-143000`


## Preflight 20261205-143000
- governor: performance
- jdk: openjdk version "21.0.13.1" 2026-11-17 (`/usr/lib/jvm/java-21-openjdk`)
- bot CPUs: `0-11` (12 logical)
- mock CPUs: `12-19` (8 logical)
- foreign java: 0
- sensors: temp=[16.8, 27.8, 49.0] C, freq=3990.7/4725.5/5300.0 MHz (min/avg/max)

- [1/3] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-1`: diagnostic (6.3s)
- [2/3] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-1`: ok (15.8s)
- [3/3] `baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-1`: ok (26.9s)

Finished 2026-12-05T14:30:52: 3 runs, 0 invalid this session, 0 skipped.
