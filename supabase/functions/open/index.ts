// Страница-переход для ссылок на приложения. Открывает DroidStore на телефоне, а если его нет — показывает текст.
// Деплой: имя функции open. ВАЖНО: в настройках функции выключите "Verify JWT" (иначе браузер получит 401).
Deno.serve((req) => {
  const url = new URL(req.url);
  const id = url.searchParams.get("app") ?? "";
  if (!/^\d+$/.test(id)) {
    return new Response("Не указано приложение.", { status: 400, headers: { "content-type": "text/plain; charset=utf-8" } });
  }
  const intentUrl = `intent://app/${id}#Intent;scheme=droidstore;end`;
  const html = `<!doctype html>
<html lang="ru"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>DroidStore</title></head>
<body style="font-family:sans-serif;padding:32px;text-align:center;background:#fbf7ff;color:#2a0a4a">
<h2>DroidStore</h2>
<p>Открываем приложение…</p>
<p><a href="${intentUrl}" style="display:inline-block;padding:14px 22px;border-radius:24px;background:#7a3fb0;color:#fff;text-decoration:none">Открыть в DroidStore</a></p>
<p style="color:#6e6479;font-size:14px">Если приложения нет, сначала установите DroidStore.</p>
<script>setTimeout(function(){ location.href = ${JSON.stringify(intentUrl)}; }, 300);</script>
</body></html>`;
  return new Response(html, { headers: { "content-type": "text/html; charset=utf-8" } });
});
