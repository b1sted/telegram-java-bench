# Smoke tests

> Русская версия: [README_RU.md](README_RU.md)

Small protocol probes for the three libraries that take part in the benchmark.
Each probe runs a bot against a JDK `HttpServer` stub, so the tests exercise
startup requests, handler dispatch, error handling, and shutdown without the
Netty mock or the corpus generator.

The suite is deliberately separate from `bench/`: it has no benchmark
dependencies, starts in seconds, and is useful when a library upgrade changes
the wire protocol.

## Cases

| Case | What it checks |
| :--- | :--- |
| `startup-*` | Request order and URL format on startup (`getMe`, `deleteWebhook`, `getUpdates`) |
| `handler200-*` | 200 updates with a 50 ms handler and one `sendMessage` per update; thread dumps are captured |
| `exception5-*` | An exception on the fifth update does not stop the bot |
| `send429-*` | `sendMessage` returning HTTP 429 with `retry_after` |
| `updates500-*` | One or repeated HTTP 500 from `getUpdates` |
| `telebof-stop-exit` | `BotClient.stop()` calls `System.exit(1)` |
| `async2000-*` | 2,000 asynchronous `sendMessage` calls |
| `parallel-telegrambots-user` | Library `parallelStream` vs a user-owned parallel stream |
| `virtual-*` | Virtual-thread variants, including pinned-thread traces |

## Run

```bash
cd smoke
./run-all.sh
```

The script builds the four modules, starts the stub on port 8080, runs every
case, and writes `app.log`, `stub.log`, `app.args`, `stub.args`, and `meta.txt`
under `results/<case>/`. Thread dumps are written for the cases that request
them. Set `SKIP_BUILD=1` to reuse an existing build.

The raw logs are not stored in git. `RESULTS.md` contains the findings and the
paths that the logs had during the reference run; rerun the suite to reproduce
them.

## Layout

```text
smoke/
├── stub-server/          # JDK HttpServer Bot API stub
├── smoke-telegrambots/   # TelegramBots 10.4.0 probe
├── smoke-pengrad/        # pengrad 10.4.0 probe
├── smoke-telebof/        # Telebof 2.3.0 probe
├── run-all.sh            # builds and runs every case
├── RESULTS.md            # reference findings
└── gradlew, gradlew.bat  # Gradle 8.13 wrapper
```

The library versions match `bench/` exactly. When you bump one, bump the other
and rerun both the smoke suite and the benchmark acceptance script.
