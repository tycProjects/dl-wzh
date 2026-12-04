// Отправка push-уведомлений через Firebase (HTTP v1). Вызывается только сервером, с сервисным ключом.
// Секрет FCM_SERVICE_ACCOUNT — содержимое JSON-ключа сервисного аккаунта Firebase.
// Пример вызова: POST /functions/v1/send-push  Authorization: Bearer <service_role>
// тело: { "user_ids": ["uuid", ...], "title": "...", "body": "..." } (user_ids можно не указывать — тогда всем)
const SA = JSON.parse(Deno.env.get("FCM_SERVICE_ACCOUNT") ?? "{}");
const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SERVICE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;

const json = (data: unknown, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { "Content-Type": "application/json" } });

function b64url(input: ArrayBuffer | Uint8Array): string {
  const bytes = input instanceof Uint8Array ? input : new Uint8Array(input);
  let bin = "";
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replace(/=+$/, "").replace(/\+/g, "-").replace(/\//g, "_");
}

async function accessToken(): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  const enc = new TextEncoder();
  const header = b64url(enc.encode(JSON.stringify({ alg: "RS256", typ: "JWT" })));
  const payload = b64url(enc.encode(JSON.stringify({
    iss: SA.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  })));
  const pem = String(SA.private_key).replace(/-----[^-]+-----/g, "").replace(/\s/g, "");
  const der = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, enc.encode(`${header}.${payload}`));
  const assertion = `${header}.${payload}.${b64url(sig)}`;
  const res = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body: `grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=${assertion}`,
  });
  const data = await res.json();
  if (!data.access_token) throw new Error("Не удалось получить доступ к Firebase: " + JSON.stringify(data));
  return data.access_token;
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);
  if ((req.headers.get("Authorization") ?? "") !== `Bearer ${SERVICE_KEY}`) return json({ error: "forbidden" }, 403);
  const { user_ids, title, body } = await req.json().catch(() => ({}));
  if (!title) return json({ error: "title_required" }, 400);

  const headers = { apikey: SERVICE_KEY, Authorization: `Bearer ${SERVICE_KEY}` };
  const filter = Array.isArray(user_ids) && user_ids.length
    ? `&user_id=in.(${user_ids.join(",")})`
    : "";
  const rows = await (await fetch(`${SUPABASE_URL}/rest/v1/push_tokens?select=token${filter}`, { headers })).json();
  if (!Array.isArray(rows) || rows.length === 0) return json({ sent: 0 });

  const token = await accessToken();
  let sent = 0;
  for (const row of rows) {
    const res = await fetch(`https://fcm.googleapis.com/v1/projects/${SA.project_id}/messages:send`, {
      method: "POST",
      headers: { Authorization: `Bearer ${token}`, "content-type": "application/json" },
      body: JSON.stringify({
        message: {
          token: row.token,
          notification: { title, body: body ?? "" },
          android: { priority: "HIGH", notification: { channel_id: "droidstore_updates" } },
        },
      }),
    });
    if (res.ok) sent++;
  }
  return json({ sent, total: rows.length });
});
