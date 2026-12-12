# NOVA AI BUILDER — ULTIMATE EDITION

NOVA AI BUILDER — ULTIMATE EDITION is an autonomous mobile-first AI app development studio available in two synchronized deliverables in this repository:

1. **Native Android Studio App (Kotlin + Jetpack Compose + Material 3)** — `app/src/main/java/com/example/...`
   - Backed by **Firebase AI Logic** (`Firebase.ai` with App Check), **Firebase Firestore** (user-scoped persistence), **Google Sign-In** via Jetpack `CredentialManager`, **DataStore Preferences**, **WebView** sandboxed live preview, and **ZipOutputStream** SAF/FileProvider export.
2. **Self-Contained Standalone HTML5 Edition** — `/NOVA-AI-BUILDER-ULTIMATE.html` (and bundled at `/app/src/main/assets/NOVA-AI-BUILDER-ULTIMATE.html`)
   - Measured size: **248,336 bytes (242.5 KiB)**, strictly exceeding the 204,800-byte (200 KiB) requirement without external CDN dependencies.
   - Includes a pure-JS CRC32 + STORE ZIP writer, IndexedDB + LocalStorage persistence, offline architectural synthesizer, live Gemini REST/proxy mode, 12 interactive multi-file templates, syntax highlighter, validator, sandboxed iframe preview, and all 14 workspace sections.

---

## 1. Setup Guide

### Standalone HTML Edition
1. Open `NOVA-AI-BUILDER-ULTIMATE.html` directly in Chrome, Edge, Safari, or Android Chrome (no build step or server required).
2. Use the **12 starter templates** or **Offline Architectural Synthesizer** immediately without an API key, or configure a key/proxy in **API Manager**.
3. You can also export/share `NOVA-AI-BUILDER-ULTIMATE.html` directly from the Android app's **Export Center**.

### Android Application
1. Built with Kotlin, Jetpack Compose, Material Design 3, and Gradle Kotlin DSL (`compileSdk = 36`, `minSdk = 24`, `targetSdk = 36`).
2. Firebase project (`gen-lang-client-0657327595`), Firestore rules (`/firestore.rules`), and App Check configuration (`firebase_applet_config.xml`) are already provisioned.
3. Build or run local tests:
   ```bash
   ./gradlew :app:compileDebugKotlin
   ./gradlew :app:testDebugUnitTest
   ```

---

## 2. API Configuration & Security Boundaries

| Mode | Environment | Security Model |
| :--- | :--- | :--- |
| **Firebase AI Logic (Default in Android)** | Android App | Managed via Firebase App Check + Play Integrity/Debug provider. **No Gemini API key is packaged in the APK.** |
| **Direct Gemini REST Key (Optional Local Testing)** | Android / Standalone HTML | Stored strictly locally (`DataStore` on Android, `localStorage`/`IndexedDB` in browser). **Redacted automatically from all ZIP/HTML exports.** |
| **Custom Backend Proxy (Production Web)** | Standalone HTML | Recommended for public web deployments because static client-side HTML files cannot hide embedded secrets. |
| **Offline Architectural Synthesizer** | Standalone HTML | Synthesizes structured requirements, architecture plans, and multi-file apps locally with zero network dependency. |

---

## 3. Model Compatibility Guide

- **Default Flagship**: `gemini-4-hydrogen` (`ThinkingLevel.LOW` on Android) — balanced analysis, architecture planning, and multi-file code generation.
- **Fast Failover**: `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL` on Android) — low-latency fallback on transient `429`/`503`/`504`/timeout errors and rapid assistant edits.
- **Supported Alternatives**: `gemini-3.8-flash`, `gemini-4-argon`, or any live compatible model returned by `v1beta/models` (`generateContent`).
- **Deprecated / Blocked Models**: `models/gemini-2.5-pro`, `gemini-2.5-flash`, `gemini-2.0-*`, `gemini-1.5-*`, and `gemini-pro` are actively rejected with structured diagnostics.

---

## 4. Complete 14-Section Feature Checklist

1. **Dashboard** — Metrics (`Total Projects`, `Generated Files`, `AI Requests`, `Success Rate`, `API Status`, `Active Model`), recent projects, quick actions, recent errors, empty state CTA.
2. **App Builder** — Prompt workspace, Clear/Sample/Save prompt controls, 8-stage autonomous pipeline, 12 interactive multi-file starter templates, and inline AI Conversation Assistant with diff-preview patch approval.
3. **AI Analysis** — Executive summary, target audience, core features, user flows, inferred missing requirements, and sensible defaults.
4. **Architecture Planner** — Pattern badge, folder tree, per-file responsibilities table, data flow, state management, error handling, and testing strategy.
5. **Code Studio** — Multi-file rail, live editor, syntax highlight view, Find & Replace, Revert File, static validation (JS/CSS/HTML/JSON + secret scan), and Fix with AI.
6. **File Explorer** — Create, rename, duplicate, search, delete, line/byte size tracking.
7. **Live Preview** — Sandboxed WebView/iframe (`Mobile 375px`, `Tablet 768px`, `Desktop 100%`) + runtime console error bridge.
8. **Error Center** — 12 error categories, search/category filters, `Copy Error`, `Copy Technical Details`, `Copy Full Error Report`, `Copy All Errors`, `Export Report`, `Retry Failed Operation`, `Clear History`.
9. **API Manager** — Execution mode switcher, local-only key storage, proxy URL, timeout/retry controls, real live connection test.
10. **Model Manager** — Live `v1beta/models` discovery, manual model input, compatibility probe, deprecation guard.
11. **Project History** — Snapshot creation, version list, line-by-line diff viewer, one-click rollback.
12. **Export Center** — Selective file checkboxes, real ZIP archive export (`ZipOutputStream` on Android / CRC32 STORE ZIP in HTML), single-file HTML bundle, `README.md`, `ARCHITECTURE.md`, `nova.config.json`, `ERROR_REPORT.md`, secret redaction, `..` traversal block.
13. **Settings** — Glass intensity, editor font size, auto-save, auto-preview, confirmation-gated destructive resets.
14. **Help & Documentation** — Setup guide, security boundary guide, model catalog, and QA matrix.

