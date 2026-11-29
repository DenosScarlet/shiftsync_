# Деплой ShiftSync на Render + Neon (бесплатно, без карты)

Схема:

```
Браузер → Render Web Service (Docker, Spring Boot + собранный React)
                     ↓ JDBC (sslmode=require)
                 Neon Postgres (Free)
```

Render отдаёт и фронтенд, и API, и WebSocket с одного домена — CORS не нужен.

---

## 1. Подготовить базу в Neon

1. Зарегистрируйтесь на <https://neon.com> (карта не нужна).
2. Создайте проект:
   - **Region**: `AWS eu-central-1` (Франкфурт) — ближе к Render Frankfurt;
   - **Postgres version**: 17 (подойдёт и другая поддерживаемая);
   - имя базы можно оставить `neondb` или создать `shiftsync`.
3. Откройте **Connection details** и скопируйте:
   - host (без `-pooler`, например `ep-cool-name-123456.eu-central-1.aws.neon.tech`);
   - database, user, password.

Строка вида:

```
postgresql://user:password@ep-xxx.eu-central-1.aws.neon.tech/neondb?sslmode=require
```

Для Spring Boot нужен JDBC-вариант:

```
jdbc:postgresql://ep-xxx.eu-central-1.aws.neon.tech/neondb?sslmode=require
```

> Используйте **direct**-хост (без `-pooler`): Flyway при старте применяет миграции,
> и с прямым подключением меньше сюрпризов. Neon Free допускает 100 CU-часов и 1 ГБ —
> для учебного проекта с запасом.

---

## 2. Выложить проект на GitHub

Локальный git-репозиторий уже создан (ветка `main`) и в него сделан первый коммит.
GitHub Desktop 3.7.1 на компьютере уже установлен, а `git` в PATH нет — для
публикации это не мешает.

1. Откройте **GitHub Desktop** → **File → Add local repository** → `E:\shiftsync`.
2. Нажмите **Publish repository**.
   Можно выбрать **Private**: Render подключается к приватным репозиториям через
   GitHub App и прав на чтение достаточно.
3. Ветка должна остаться `main`.

Если хочется пользоваться `git` и в терминале:

```powershell
winget install --id Git.Git -e
```

После установки перезапустите терминал.

В проекте уже подготовлены:

- `Dockerfile` — сборка фронтенда, Maven-сборка и runtime на Java 25;
- `.dockerignore` — не тащит `node_modules`, `target` и старую статику в образ;
- `render.yaml` — Blueprint для Render;
- `src/main/resources/application-prod.yml` — настройки для прода;
- `server.port: ${PORT:8080}` в `application.yaml`;
- `resolve.dedupe` в `frontend/vite.config.js` — одна копия React.

Дальше каждый коммит в `main`, отправленный на GitHub, Render будет
пересобирать и деплоить автоматически.

---

## 3. Создать сервис в Render

### Вариант А — через Blueprint (проще)

1. <https://dashboard.render.com> → **New** → **Blueprint**.
2. Подключите GitHub-репозиторий.
3. Render прочитает `render.yaml` и попросит заполнить переменные с `sync: false`:
   - `SPRING_DATASOURCE_URL` — JDBC-строка из шага 1;
   - `SPRING_DATASOURCE_USERNAME`;
   - `SPRING_DATASOURCE_PASSWORD`.
4. `JWT_SECRET` Render сгенерирует сам. Нажмите **Apply**.

### Вариант Б — вручную

1. **New** → **Web Service** → подключите репозиторий.
2. Настройки:
   - **Language/Runtime**: Docker;
   - **Plan**: Free;
   - **Region**: Frankfurt;
   - **Dockerfile Path**: `./Dockerfile`;
   - **Health Check Path**: `/actuator/health`.
3. Добавьте переменные окружения:

| Переменная | Значение |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `JWT_SECRET` | случайная строка **не короче 32 байт** |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<neon-host>/<db>?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` | пользователь Neon |
| `SPRING_DATASOURCE_PASSWORD` | пароль Neon |
| `JAVA_TOOL_OPTIONS` | `-XX:MaxRAMPercentage=65 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError` |
| `APP_WEBSOCKET_ALLOWED_ORIGIN_PATTERNS` | `*` |

Сгенерировать секрет в PowerShell:

```powershell
$b = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Fill($b)
[Convert]::ToBase64String($b)
```

---

## 4. Первый деплой

Render соберёт образ (Node → Maven → JRE) и запустит контейнер.

В логах должно быть:

```
Successfully applied 6 migrations to schema "public"
Started ShiftsyncApplication in ... seconds
```

После статуса **Live** откройте `https://<service-name>.onrender.com`.

