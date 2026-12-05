# COSMIC PROXY GENERATOR — Android source + persistent API

A native Android (Kotlin + Jetpack Compose) application source project, paired with a FastAPI/SQLite backend. The uploaded Cosmic logo is used in the app. The uploaded CosmicProxy HTML/CSS/JS files are preserved under `app/src/main/assets/legacy_CosmicProxy/` as migration reference, not loaded as the production UI. The original Python script is preserved under `legacy_reference/`.

## Included

- Native Android login/register UI with animated screen transitions and loading overlay.
- One-time 1-hour trial created only on first registration. Login/reinstall does not reset it.
- Manual access plans controlled by admin; one-time redeemable access codes.
- Persistent backend user, plan, code, session, and audit records in SQLite.
- Admin dashboard APIs and app screen: overview, search users, enable/disable accounts, assign plan + 30 days, revoke access, create plans, generate codes, inspect codes and audit logs.
- Proxy endpoint TCP reachability checker for proxy endpoints supplied by the user and authorized for testing.
- Cosmic logo, dark purple theme, vector SVG-style Android icon, loading overlay, motion transitions.

## Important differences from the uploaded Python script

The original script harvested public proxy lists and tested against a Netflix URL. The Android version intentionally does not scrape public open-proxy pools or test/bypass third-party streaming access controls. It checks TCP reachability only for proxy endpoints the operator supplies and is authorized to test. TCP reachability does not establish that a proxy works as an HTTP/SOCKS relay, is anonymous, or is compatible with any external service. The old script is retained as a reference only.

## 1. Deploy backend first

Recommended: deploy `backend/` to a Python host with a **persistent disk/volume**. Configure environment variables:

- `COSMIC_ADMIN_USERNAME` — your admin username (default `admin`)
- `COSMIC_ADMIN_PASSWORD` — set a long, unique password before first startup
- `COSMIC_DB` — database path on the persistent volume (Docker default `/data/cosmic.db`)
- `COSMIC_CORS_ORIGINS` — your app/web origin(s), comma-separated

Example local run:

```bash
cd backend
python -m venv .venv
# Windows: .venv\\Scripts\\activate
# Linux/macOS/Termux: source .venv/bin/activate
pip install -r requirements.txt
export COSMIC_ADMIN_USERNAME=admin
export COSMIC_ADMIN_PASSWORD='use-a-long-unique-password'
uvicorn main:app --host 0.0.0.0 --port 8000
```

For public use, put the API behind HTTPS, mount a persistent volume for `cosmic.db`, back it up, and do not expose the default development configuration. SQLite is suitable for a small initial deployment; migrate to PostgreSQL for multi-instance/high-volume operation.

## 2. Connect Android app to backend

Edit `app/build.gradle.kts` and replace:

```kotlin
buildConfigField("String", "API_BASE_URL", "\"https://YOUR_API_HOST/\"")
```

with your real HTTPS API base URL, e.g. `https://api.yourdomain.com/` (keep the trailing slash optional).

## 3. Build APK

Open the project root in Android Studio (JDK 17, Android SDK 35), allow Gradle sync, then choose **Build → Build Bundle(s) / APK(s) → Build APK(s)**. Output is normally `app/build/outputs/apk/debug/app-debug.apk`.

The APK cannot be built or signed for production until you supply/deploy a backend URL and configure a release signing key. No APK is claimed to have been built in this source delivery.

## Admin workflow

1. Sign in with the admin credentials configured on the backend.
2. Create plans with durations in seconds (e.g. 2,592,000 = 30 days).
3. Generate one-time codes for a plan.
4. After a customer pays you through Telegram `@LEGITCosmicDev`, send them a code.
5. The customer redeems the code in the app. The backend records the redemption and updates their access expiry.
6. Admin can search users, enable/disable, assign plan, extend, or revoke access. All changes are audited.

## Production hardening still required

- Configure HTTPS and persistent database storage/backups.
- Replace the development API URL and set strong admin credentials.
- Add rate limiting / abuse monitoring at the reverse proxy.
- Configure Android release signing before distributing the APK.
- Review local laws and proxy provider terms; only test endpoints you own or are authorized to test.
