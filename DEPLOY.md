# Деплой ShiftSync на Render + Neon (бесплатно, без карты)

Схема:

```
Браузер → Render Web Service (Docker, Spring Boot + собранный React)
                     ↓ JDBC (sslmode=require)
                 Neon Postgres (Free)
```

Render отдаёт и фронтенд, и API, и WebSocket с одного домена — CORS не нужен.

**Рабочий адрес: <https://shiftsync.denosscarlet.workers.dev>** (Cloudflare Worker,
открывается из России без VPN). Прямой адрес Render
`https://shiftsync-c22s.onrender.com` работает только через VPN.

> **Доступ из России.** IP-диапазон Render (`216.24.57.0/24`) недоступен
> у российских провайдеров: TCP-соединение устанавливается, но TLS-сессия
> рвётся на handshake при любом SNI. Поэтому `https://<service>.onrender.com`
> открывается только через VPN. Обход — бесплатный реверс-прокси на
> Cloudflare Workers (раздел 3.1): браузер ходит на `*.workers.dev`,
> а воркер — на Render из сети Cloudflare. Свой домен на Render эту проблему
> не решает: DNS всё равно приведёт на те же заблокированные IP.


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
| `JAVA_TOOL_OPTIONS` | `-XX:MaxRAMPercentage=65 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:+PerfDisableSharedMem -XX:+ExitOnOutOfMemoryError` |
| `APP_WEBSOCKET_ALLOWED_ORIGIN_PATTERNS` | `*` |

Сгенерировать секрет в PowerShell:

```powershell
$b = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Fill($b)
[Convert]::ToBase64String($b)
```

---

## 3.1. Прокси на Cloudflare Workers (доступ без VPN)

Каталог `infra/cloudflare-worker`:

- `wrangler.toml` — конфиг воркера и cron-триггер прогрева;
- `src/index.js` — прокси на Render и заглушка «сервис просыпается».

Текущий деплой:

| Параметр | Значение |
|---|---|
| Воркер | `shiftsync` |
| workers.dev-поддомен | `denosscarlet` |
| Адрес | <https://shiftsync.denosscarlet.workers.dev> |
| Account ID | `6cfdce6175dbed2a9159e1165281ad4d` |

Передеплой после правок:

```powershell
cd infra/cloudflare-worker
npx wrangler login      # один раз, откроется браузер
npx wrangler deploy
```

Первый деплой в новом аккаунте требует зарегистрировать workers.dev-поддомен.
`wrangler deploy` пытается сделать это сам (именем воркера); если имя занято —
поддомен можно задать через API:

```powershell
$tok = (Get-Content "$env:APPDATA\xdg.config\.wrangler\config\default.toml" -Raw |
  Select-String 'oauth_token\s*=\s*"([^"]+)"').Matches[0].Groups[1].Value
Invoke-RestMethod "https://api.cloudflare.com/client/v4/accounts/<account_id>/workers/subdomain" `
  -Method Put -Headers @{ Authorization = "Bearer $tok" } `
  -ContentType "application/json" -Body '{"subdomain":"denosscarlet"}'
```

Что делает воркер:

- клонирует запрос целиком (метод, тело, заголовки, `Upgrade`) и меняет
  только хост на `shiftsync-c22s.onrender.com`; ответ, включая
  `101 Switching Protocols`, возвращается клиенту как есть — STOMP работает;
- если Render не ответил за ~100 с (`502/503/504/524` — холодный старт),
  отдаёт страницу «Сервис просыпается» с автообновлением, а не ошибку Cloudflare;
- по cron `*/10 5-20 * * *` пингует `/actuator/health`, чтобы днём сервис
  не засыпал.

Про лимиты:

- Workers Free — 100 000 запросов в сутки, WebSocket-сообщения не считаются;
- прогрев идёт с 05:00 до 20:50 UTC (08:00–23:50 МСК) — это ~16 ч/сутки,
  примерно 500 ч/мес из 750 бесплатных часов Render. Ночью сервис спит,
  первый заход может показать заглушку на 1–2 минуты.

