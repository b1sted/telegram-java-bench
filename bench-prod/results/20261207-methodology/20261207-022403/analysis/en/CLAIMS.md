# CLAIMS

Source: `results/20261207-methodology/20261207-022403`

Every number below is taken from the listed run directories; `runs_glob` is relative to the results root.

Groups whose throughput or wall-time CV exceeds 10% are marked `unstable` in `summary.md`; their medians are still reported but should be treated as noisy.

| claim | value | valid | runs_glob |
|---|---|---|---|
| w3 pengrad HTTPS/H2 delay=30 ms conc=6 throughput | 130.2 messages/s | 3/3 | 20261207-022403/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=6 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-022403/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| w3 pengrad HTTPS/H2 delay=30 ms conc=6 throughput | 163.3 messages/s | 3/3 | 20261207-022403/pengrad-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=6 throughput | 131.0 messages/s | 3/3 | 20261207-022403/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=6 HTTP versions | h1=0 h2=1500 | 3/3 | 20261207-022403/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| w3 telegrambots HTTPS/H2 delay=30 ms conc=6 throughput | 162.1 messages/s | 3/3 | 20261207-022403/telegrambots-w3-prod-javalin-async-h2-tls1-fnone-fs0-fmstream-rnone-sc1500-n0-w150-h2-sem6-disp5-* |
| overall valid fraction | 12/12 (100.0%) | 12/12 | 20261207-022403/* |

