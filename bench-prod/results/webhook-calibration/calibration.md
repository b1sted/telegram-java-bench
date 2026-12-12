# WebhookPusher calibration

> Русская версия: [calibration_RU.md](calibration_RU.md)

mock CPUs: `12-19`; load CPUs: `0-11`

```
CALIBRATE mode=webhook connections=128 durationSec=0.82 requests=50000 rps=61125.4 p50_ms=1.686 p99_ms=8.057 errors=0 webhook_sent=50000 webhook_ack_ok=50000 webhook_non_200=0 targetRps=50000 targetMet=true
CALIBRATE_JSON {"mode":"webhook","connections":128,"durationSec":0.818,"requests":50000,"rps":61125.353,"p50_ms":1.686,"p99_ms":8.057,"errors":0,"webhook_sent":50000,"webhook_ack_ok":50000,"webhook_non_200":0,"targetRps":50000,"targetMet":true}
```
