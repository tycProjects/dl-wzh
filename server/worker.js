// Server aktivasi Android Island (Cloudflare Workers + D1, paket gratis).
// Tugas: satu kode akses (v2) hanya boleh terikat ke SATU HP. Dipanggil Island SEKALI saat kode pertama kali
// dimasukkan. Sesudah itu Island bekerja offline; server tidak dipakai lagi kecuali pengguna mengaktifkan ulang.
//
// Binding / variabel yang dibutuhkan:
//   DB              : database D1 (tabel dari schema.sql)
//   PUBLIC_KEY_B64  : kunci publik admin (sama dengan LicensePublicKey.kt)
//   ADMIN_TOKEN     : rahasia panjang acak untuk endpoint /admin/*

const DOMAIN = new TextEncoder().encode("ISLAND-ACCESS-v1");
const ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
const V2_PAYLOAD_LEN = 7;

const json = (obj, status = 200) =>
  new Response(JSON.stringify(obj), { status, headers: { "content-type": "application/json" } });

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    try {
      if (request.method === "POST" && url.pathname === "/activate") return await activate(request, env);
      if (url.pathname.startsWith("/admin/")) return await admin(request, env, url);
      return json({ error: "not_found" }, 404);
    } catch (e) {
      return json({ error: "server" }, 500);
    }
  },
};

// ------------------------------------------------------------------ aktivasi

async function activate(request, env) {
  let body;
  try { body = await request.json(); } catch { return json({ error: "bad_request" }, 400); }
  const code = typeof body.code === "string" ? body.code : "";
  const device = typeof body.device === "string" ? body.device.toUpperCase().replace(/[^0-9A-F-]/g, "") : "";
  if (code.length > 400 || device.length < 8 || device.length > 40) return json({ error: "bad_request" }, 400);

  const parsed = await verifyCode(code, env.PUBLIC_KEY_B64);
  if (parsed.error) return json({ error: parsed.error }, parsed.error === "expired" ? 410 : 422);

  const now = Date.now();
  // Klaim atomik: hanya satu pemanggil yang berhasil menyisipkan baris untuk nomor seri ini.
  const ins = await env.DB.prepare(
    "INSERT INTO activations (serial, device, first_at, last_at, revoked) VALUES (?1, ?2, ?3, ?3, 0) ON CONFLICT(serial) DO NOTHING"
  ).bind(parsed.serial, device, now).run();
  if (ins.meta && ins.meta.changes === 1) return json({ ok: true, serial: parsed.serial });

  const row = await env.DB.prepare("SELECT device, revoked FROM activations WHERE serial = ?1").bind(parsed.serial).first();
  if (!row) return json({ error: "server" }, 500);
  if (row.revoked) return json({ error: "revoked" }, 403);
  if (row.device !== device) return json({ error: "used" }, 409);
  // HP yang sama mengaktifkan ulang (pasang ulang aplikasi): diizinkan.
  await env.DB.prepare("UPDATE activations SET last_at = ?2 WHERE serial = ?1").bind(parsed.serial, now).run();
  return json({ ok: true, serial: parsed.serial });
}

// ------------------------------------------------------------------ admin

async function admin(request, env, url) {
  const auth = request.headers.get("authorization") || "";
  if (!env.ADMIN_TOKEN || !(await safeEqual(auth, "Bearer " + env.ADMIN_TOKEN))) return json({ error: "unauthorized" }, 401);

  if (request.method === "GET" && url.pathname === "/admin/list") {
    const rows = await env.DB.prepare(
      "SELECT serial, device, first_at, last_at, revoked FROM activations ORDER BY first_at DESC LIMIT 500"
    ).all();
    return json({ items: rows.results || [] });
  }
  if (request.method === "POST" && (url.pathname === "/admin/reset" || url.pathname === "/admin/revoke")) {
    let body;
    try { body = await request.json(); } catch { return json({ error: "bad_request" }, 400); }
    const serial = String(body.serial || "").toUpperCase();
    if (!/^[0-9A-F]{8}$/.test(serial)) return json({ error: "bad_serial" }, 400);
    if (url.pathname === "/admin/reset") {
      // Bebaskan kode agar bisa diaktifkan di HP baru.
      await env.DB.prepare("DELETE FROM activations WHERE serial = ?1").bind(serial).run();
      return json({ ok: true, action: "reset", serial });
    }
    const now = Date.now();
    await env.DB.prepare(
      "INSERT INTO activations (serial, device, first_at, last_at, revoked) VALUES (?1, '', ?2, ?2, 1) " +
        "ON CONFLICT(serial) DO UPDATE SET revoked = 1"
    ).bind(serial, now).run();
    return json({ ok: true, action: "revoke", serial });
  }
  return json({ error: "not_found" }, 404);
}

