# CLAIMS

Source: `results/20261207-methodology/20261207-005901`

Every number below is taken from the listed run directories; `runs_glob` is relative to the results root.

Groups whose throughput or wall-time CV exceeds 10% are marked `unstable` in `summary.md`; their medians are still reported but should be treated as noisy.

| claim | value | valid | runs_glob |
|---|---|---|---|
| w5 baseline none delivery time | 369 ms, delivered 41/1200 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 baseline none 429 responses | 1159 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 baseline proactive delivery time | 42895 ms, delivered 1200/1200 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 baseline proactive 429 responses | 4 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 baseline reactive delivery time | 41342 ms, delivered 1200/1200 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 baseline reactive 429 responses | 39 | 5/5 | 20261207-005901/baseline-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad none delivery time | 303 ms, delivered 39/1200 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad none 429 responses | 1161 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad proactive delivery time | 42895 ms, delivered 1200/1200 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad proactive 429 responses | 4 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad reactive delivery time | 41270 ms, delivered 1200/1200 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 pengrad reactive 429 responses | 39 | 5/5 | 20261207-005901/pengrad-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 telebof none delivery time | 333 ms, delivered 40/1200 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 telebof none 429 responses | 1160 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 telebof proactive delivery time | 42865 ms, delivered 1200/1200 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 telebof proactive 429 responses | 4 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 telebof reactive delivery time | 41295 ms, delivered 1200/1200 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 telebof reactive 429 responses | 39 | 2/2 | 20261207-005901/telebof-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots none delivery time | 403 ms, delivered 40/1200 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots none 429 responses | 1160 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rnone-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots proactive delivery time | 42870 ms, delivered 1200/1200 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots proactive 429 responses | 4 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rproactive-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots reactive delivery time | 41387 ms, delivered 1200/1200 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| w5 telegrambots reactive 429 responses | 39 | 5/5 | 20261207-005901/telegrambots-w5-prod-javalin-async-h1-tls0-fnone-fs0-fmstream-rreactive-sc1200-n0-w100-realistic-burst-* |
| overall valid fraction | 51/51 (100.0%) | 51/51 | 20261207-005901/* |