Полезное:

```powershell
npx wrangler tail                 # логи воркера в реальном времени
npx wrangler deploy --dry-run     # проверить конфиг без публикации
```

Если адрес Render когда-нибудь изменится, поправьте константу `ORIGIN`
в `src/index.js` и передеплойте воркер. Свой домен можно позже навесить
прямо на воркер (Workers → Custom Domain) — бесплатно.

### Почему не помог бы свой домен на Render

Диагностика без VPN (ноябрь 2026, московский провайдер):

```
DNS  shiftsync-c22s.onrender.com → CNAME …cdn.cloudflare.net → 216.24.57.16/18
TCP  443 до 216.24.57.16          → соединяется
TLS  с любым SNI                  → обрыв на handshake
TLS  до Cloudflare 104.18.x/8.6.x → OK (neon.tech, github.com работают)
```

То есть режется сам IP-диапазон Render, а не имя. CNAME с красивым доменом
привёл бы на те же адреса. А `*.workers.dev` резолвится в обычные адреса
Cloudflare, которые доступны.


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

- **Сон через 15 минут** без HTTP/WebSocket-трафика. Старт JVM на free-плане —
  **~55 с** после включения `-XX:TieredStopAtLevel=1` (было ~123 с).
- **750 часов/месяц** на free-инстансы. Прогрев воркера держит сервис тёплым
  ~16 ч/сутки ≈ 500 ч/мес, остальное — запас.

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
| Сайт не открывается без VPN | Проверьте, что заходите на `https://shiftsync.denosscarlet.workers.dev`, а не на `*.onrender.com` (IP Render заблокированы в РФ) |
| `524` или страница «Сервис просыпается» | Render спит; подождите ~1 минуту, страница обновится сама |
| Воркер отдаёт 502/503 | Render недоступен: смотрите логи сервиса в Render Dashboard |

---

## 8. Ограничения и безопасность

- `JWT_SECRET` должен быть **не короче 32 байт** — это проверяется в `SecurityConfig`.
- Не коммитьте реальные значения `SPRING_DATASOURCE_*` и `JWT_SECRET`.
- `APP_WEBSOCKET_ALLOWED_ORIGIN_PATTERNS=*` допустим для учебного проекта;
  после появления постоянного домена лучше указать `https://shiftsync.denosscarlet.workers.dev`.
- `/actuator/health` открыт специально для health check; остальные actuator-эндпоинты
  не экспортируются.

---

## 9. Что уже проверено

### Локально

- `docker build -t shiftsync:local .` проходит целиком (Node → Maven → JRE),
  образ ~690 МБ;
- контейнер с профилем `prod` стартует, Flyway применяет/валидирует 6 миграций;
- `/actuator/health` отвечает `200 {"status":"UP"}`;
- фронтенд в образе открывается без ошибки `Cannot read properties of null
  (reading 'useRef')` — в бандле одна копия React (`npm ls react` → одна версия);
- регистрация, создание группы и чат через WebSocket работают на этом же образе
  с локальным Postgres 17.

### В проде (Render + Neon + Cloudflare Worker)

- сервис `srv-dc62i849v7es73cgar30`, регион Frankfurt, план free;
- Flyway применил 6 миграций к Neon, `/actuator/health` → `UP`;
- старт JVM с новыми флагами: `Started ShiftsyncApplication in 55.7 seconds`;
- через воркер: `GET /` → 200 (921 байт), `/assets/index-*.js` → 200 (~307 КБ),
  `/actuator/health` → `{"status":"UP"}`;
- WebSocket: рукопожатие `/ws` → `101 Switching Protocols`, сообщение в чате
  доставляется, статус «Онлайн» отображается;
- регистрация, создание группы и чат проверены в браузере **без VPN** по адресу
  <https://shiftsync.denosscarlet.workers.dev>.


