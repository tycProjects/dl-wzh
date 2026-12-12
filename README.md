# ZipExplorer

Native Android GitHub repository manager and secure ZIP archive explorer built with Kotlin, Jetpack Compose, Hilt, Room, DataStore, Retrofit, WorkManager, and a standalone Node.js OAuth token-exchange backend.

## Architecture Overview

- **Android App (`/app`)**:
  - **Presentation (`ui/`)**: Material 3 dark charcoal UI, type-safe Navigation Compose, 3-tab bottom navigation (`Home`, `Projects`, `Settings`), and reactive StateFlow ViewModels.
  - **Domain (`domain/`)**: Immutable models, typed `AppError` hierarchy, repository contracts, and `TreeBuilder`.
  - **Data & Security (`core/`, `data/`)**:
    - `KeystoreCryptoManager` (Android Keystore AES-256-GCM) + `SecureTokenStorage` (DataStore) for encrypted OAuth tokens.
    - `ZipProcessor` / `ZipStreamExtractor` with ZIP Slip path traversal protection, canonical path confinement, signature verification, and decompression bomb limits.
    - `ZipExplorerDatabase` (Room) persisting project metadata, per-account staged `ADDED`/`MODIFIED`/`DELETED` changes, and branch base commit snapshots for conflict detection.
    - `GitHubProjectRepositoryImpl` using the GitHub REST API and Git Data API (`POST /git/blobs`, `POST /git/trees`, `POST /git/commits`, `PATCH /git/refs/heads/{branch}`).
- **OAuth Backend (`/backend`)**:
  - **Framework & Runtime**: Standalone Node.js 20+ (`node:http`, ESM, zero external npm dependencies).
  - **Endpoints**:
    - `GET /` — Service status JSON.
    - `GET /health` — Render health check endpoint (`{ status: "ok", configured: true|false }`).
    - `GET /oauth/github/callback` — OAuth callback redirector forwarding `code` and `state` (or OAuth error params) to `zipexplorer://oauth/callback`.
    - `POST /oauth/github/exchange` — Exchanges PKCE authorization code with GitHub using `GITHUB_CLIENT_ID` and `GITHUB_CLIENT_SECRET`, verifies user via `GET /user`, and returns token + profile.
    - `POST /oauth/github/revoke` — Revokes the user's OAuth grant via GitHub's application token endpoint on sign-out.

---

## Deploying the Backend to Render (Production)

The backend lives in `/backend` and runs completely independently of the Android Gradle project.

### Render Service Settings

| Setting | Value |
| :--- | :--- |
| **Runtime / Environment** | `Node` (Node.js 20+, pinned via `backend/.nvmrc`) |
| **Dependencies** | Zero third-party npm dependencies (uses Node.js built-in `node:http`, `node:path`, `node:url`, and `fetch`) |
| **Root Directory** | `backend` |
| **Build Command** | `npm test` |
| **Start Command** | `npm start` |
| **Health Check Path** | `/health` |

### Required Environment Variables (Set in Render Dashboard)

- `GITHUB_CLIENT_ID`: Your GitHub OAuth App Client ID.
- `GITHUB_CLIENT_SECRET`: Your GitHub OAuth App Client Secret (keep strictly server-side; never put in the Android app).
- `ALLOWED_REDIRECT_URI`: `zipexplorer://oauth/callback`
- `NODE_ENV`: `production`
- *(Render automatically injects `PORT`; `server.js` binds to `0.0.0.0:$PORT`.)*

### Step-by-Step Deployment

1. **Create a GitHub OAuth App**:
   - Open **GitHub → Settings → Developer settings → OAuth Apps → New OAuth App**.
   - Set **Authorization callback URL** to `zipexplorer://oauth/callback` (or `https://<your-render-service>.onrender.com/oauth/github/callback`, which forwards `code` and `state` to `zipexplorer://oauth/callback`).
   - Copy the generated **Client ID** and generate a **Client Secret**.

2. **Deploy on Render**:
   - **Option A (Render Blueprint using `render.yaml`)**:
     1. Push this repository to GitHub.
     2. In the Render Dashboard, click **New + → Blueprint** and connect your repository.
     3. Render reads `/render.yaml` automatically (`rootDir: backend`, `buildCommand: npm test`, `startCommand: npm start`, `healthCheckPath: /health`).
     4. When prompted, enter your `GITHUB_CLIENT_ID` and `GITHUB_CLIENT_SECRET`.
   - **Option B (Manual Render Web Service)**:
     1. In the Render Dashboard, click **New + → Web Service** and select your repository.
     2. Set **Root Directory** to `backend`.
     3. Set **Runtime** to `Node`.
     4. Set **Build Command** to `npm test`.
     5. Set **Start Command** to `npm start`.
     6. Under **Advanced → Health Check Path**, set `/health`.
     7. Add the required Environment Variables (`GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET`, `ALLOWED_REDIRECT_URI=zipexplorer://oauth/callback`, `NODE_ENV=production`) and deploy.

   - **Note if you previously saw `open Dockerfile: no such file or directory`**:
     - That error happens when the Render Web Service was created with **Runtime = Docker** instead of **Runtime = Node** (and/or without **Root Directory = `backend`**). Render does not switch an existing manual Docker Web Service to Node automatically via `render.yaml` alone—delete/recreate the service as a **Node** Web Service (or via **New + → Blueprint** using `/render.yaml`), verify **Root Directory** is `backend`, **Build Command** is `npm test`, **Start Command** is `npm start`, and **Health Check Path** is `/health`.

3. **Verify the Deployed Backend**:
   - Open `https://<your-render-service>.onrender.com/health`.
   - Confirm the response is `{"status":"ok","configured":true}`.

4. **Connect the Android App**:
   - In the AI Studio **Secrets** panel (or local `.env` copied from `.env.example`, never committed to git), set:
     ```properties
     GITHUB_CLIENT_ID=<your_github_client_id>
     OAUTH_BACKEND_URL=https://<your-render-service>.onrender.com
     ```
   - Never place `GITHUB_CLIENT_SECRET` inside the Android project or APK.

---

## Local Development, Testing & APK Build

- **Run Backend Locally**:
  ```bash
  cd backend
  cp .env.example .env   # fill in GITHUB_CLIENT_ID and GITHUB_CLIENT_SECRET
  npm test
  npm start
  ```
- **Run Backend Unit Tests**:
  ```bash
  cd backend && node --test server.test.js
  ```
- **Run Android Unit Tests**:
  ```bash
  ./gradlew :app:testDebugUnitTest --tests "com.example.ZipEngineUnitTest" --tests "com.example.GitHubApiMockWebServerUnitTest" --tests "com.example.ExampleUnitTest"
  ```
- **Build Debug APK**:
  ```bash
  ./gradlew :app:assembleDebug
  ```
