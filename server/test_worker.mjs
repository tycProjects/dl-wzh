// Uji lokal tanpa Cloudflare: node server/test_worker.mjs <PUBLIC_KEY_B64> <KODE_V2> [KODE_FORGED] [KODE_EXPIRED]
import worker from "./worker.js";

// D1 tiruan minimal (cukup untuk query di worker.js).
class FakeD1 {
  constructor() { this.rows = new Map(); }
  prepare(sql) {
    const self = this;
    return {
      bind(...a) {
        return {
          async run() {
            if (sql.startsWith("INSERT INTO activations") && sql.includes("DO NOTHING")) {
              const [serial, device, now] = a;
              if (self.rows.has(serial)) return { meta: { changes: 0 } };
              self.rows.set(serial, { serial, device, first_at: now, last_at: now, revoked: 0 });
              return { meta: { changes: 1 } };
            }
            if (sql.startsWith("INSERT INTO activations")) {
              const [serial, now] = a;
              const r = self.rows.get(serial);
              if (r) r.revoked = 1; else self.rows.set(serial, { serial, device: "", first_at: now, last_at: now, revoked: 1 });
              return { meta: { changes: 1 } };
            }
            if (sql.startsWith("UPDATE")) { const r = self.rows.get(a[0]); if (r) r.last_at = a[1]; return { meta: { changes: 1 } }; }
            if (sql.startsWith("DELETE")) { self.rows.delete(a[0]); return { meta: { changes: 1 } }; }
            throw new Error("sql? " + sql);
          },
          async first() { return self.rows.get(a[0]) ?? null; },
        };
      },
      async all() { return { results: [...self.rows.values()] }; },
    };
  }
}

const [pub, good, forged, expired] = process.argv.slice(2);
const env = { DB: new FakeD1(), PUBLIC_KEY_B64: pub, ADMIN_TOKEN: "rahasia-uji" };
const call = async (path, body, headers = {}, method = "POST") => {
  const r = await worker.fetch(new Request("https://x.test" + path, { method, headers, body: body ? JSON.stringify(body) : undefined }), env);
  return [r.status, await r.json()];
};
let fails = 0;
const expect = (name, got, status, key) => {
  const ok = got[0] === status && (!key || got[1].error === key || got[1].ok === true);
  console.log(ok ? "OK  " : "GAGAL", name, JSON.stringify(got));
  if (!ok) fails++;
};
const A = "AAAA-BBBB-CCCC-DDDD", B = "1111-2222-3333-4444";
expect("HP A aktivasi pertama", await call("/activate", { code: good, device: A }), 200);
expect("HP A aktivasi ulang (pasang ulang)", await call("/activate", { code: good, device: A }), 200);
expect("HP B memakai kode yang sama ditolak", await call("/activate", { code: good, device: B }), 409, "used");
if (forged) expect("kode palsu ditolak", await call("/activate", { code: forged, device: A }), 422, "bad_signature");
if (expired) expect("kode kedaluwarsa ditolak", await call("/activate", { code: expired, device: A }), 410, "expired");
expect("sampah ditolak", await call("/activate", { code: "halo", device: A }), 422, "malformed");
expect("admin tanpa token ditolak", await call("/admin/list", null, {}, "GET"), 401, "unauthorized");
const H = { authorization: "Bearer rahasia-uji" };
expect("admin list", await call("/admin/list", null, H, "GET"), 200);
const serial = [...env.DB.rows.keys()][0];
expect("admin reset", await call("/admin/reset", { serial }, H), 200);
expect("HP B kini boleh setelah reset", await call("/activate", { code: good, device: B }), 200);
expect("HP A kini ditolak", await call("/activate", { code: good, device: A }), 409, "used");
expect("admin revoke", await call("/admin/revoke", { serial }, H), 200);
expect("HP B ditolak setelah dicabut", await call("/activate", { code: good, device: B }), 403, "revoked");
console.log(fails === 0 ? "SEMUA LULUS" : `${fails} GAGAL`);
process.exit(fails === 0 ? 0 : 1);