---

## 5. Honest Testing & QA Report

### Automated Verification Executed in This Build
- **Android Debug Compilation** (`compile_applet` / `:app:compileDebugKotlin`): **PASS**
- **Local JVM Unit Tests** (`NovaCoreUnitTest`: 7 tests, `ExampleUnitTest`: 1 test): **PASS (8/8)**
- **Robolectric Android Tests** (`ExampleRobolectricTest`: 4 tests at SDK 36): **PASS (4/4)** — verified `R.string.app_name == "Nova Builder"`, `NOVA-AI-BUILDER-ULTIMATE.html` asset byte count (`248,336` bytes >= `204,800`), valid `ZipInputStream` archive generation with secret redaction, and `NovaJsonCodec` round-trips.
- **Firestore Security Rules Emulator Tests** (`firestore.test.js` on `127.0.0.1:8085`): **PASS (4/4)**
- **Standalone HTML JS Syntax & Size Check** (`wc -c` + Node `new Function` parse): **PASS** (`248,336` bytes, 0 syntax errors)

### Check Matrix (A–T)
| ID | Check Area | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| A | Startup & App Check config | PASS (Compiled) | `MainActivity` initializes App Check before Compose; verified by compilation & Robolectric asset/string checks. |
| B | 14-section Navigation | PASS (Compiled) | Verified 14 `NovaSection` enum entries and navigation wiring across Compose & HTML. |
| C | Dashboard metrics & quick actions | PASS (Compiled) | Implemented in `DashboardScreen.kt` & HTML dashboard renderer. |
| D | Prompt submission & preservation | PASS (Compiled) | Prompts remain preserved on failure in both Android ViewModel and HTML state. |
| E | API configuration & secret isolation | PASS | Verified secret redaction in unit & Robolectric tests (`NovaCoreUnitTest`, `ExampleRobolectricTest`). |
| F | Live API connection test | NOT TESTED LIVE | Real `v1beta/models` HTTP logic is implemented; live remote execution requires a runtime Gemini API key/network test. |
| G | Model selection & deprecation guard | PASS | Verified `gemini-2.5-pro` and `1.5-*` exclusion in `NovaCoreUnitTest`. |
| H | Model compatibility validation | PASS (Compiled) | Structured JSON + `generateContent` capability checks implemented. |
| I | 8-stage generation workflow | PASS (Compiled) | Full 8-stage state transitions implemented; live Firebase AI Logic stream requires device/emulator runtime. |
| J | Error capture across 12 categories | PASS | Verified `ErrorCategory.entries.size == 12` in unit tests; classifier implemented. |
| K | Copy Error & Technical Details | PASS (Compiled) | Implemented via Android `ClipboardManager` & HTML Clipboard API. |
| L | Copy Full Report & Export | PASS | `ERROR_REPORT.md` ZIP packaging verified via `ZipInputStream` in `ExampleRobolectricTest`. |
| M | Code editing, Find/Replace & validation | PASS | Validator error detection and all 12 starter templates verified in `NovaCoreUnitTest`. |
| N | File Explorer CRUD | PASS (Compiled) | Path sanitization & duplicate/rename/delete logic implemented and tested for `..` rejection. |
| O | Sandboxed Preview & console capture | PASS (Compiled) | Isolated WebView / `<iframe sandbox>` bundling tested via `bundleStandaloneHtml` unit test. |
| P | Firestore & local persistence | PASS | Firestore rules verified (4/4) against local emulator; `NovaJsonCodec` verified in Robolectric. |
| Q | Version snapshots, diff & restore | PASS | Version serialization verified in Robolectric; line-diff & restore implemented. |
| R | Real ZIP archive download | PASS | Real ZIP entries verified via `ZipInputStream` in `ExampleRobolectricTest` + CRC32 builder in HTML. |
| S | Secret exclusion & path traversal safety | PASS | Verified in `NovaCoreUnitTest` and `ExampleRobolectricTest`. |
| T | Responsive UI & standalone HTML (`>= 200 KiB`) | PASS (Size & Build) | Standalone HTML measured at **248,336 bytes**; interactive device visual rendering requires streaming emulator / browser preview. |

---

## 6. Known Limitations
- Because no interactive Android Emulator or headless browser DOM runner is available inside the cloud build container, live Android UI tap journeys, Firebase Google Sign-In interactive dialogs, and live remote Gemini API latency/quota behavior have not been executed end-to-end against live Google servers during this build.
- In the standalone HTML edition, direct browser calls to `generativelanguage.googleapis.com` rely on user-supplied API keys for local testing; public deployments must route requests through a server-side proxy so API credentials are never exposed in client code.
