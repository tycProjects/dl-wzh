// Supabase Edge Function: автоматический анализ APK и оценка 0–100.
// Это эвристика по признакам в коде, а не гарантия безопасности.
// Деплой: supabase functions deploy scan-apk
import JSZip from "npm:jszip@3.10.1";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SERVICE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const ANON_KEY = Deno.env.get("SUPABASE_ANON_KEY")!;

const DANGEROUS_PERMISSIONS = [
  "SEND_SMS", "READ_SMS", "RECEIVE_SMS", "RECEIVE_WAP_PUSH", "BIND_ACCESSIBILITY_SERVICE",
  "REQUEST_INSTALL_PACKAGES", "BIND_DEVICE_ADMIN", "SYSTEM_ALERT_WINDOW", "READ_CALL_LOG",
  "PROCESS_OUTGOING_CALLS", "READ_CONTACTS", "RECORD_AUDIO", "ACCESS_BACKGROUND_LOCATION",
  "QUERY_ALL_PACKAGES", "WRITE_SECURE_SETTINGS",
];

// Признак в байткоде и его вес в штрафе
const SUSPICIOUS_CODE: Array<[string, number]> = [
  ["DexClassLoader", 10], ["ProcessBuilder", 8], ["Runtime.getRuntime", 6],
  ["/system/bin/su", 15], ["Ljava/lang/Runtime;->exec", 8], ["setComponentEnabledSetting", 5],
  ["javax/crypto", 3], ["Cipher", 2], ["getDeviceId", 3], ["chmod", 3],
];

const COMMON_ASSET_EXT = /\.(png|jpe?g|webp|gif|svg|ttf|otf|woff2?|ogg|mp3|m4a|wav|json|txt|xml|html|js|css|db|dat|pak|bin)$/i;

const json = (data: unknown, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { "Content-Type": "application/json" } });

const serviceHeaders = {
  apikey: SERVICE_KEY,
  Authorization: `Bearer ${SERVICE_KEY}`,
  "Content-Type": "application/json",
};

/** Шеннон-энтропия: зашифрованные или упакованные данные имеют очень высокую энтропию. */
function entropy(bytes: Uint8Array): number {
  const sample = bytes.subarray(0, Math.min(bytes.length, 65536));
  const counts = new Array(256).fill(0);
  for (const b of sample) counts[b]++;
  let h = 0;
  for (const c of counts) {
    if (c === 0) continue;
    const p = c / sample.length;
    h -= p * Math.log2(p);
  }
  return h;
}

function containsAscii(bytes: Uint8Array, needle: string): boolean {
  return new TextDecoder("latin1").decode(bytes).includes(needle);
}

/** Строки в AXML манифеста хранятся в UTF-16LE. Ищем их отдельно. */
function containsUtf16(bytes: Uint8Array, needle: string): boolean {
  const pattern = new Uint8Array(needle.length * 2);
  for (let i = 0; i < needle.length; i++) {
    pattern[i * 2] = needle.charCodeAt(i);
    pattern[i * 2 + 1] = 0;
  }
  outer: for (let i = 0; i <= bytes.length - pattern.length; i++) {
    for (let j = 0; j < pattern.length; j++) {
      if (bytes[i + j] !== pattern[j]) continue outer;
    }
    return true;
  }
  return false;
}

