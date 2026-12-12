# KOKBORU ELITE — Setup, Cloud Backend & Deployment Guide

## 1. Architecture Overview

KOKBORU ELITE combines:
1. **Android Client (`app/`)**: Jetpack Compose host (`MainActivity`, `AuthScreen`) with **Google Sign-In via Credential Manager**, live reactive **Firebase Firestore** repositories (`KokboruCloudRepository`), **Google Play Billing v7** (`PlayBillingManager`), **Chunked Resumable Asset Downloader** (`ChunkedAssetDownloader` with HTTP `Range` + SHA-256 verification), and an embedded hardware-accelerated 3D WebGL simulation (`app/src/main/assets/kokboru/`).
2. **PC Web Client (`/play`)**: Served directly by the Express/Colyseus server at `/play` from the same 3D WebGL codebase, supporting keyboard (`WASD` / arrows / `Shift` sprint / `E` pickup-throw / `Space` tackle / `Q` pass) and mouse camera orbit.
3. **Authoritative Multiplayer & Asset Server (`server/`)**: Node.js + TypeScript + Express + **Colyseus** (`KokboruRoom` + `KokboruSim`) with Firebase ID token verification, matchmaking, shop purchase transactions, chunked upload/download (`HTTP 206 Range`), differential asset manifests, and RBAC Admin API.
4. **Cloud Functions v2 (`functions/`)**: Firestore triggers/callables (`ensureUserProfile`, `purchaseShopItem`, `sendMatchInvite`, `setAdminRole`).
5. **RBAC Admin Dashboard (`admin/`)**: Web panel served at `/admin` protected by Firebase Auth + RBAC roles (`admin`, `moderator`, `analyst`, `owner`), with audit logging.

---

## 2. Firebase Configuration & Security

- **Firebase Project**: `gen-lang-client-0485794776`
- **Firestore Named Database**: `ai-studio-android-kokborue-d96bd207-9324-40ed-942c-942ca7ba18eb`
- **Firestore Security Rules (`firestore.rules`)**: Deployed via zero-trust rules enforcing:
  - Authenticated access only (anonymous auth is never enabled or used).
  - Read/write ownership checks on `/users/{uid}`, `/inventory`, `/custom_loadouts`, `/friends`, `/invites`.
  - Server-authoritative economy/catalog/match history mutations.
  - Strict admin RBAC (`/admin_roles/{uid}`, `/admin_audit_logs`).

### Owner Bootstrap & Roles
- Initial owner email configured in backend/admin bootstrap: `nursultanbaibolotov335@gmail.com`.
- After signing in with Google in the Admin Panel (`/admin`) or Android app, run a one-time role grant via the `setAdminRole` Cloud Function or `server/` Firebase Admin SDK so `/admin_roles/{uid}` is populated.

### Google Sign-In Checklist (Android & Play Console)
1. Ensure **Google Sign-In** is enabled in **Firebase Console → Authentication → Sign-in method**.
2. Add your **Debug SHA-1** and **Play App Signing Release SHA-1** fingerprints in Firebase Project Settings.
3. Confirm `default_web_client_id` in `app/google-services.json` / `res/values/` matches the OAuth 2.0 Web Client ID in Google Cloud Console.

---

## 3. Deploying Cloud Functions v2

```bash
cd functions
npm install
npm run build
firebase deploy --only functions
```

Required Firebase CLI target is defined in `/firebase.json` (`codebase: "default"`, Firestore database `ai-studio-android-kokborue-d96bd207-9324-40ed-942c-942ca7ba18eb`).

---

## 4. Deploying the Colyseus Multiplayer & Asset Server (`server/`)

### Local Development / Docker Compose
```bash
cd server
npm install
npm run build
# Run with Docker:
docker compose up --build
```
- Game Web Client (PC): `http://localhost:2567/play`
- Admin Web Panel: `http://localhost:2567/admin`
- Healthcheck: `http://localhost:2567/api/health`
- Platform Limits Endpoint: `http://localhost:2567/api/assets/limits`

### Production Cloud Run / VPS Deployment
1. Build and push container from `server/Dockerfile`:
   ```bash
   gcloud builds submit server --tag gcr.io/gen-lang-client-0485794776/kokboru-server
   gcloud run deploy kokboru-server \
     --image gcr.io/gen-lang-client-0485794776/kokboru-server \
     --platform managed \
     --region europe-west1 \
     --allow-unauthenticated \
     --timeout=3600 \
     --session-affinity
   ```
2. Provide runtime environment variables (via Secret Manager / Cloud Run env):
   - `FIREBASE_PROJECT_ID=gen-lang-client-0485794776`
   - `FIRESTORE_DATABASE_ID=ai-studio-android-kokborue-d96bd207-9324-40ed-942c-942ca7ba18eb`
   - `PORT=2567`
   - `CORS_ALLOWED_ORIGINS=https://your-domain.com`
   - `ASSET_STORAGE_DIR=/data/assets` (mount persistent disk/bucket)
3. Update the Server URL in the Android app (**Онлайн → URL сервера**) or `KokboruCloudBridge` default.

---

## 5. Uncapped Large Resource Pipeline (§13)

- **Zero artificial MB/GB limits in code**: Models, HD textures, maps, audio packs, and PC/Android bundles are never auto-truncated or compressed without permission.
- **Chunked Upload / Resumable Download**:
  - Server `/api/assets/upload/init`, `/api/assets/upload/:uploadId/chunk/:index`, `/api/assets/upload/:uploadId/complete` stores chunks independently and stitches files + verifies **SHA-256** integrity.
  - Client `ChunkedAssetDownloader.kt` downloads large packs with HTTP `Range: bytes=<offset>-` and `.part` resume files, verifying full-file SHA-256 before committing.
- **Differential Updates**: Clients send local `{ packId: { version, sha256 } }` to `POST /api/assets/manifest/diff`; unchanged packs are skipped automatically.
- **Honest Infrastructure & Billing Limits** (exposed in `/api/assets/limits` and Settings UI):
  - **Firebase Storage Spark (Free)**: 5 GB total storage, 1 GB/day egress.
  - **Firebase Storage Blaze (Pay-as-you-go)**: ~$0.026/GB/month storage + ~$0.12/GB egress (or use Cloud CDN / Cloudflare R2 for multi-GB asset packs).
  - **Google Cloud Run**: 32 MiB single HTTP request payload limit — mitigated cleanly via chunked transfer (< 8 MiB per chunk).

---

## 6. Google Play Billing Setup

1. Create managed / in-app products in **Google Play Console → Monetize → Products → In-app products**:
   - `kokboru_tulpar_50` — 50 Тулпаров
   - `kokboru_bundle_limited` — Золотой Ала-Тоо Limited Bundle
   - `kokboru_vip_pass` — VIP Сезонный Пропуск
2. Upload an internal testing AAB signed with your upload key so Play Billing can return localized prices.
3. Configure **Google Play Developer API** service account verification in `server/` before granting real-money purchases in production.

---

## 7. Verification Commands

Run locally from repo root:
```bash
# 1. Server build + 4 authoritative physics/assets/HTTP Range/RBAC tests
npm --prefix server run build && node --test server/dist/test/kokboru.test.js

# 2. Cloud Functions TypeScript check
npm --prefix functions run build

# 3. JS syntax validation across game engine & admin dashboard
for f in app/src/main/assets/kokboru/src/*.js admin/*.js; do node --check "$f" || exit 1; done

# 4. Android Kotlin compilation
./gradlew :app:compileDebugKotlin

# 5. Firestore Emulator Security Rules suite (6 zero-trust tests)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
