# Обзор библиотек

> English version: [README.md](README.md)

Сравнение на уровне исходного кода четырёх Java-библиотек Telegram Bot API,
рассматриваемых для бенчмарка. Таблица — это краткая версия; заметки по каждой
библиотеке находятся в других файлах в этом каталоге.

Данные основаны на коде в `libs/` на указанных тегах. Даты — это даты коммитов
тегов (а не даты публикации в Maven Central).

Заметки по библиотекам: [`TelegramBots.md`](TelegramBots.md),
[`java-telegram-bot-api.md`](java-telegram-bot-api.md),
[`Telebof.md`](Telebof.md), [`TeleightBots.md`](TeleightBots.md).
Минимальные примеры интеграции находятся в [`BOOTSTRAP.md`](BOOTSTRAP.md).

Исходники библиотек не включены в этот репозиторий. Запустите
[`../scripts/fetch-libs.sh`](../scripts/fetch-libs.sh), чтобы выгрузить точные
теги и коммиты в игнорируемый git каталог `libs/`. В заметках ниже используются
пути вида `libs/TelegramBots/...` относительно корня репозитория.

| Параметр | TelegramBots | Java API (pengrad) | Teleight Bots | Telebof |
|---|---|---|---|---|
| Версия / тег | 10.4.0 / `v10.4.0` | 10.4.0 / `10.4.0` | 1.3.0 / `v1.3.0` | 2.3.0 / `v2.3.0` |
| Дата тега | 2026-11-24 | 2026-11-21 | 2026-05-08 | 2026-11-10 |
| Мин. JDK | 17 | 8 | **25** (toolchain) | 21 |
| Сборка | Maven | Gradle | Gradle (Kotlin DSL) | Maven |
| Maven-координаты | `org.telegram:telegrambots-longpolling:10.4.0` + `telegrambots-client:10.4.0` | `com.github.pengrad:java-telegram-bot-api:10.4.0` | `org.teleight:TeleightBots:1.3.0` | `io.github.natanimn:telebof:2.3.0` |
| Переопределение базового URL методов | Да: `TelegramUrl(schema,host,port)`, без префикса пути | Да: `Builder.apiUrl(...)` | Да: `LongPollingBotSettings.endpointUrl(...)` | Да, но **строка формата**: `localBotApiUrl("http://host/bot%s/%s")` |
| Переопределение URL файлов | **Нет**: жёстко задан `https://api.telegram.org/file/...` | Да: `Builder.fileApiUrl(...)` | Номинально да, но в шаблоне есть лишний сегмент-токен — практически нет | **Нет**: жёстко задан `https://api.telegram.org/file/...` |
| HTTP-клиент | OkHttp 4.12.0 | OkHttp 5.3.2 | `java.net.http.HttpClient` (JDK) | OkHttp 5.0.0-alpha.12 |
| Замена HTTP-клиента | Да: конструкторы/`Supplier<OkHttpClient>` | Да: `Builder.okHttpClient(...)` | Нет | Нет |
| JSON | Jackson 3.0.3 (`tools.jackson`), тело JSON | Gson 2.14.0, тело **form-urlencoded** | Jackson 3.1.3 (`tools.jackson`), тело JSON | Gson 2.10.1, тело JSON |
| Кто вызывает обработчик | Поток polling'а ставит задачи в очередь в single-thread executor на каждого потребителя (non-daemon) | Поток OkHttp Dispatcher (внутри колбэка), синхронно | `ForkJoinPool.commonPool()` (или поток polling'а, если нет слушателей) | `newFixedThreadPool(numThreads)` (по умолчанию 2) или executor виртуальных потоков |
| Размер пула по умолчанию | 1 поток на потребителя | 0 (нет пула; поток колбэка) | commonPool: `CPU-1` | 2 потока |
| Свой Executor / виртуальные потоки | Да: реализовать `LongPollingUpdateConsumer` | Ничего встроенного; только ручная выгрузка в `process` | Нет; commonPool жёстко задан | Нет; только `numThreads(n)` или `useVirtualThread(true)` |
| Асинхронная отправка | `CompletableFuture<T> executeAsync(...)` на OkHttp Dispatcher | `Cancellable execute(req, Callback)` на OkHttp Dispatcher | `CompletableFuture<R> execute(...)`; новый виртуальный поток + блокирующий `HttpClient.send` на каждый вызов | `.await()` / `.await(callback)` на OkHttp Dispatcher |
| Лимиты асинхронности по умолчанию | Зависит от клиента: 64/5 (клиент по умолчанию) или 100/100 (фабрика) | 64/5 | Нет счётчика; 20k вызовов → 20k виртуальных потоков | 64/5 |
| Маршрутизация | Ручной `if/else` в потребителе | Ручной `if/else` в `UpdatesListener.process` | События по классу + `CommandManager` (HashMap); без аннотаций | Лямбды + фильтры или аннотации (`@MessageHandler`), линейный перебор, первое совпадение |
| Повторы / 429 по умолчанию | Нет в клиенте; в polling — экспоненциальный backoff при ошибках `getUpdates` | Нет | Нет; 429 → `RateLimitException` без `retry_after`; `getUpdates` при ошибке — горячий цикл | Синхронно: 5 попыток только при `SocketTimeoutException` (1 с); 429 → `FloodError` (код 420), без повтора; polling спит `retry_after` |
| Запросы при старте | `deleteWebhook` → `getUpdates` | `getUpdates` | `getMe` → `getUpdates` | `getMe` → `getUpdates(offset=-1)` → `getUpdates` |
| Основные риски для бенчмарка | Обязательный `deleteWebhook`; неограниченная очередь потребителя; `parallelStream` по батчу; non-daemon потоки | Обработчик на потоке Dispatcher; polling останавливается, пока обработчик спит; исключение останавливает polling; общий 64/5 | JDK 25; commonPool; нет backpressure; горячий цикл 429; некорректный URL файлов | `localBotApiUrl` без `%s/%s` ломает маршрутизацию; `System.exit(1)`; логирование тела каждого ответа; 2 потока; alpha-версия OkHttp |