async function analyzeApk(bytes: Uint8Array) {
  const findings: string[] = [];
  let penalty = 0;
  const limitations = [
    "Оценка автоматическая и основана на признаках в коде. Она не гарантирует отсутствие вреда.",
    "Подпись APK, поведение во время работы и серверные вызовы не анализируются.",
  ];

  let zip: JSZip;
  try {
    zip = await JSZip.loadAsync(bytes);
  } catch {
    // Не удалось открыть файл как архив: это не доказанная угроза, а ошибка чтения. Нужна ручная проверка.
    return { score: 40, status: "needs_review", findings: ["Не удалось разобрать APK как архив. Нужна проверка вручную."], limitations, penalty: 60 };
  }

  const manifest = zip.file("AndroidManifest.xml");
  const dex = Object.keys(zip.files).filter((n) => /^classes\d*\.dex$/.test(n));
  if (!manifest || dex.length === 0) {
    findings.push("В APK нет AndroidManifest.xml или classes.dex.");
    penalty += 50;
  }

  // 1. Опасные разрешения
  if (manifest) {
    const m = new Uint8Array(await manifest.async("uint8array"));
    const found = DANGEROUS_PERMISSIONS.filter((p) => containsUtf16(m, p));
    if (found.length) {
      findings.push(`Опасные разрешения (${found.length}): ${found.join(", ")}.`);
      penalty += Math.min(40, found.length * 6);
    }
  }

  // 2. Подозрительные вызовы в байткоде
  let codeHits = 0;
  const codeFound: string[] = [];
  for (const name of dex) {
    const d = new Uint8Array(await zip.file(name)!.async("uint8array"));
    for (const [needle, weight] of SUSPICIOUS_CODE) {
      if (containsAscii(d, needle)) {
        codeHits += weight;
        codeFound.push(needle);
      }
    }
  }
  if (codeFound.length) {
    findings.push(`Подозрительные вызовы в коде: ${[...new Set(codeFound)].join(", ")}.`);
    penalty += Math.min(40, codeHits);
  }

  // 3. Крупные непонятные встроенные файлы с высокой энтропией (возможная скрытая нагрузка)
  const suspiciousAssets: string[] = [];
  for (const name of Object.keys(zip.files)) {
    const f = zip.files[name];
    if (f.dir || !name.startsWith("assets/") && !name.startsWith("res/raw/")) continue;
    if (COMMON_ASSET_EXT.test(name)) continue;
    const data = new Uint8Array(await f.async("uint8array"));
    if (data.length > 100_000 && entropy(data) > 7.8) suspiciousAssets.push(name);
  }
  if (suspiciousAssets.length) {
    findings.push(`Крупные непонятные встроенные файлы: ${suspiciousAssets.slice(0, 5).join(", ")}.`);
    penalty += Math.min(30, suspiciousAssets.length * 10);
  }

  if (findings.length === 0) {
    findings.push("Опасных признаков не найдено.");
  }

  const score = Math.max(0, Math.min(100, 100 - penalty));
  const status = score >= 70 ? "checked" : score >= 40 ? "needs_review" : "high_risk";
  return { score, status, findings, limitations, penalty };
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return json({ error: "method_not_allowed" }, 405);
  const auth = req.headers.get("Authorization") ?? "";
  const { app_id } = await req.json().catch(() => ({}));
  if (!app_id) return json({ error: "app_id_required" }, 400);

  // Вызвать может только владелец: RLS вернёт строку лишь ему
  const appRes = await fetch(`${SUPABASE_URL}/rest/v1/apps?id=eq.${app_id}&select=id,status`, {
    headers: { apikey: ANON_KEY, Authorization: auth },
  });
  const apps = await appRes.json();
  if (!Array.isArray(apps) || apps.length === 0 || apps[0].status !== "security_scan") {
    return json({ error: "forbidden_or_wrong_status" }, 403);
  }

  const verRes = await fetch(
    `${SUPABASE_URL}/rest/v1/app_versions?app_id=eq.${app_id}&select=apk_path,sha256&order=version_code.desc&limit=1`,
    { headers: serviceHeaders },
  );
  const vers = await verRes.json();
  if (!Array.isArray(vers) || vers.length === 0) return json({ error: "apk_required" }, 400);

  const fileRes = await fetch(`${SUPABASE_URL}/storage/v1/object/apk/${vers[0].apk_path}`, {
    headers: serviceHeaders,
  });
  const bytes = new Uint8Array(await fileRes.arrayBuffer());
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  const sha = [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");

  let result;
  const expected = String(vers[0].sha256 ?? "").toLowerCase();
  if (sha !== expected) {
    result = {
      score: 0, status: "high_risk",
      findings: [`Хеш файла не совпадает с записанным. Ожидали ${expected}, получили ${sha}.`],
      limitations: ["Оценка автоматическая и не гарантирует безопасность."],
    };
  } else {
    result = await analyzeApk(bytes);
  }

  const security = {
    score: result.score,
    status: result.status,
    sha256: sha,
    checkedAt: new Date().toISOString(),
    methods: ["sha256", "zip_structure", "manifest_permissions", "bytecode_markers", "asset_entropy"],
    findings: result.findings,
    limitations: result.limitations,
  };

  // Публикация: если код прошёл проверку (оценка 70 и выше, хеш совпал), приложение публикуется сразу.
  // Иначе уходит на ручную проверку. Оценка 0–100 — эвристика, не гарантия безопасности.
  const autoPublish = result.score >= 70 && sha === expected;
  const status = autoPublish ? "published" : "pending_review";
  const patch: Record<string, unknown> = { status, security };
  if (autoPublish) patch.published_at = new Date().toISOString();
  await fetch(`${SUPABASE_URL}/rest/v1/apps?id=eq.${app_id}`, {
    method: "PATCH",
    headers: { ...serviceHeaders, Prefer: "return=minimal" },
    body: JSON.stringify(patch),
  });
  return json({ status, security });
});
