// Реверс-прокси ShiftSync на Cloudflare Workers.
//
// Зачем: Render отдаёт приложение с IP-диапазона 216.24.57.0/24, который
// недоступен из России (TLS-сессия рвётся на handshake при любом SNI).
// Обычные IP Cloudflare доступны, поэтому браузер ходит на *.workers.dev,
// а воркер уже сам обращается к Render из сети Cloudflare.
//
// WebSocket (STOMP на /ws) проходит насквозь: запрос клонируется целиком,
// включая заголовок Upgrade, а ответ 101 возвращается клиенту как есть.

const ORIGIN = "shiftsync-c22s.onrender.com";

const WAKE_PAGE = `<!doctype html>
<html lang="ru">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta http-equiv="refresh" content="15">
<title>ShiftSync просыпается</title>
<style>
  :root { color-scheme: dark light; }
  body {
    margin: 0; min-height: 100vh; display: grid; place-items: center;
    font: 16px/1.5 system-ui, -apple-system, "Segoe UI", sans-serif;
    background: #0f1115; color: #e8eaed; text-align: center; padding: 24px;
  }
  .card { max-width: 32rem; }
  h1 { font-size: 1.25rem; margin: 0 0 .5rem; }
  p { margin: .25rem 0; color: #9aa0a6; }
  .dot { display: inline-block; width: .6rem; height: .6rem; border-radius: 50%;
         background: #f9ab00; margin-right: .5rem; animation: pulse 1.4s infinite; }
  @keyframes pulse { 0%,100% { opacity: .3 } 50% { opacity: 1 } }
  .small { font-size: .85rem; margin-top: 1rem; }
</style>
</head>
<body>
  <div class="card">
    <h1><span class="dot"></span>Сервис просыпается</h1>
    <p>Бесплатный инстанс Render засыпает без трафика.</p>
    <p>Первый запуск занимает до двух минут — страница обновится сама.</p>
    <p class="small">Если через 3 минуты всё ещё видите это сообщение, обновите страницу вручную.</p>
  </div>
  <script>
    setTimeout(() => location.reload(), 20000);
  </script>
</body>
</html>`;

const COLD_START_STATUSES = new Set([502, 503, 504, 524]);

export default {
  async fetch(request) {
    const target = new URL(request.url);
    target.protocol = "https:";
    target.hostname = ORIGIN;
    target.port = "";

    let upstream;
    try {
      // Request клонируется целиком: метод, тело, заголовки (включая Upgrade).
      upstream = await fetch(new Request(target.toString(), request));
    } catch (err) {
      return wakePage();
    }

    // 101 Switching Protocols возвращаем как есть, иначе сломается WebSocket.
    if (upstream.webSocket) {
      return upstream;
    }

    // Cloudflare отдаёт 524, если Render не ответил за ~100 с (холодный старт).
    if (COLD_START_STATUSES.has(upstream.status)) {
      const contentType = upstream.headers.get("content-type") || "";
      if (!contentType.includes("text/html")) {
        return upstream;
      }
      return wakePage();
    }

    return upstream;
  },

  // Cron Trigger: раз в 10 минут в рабочие часы держим Render «тёплым»,
  // чтобы днём не было двухминутного холодного старта.
  async scheduled(_event, _env, ctx) {
    ctx.waitUntil(
      fetch(`https://${ORIGIN}/actuator/health`, {
        headers: { "user-agent": "shiftsync-warmup" },
      }).catch(() => {}),
    );
  },
};

function wakePage() {
  return new Response(WAKE_PAGE, {
    status: 503,
    headers: {
      "content-type": "text/html; charset=utf-8",
      "cache-control": "no-store, must-revalidate",
      "retry-after": "20",
    },
  });
}