## Библиотеки, которые нельзя подключить к моку без форка или прокси

Для сценариев **getUpdates + sendMessage** (то, что нужно бенчмарку) подключаются все четыре, но с оговорками:

- **Telebof** — только если использовать `localBotApiUrl("http://localhost:8080/bot%s/%s")`. Вариант из документации (`"http://localhost:8080/bot"`) приведёт к тому, что все методы будут обращаться к одному и тому же URL; мок не сможет различить `getMe`/`getUpdates`/`sendMessage`. Это не требует форка, но требует знания о строке формата.
- **Teleight Bots** — подключается, но требует **JDK 25**. Если стенд работает на JDK 21, библиотеку нельзя запустить без смены JDK (не форк, но организационное ограничение).
- **TelegramBots** — подключается; обязателен ответ `{"ok":true,"result":true}` на `deleteWebhook`.

Для **скачивания файлов** без форка/прокси не подключаются:

- **TelegramBots** — `File.getFileUrl` жёстко задан как `https://api.telegram.org/file/...` (`.../meta/api/objects/File.java:61-65`).
- **Teleight Bots** — шаблон `endpoint + "/" + token + "/file/bot%s/%s"` даёт некорректный путь для стандартного локального Bot API (`libs/TeleightBots/src/main/java/org/teleight/teleightbots/files/FileDownloaderImpl.java:36`).
- **Telebof** — `FILE_URL` жёстко задан как `https://api.telegram.org/file/bot%s/%s` (`.../requests/Api.java:62`).

**Java API (pengrad)** — единственная, где и методы, и файлы переопределяются «из коробки» (`apiUrl` + `fileApiUrl`).

## Рекомендация: что включить в бенчмарк

1. **Включить все четыре** в сценарии 1–3, если:
   - стенд может использовать JDK 25 (для Teleight);
   - для Telebof зафиксирован `localBotApiUrl("http://localhost:8080/bot%s/%s")`.

2. **Разделить сравнение на две группы:**
   - «классические»: TelegramBots, pengrad, Telebof — все на OkHttp, с явно зафиксированными клиентами/диспетчерами;
   - «виртуальные потоки / common-pool»: Teleight — отдельный прогон, потому что модель радикально другая (новый виртуальный поток на каждый запрос, commonPool для обработки).

3. **Сценарий 2 (Thread.sleep(50))** — самый показательный:
   - TelegramBots: 1 поток потребителя → строго последовательно;
   - pengrad: обработчик на потоке Dispatcher → последовательно и блокирует polling;
   - Telebof: 2 потока по умолчанию;
   - Teleight: commonPool (CPU-1), без гарантии порядка.
   Это не «один и тот же бот» с точки зрения параллелизма; для честности нужно либо зафиксировать `numThreads`, либо явно описать модель.

4. **Сценарий 3 (20k sendMessage)**:
   - TelegramBots/pengrad/Telebof: OkHttp Dispatcher; зафиксировать `maxRequests`/`maxRequestsPerHost` (64/5 или 100/100) и не менять их между прогонами;
   - Teleight: неограниченное число виртуальных потоков; результаты напрямую несравнимы, но интересны как «агрессивный» вариант.

5. **Исключить/пометить:**
   - Teleight — если JDK 25 недоступен; иначе включить с пометкой.
   - Telebof — не исключать, но обязательно проверить формат URL и устранить риск `System.exit` (например, мок не должен возвращать ошибки, приводящие к `TelegramError`).
   - Для всех: отключить отладочное логирование/логирование тела, иначе результаты искажаются.

6. **Мок-сервер должен поддерживать:**
   - `POST /bot<token>/getMe` (Teleight, Telebof);
   - `POST /bot<token>/deleteWebhook` → `{"ok":true,"result":true}` (TelegramBots);
   - `POST /bot<token>/getUpdates` (все);
   - `POST /bot<token>/sendMessage` (все);
   - пути без учёта регистра, потому что TelegramBots использует нижний регистр `getupdates`/`sendmessage`;
   - тела JSON и form-urlencoded (pengrad — form).