async function safeEqual(a, b) {
  const enc = new TextEncoder();
  const [x, y] = await Promise.all([
    crypto.subtle.digest("SHA-256", enc.encode(a)),
    crypto.subtle.digest("SHA-256", enc.encode(b)),
  ]);
  const xa = new Uint8Array(x), ya = new Uint8Array(y);
  let diff = 0;
  for (let i = 0; i < xa.length; i++) diff |= xa[i] ^ ya[i];
  return diff === 0;
}

// ------------------------------------------------------------------ verifikasi kode (v2)

export async function verifyCode(code, publicKeyB64) {
  if (!publicKeyB64) return { error: "not_configured" };
  const raw = base32Decode(normalize(code));
  if (!raw || raw.length < V2_PAYLOAD_LEN + 8 || raw.length > 200 || raw[0] !== 2) return { error: "malformed" };
  const payload = raw.slice(0, V2_PAYLOAD_LEN);
  const sigDer = raw.slice(V2_PAYLOAD_LEN);
  let ok = false;
  try {
    const key = await crypto.subtle.importKey(
      "spki", b64ToBytes(publicKeyB64), { name: "ECDSA", namedCurve: "P-256" }, false, ["verify"]
    );
    const sigRaw = derToRaw(sigDer);
    const msg = new Uint8Array(DOMAIN.length + payload.length);
    msg.set(DOMAIN, 0); msg.set(payload, DOMAIN.length);
    ok = await crypto.subtle.verify({ name: "ECDSA", hash: "SHA-256" }, key, sigRaw, msg);
  } catch { ok = false; }
  if (!ok) return { error: "bad_signature" };
  const serial = [...payload.slice(1, 5)].map((b) => b.toString(16).padStart(2, "0")).join("").toUpperCase();
  const expiry = (payload[5] << 8) | payload[6];
  const today = Math.floor(Date.now() / 86400000);
  if (expiry !== 0 && today > expiry) return { error: "expired" };
  return { serial, expiry };
}

function normalize(s) {
  let out = "";
  for (const c of String(s).toUpperCase()) {
    if (c === "-" || /\s/.test(c)) continue;
    out += c === "0" ? "O" : c === "1" ? "I" : c;
  }
  return out;
}

function base32Decode(text) {
  let buffer = 0, bits = 0;
  const out = [];
  for (const c of text) {
    const v = ALPHABET.indexOf(c);
    if (v < 0) return null;
    buffer = (buffer << 5) | v; bits += 5;
    if (bits >= 8) { bits -= 8; out.push((buffer >> bits) & 0xff); }
    buffer &= (1 << bits) - 1;
  }
  return Uint8Array.from(out);
}

function b64ToBytes(b64) {
  const bin = atob(b64.trim());
  return Uint8Array.from(bin, (c) => c.charCodeAt(0));
}

// WebCrypto menerima tanda tangan ECDSA mentah r||s (64 byte); kode memakai DER dari Java/Python.
function derToRaw(der) {
  let i = 0;
  if (der[i++] !== 0x30) throw new Error("der");
  let len = der[i++];
  if (len & 0x80) { const n = len & 0x7f; len = 0; for (let k = 0; k < n; k++) len = (len << 8) | der[i++]; }
  const readInt = () => {
    if (der[i++] !== 0x02) throw new Error("der");
    const l = der[i++];
    let v = der.slice(i, i + l); i += l;
    while (v.length > 0 && v[0] === 0) v = v.slice(1);
    if (v.length > 32) throw new Error("der");
    const out = new Uint8Array(32); out.set(v, 32 - v.length);
    return out;
  };
  const r = readInt(), s = readInt();
  const raw = new Uint8Array(64); raw.set(r, 0); raw.set(s, 32);
  return raw;
}