Проверьте:

- регистрацию и вход;
- создание группы и записи в расписании;
- чат (WebSocket);
- обновление страницы на внутреннем маршруте (`/#/groups/1`) — должен отработать `HashRouter`.

---

## 5. Локальная проверка образа (по желанию)

Собрать образ:

```powershell
docker build -t shiftsync .
```

Поднять локальный Postgres из `compose.yaml`:

```powershell
docker compose up -d postgres
```

Запустить контейнер (Windows/Docker Desktop — `host.docker.internal`):

```powershell
docker run --rm -p 8080:8080 `
  -e SPRING_PROFILES_ACTIVE=prod `
  -e JWT_SECRET=local-secret-key-0123456789abcdef0123456789abcdef `
  -e SPRING_DATASOURCE_URL="jdbc:postgresql://host.docker.internal:5432/shiftsync" `
  -e SPRING_DATASOURCE_USERNAME=shiftsync `
  -e SPRING_DATASOURCE_PASSWORD=shiftsync `
  shiftsync
```

Проверка:

```powershell
curl http://localhost:8080/actuator/health
# {"status":"UP"}
```

Остановить базу:

```powershell
docker compose down
```

---

## 6. Что важно знать про free-план Render

- **Сон через 15 минут** без HTTP/WebSocket-трафика. Первый запрос после сна
  поднимает сервис за ~1–2 минуты (JVM стартует дольше, чем Node/Python).
- **750 часов/месяц** на free-инстансы. Если сервис не спит круглосуточно,
  лимита хватает с запасом.
- **512 МБ RAM / 0.1 CPU**. JVM ограничена 65% памяти (~333 МБ heap); при OOM
  контейнер перезапустится. Если не хватает — уменьшите `MaxRAMPercentage`
  до `55` и `maximum-pool-size` до `3`.
- **Файловая система эфемерна** — это нормально: приложение stateless,
  данные в Neon.
- **Бесплатный Postgres Render не используем**: он удаляется через 30 дней.
- **WebSocket** поддерживается. При засыпании сервиса соединение рвётся,
  STOMP-клиент переподключается.
- **Домен** `*.onrender.com` и HTTPS — бесплатно.

---

## 7. Если что-то пошло не так

| Симптом | Причина / решение |
|---|---|
| `Connection refused` / `The connection attempt failed` | Неверный host/port или нет `?sslmode=require` в JDBC-URL |
| `password authentication failed` | Проверьте user/password из Neon (не из старой строки) |
| `Flyway ... failed` | Смотрите логи миграции; база должна быть пустой или уже с историей Flyway |
| `Port 10000 not bound` | Проверьте, что в `application.yaml` есть `server.port: ${PORT:8080}` |
| 502 после деплоя | Сервис ещё стартует; подождите 1–2 минуты, проверьте `/actuator/health` |
| OOM / контейнер перезапускается | Уменьшите `MaxRAMPercentage`, пул Hikari, число потоков Tomcat |
| `Cannot read properties of null (reading 'useRef')` | В бандле две копии React. Проверьте `cd frontend; npm ls react` — должна быть одна версия `deduped`; корневой `node_modules` должен отсутствовать |
| Старая версия после деплоя | Service worker кэширует `/assets/*`; сделайте hard reload (Ctrl+F5) |

---

## 8. Ограничения и безопасность

- `JWT_SECRET` должен быть **не короче 32 байт** — это проверяется в `SecurityConfig`.
- Не коммитьте реальные значения `SPRING_DATASOURCE_*` и `JWT_SECRET`.
- `APP_WEBSOCKET_ALLOWED_ORIGIN_PATTERNS=*` допустим для учебного проекта;
  после появления постоянного домена лучше указать `https://<app>.onrender.com`.
- `/actuator/health` открыт специально для health check; остальные actuator-эндпоинты
  не экспортируются.

---

## 9. Что уже проверено локально

- `docker build -t shiftsync:local .` проходит целиком (Node → Maven → JRE),
  образ ~690 МБ;
- контейнер с профилем `prod` стартует, Flyway применяет/валидирует 6 миграций;
- `/actuator/health` отвечает `200 {"status":"UP"}`;
- фронтенд в образе открывается без ошибки `Cannot read properties of null
  (reading 'useRef')` — в бандле одна копия React (`npm ls react` → одна версия);
- регистрация, создание группы и чат через WebSocket работают на этом же образе
  с локальным Postgres 17.

То есть в Render уезжает ровно та конфигурация, которая уже проверена.

