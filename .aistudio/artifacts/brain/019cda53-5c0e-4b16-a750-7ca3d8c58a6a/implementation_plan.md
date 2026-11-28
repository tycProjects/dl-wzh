# Memora ViEn v1.3 — Bugfix & Shared Album Invites

A targeted stability and collaboration update for Memora ViEn that fixes bidirectional Vietnamese/English switching across all screens, eliminates indefinite loading hangs during photo and MP3 uploads with deterministic timeouts and retry recovery, and introduces secure shared album invitations via link, code, and optional password.

## User Review & Critical Decisions

> [!IMPORTANT]
> The choices confirmed during clarification shape the album sharing and upload recovery behavior below. Review and approve to begin implementation.

- **Confirmed Choice 1 — Optional Album Password**: Album owners can toggle an optional password on their shared album invite; when unset, any authenticated user with the invite code or link can join directly, and when set, entrants must supply the matching password.
- **Confirmed Choice 2 — Share & Join Entry Points**: A **Share** action sits inside the album view (with owner invite & password controls), and a **Join Album** button sits next to **New Shared Album** in the Albums tab. Deep links also pre-fill the join dialog automatically.
- **Confirmed Choice 3 — Upload Timeout & Error Recovery**: Photo post, story, album upload, and MP3 upload flows always reset loading indicators via `finally`, surface clear localized error messages on timeout or failure, preserve user inputs/media selections, and allow immediate retry.

---

## 1. Overview & Core Concept

- **What It Does**:
  1. **Bidirectional `VI <-> EN` Toggle**: Fixes the language state synchronization bug so tapping the language pill or picker switches cleanly in both directions (`EN -> VI` and `VI -> EN`) across onboarding, sign-in, top bar, settings, and secondary views.
  2. **Reliable Photo & MP3 Uploads**: Replaces unbounded sequential Firestore chunk writes and unguarded decoding with batched uploads, strict timeouts, `OutOfMemoryError`-safe full-resolution photo handling, orphaned-doc cleanup on failure, and guaranteed `finally` loading-state resets with retry support.
  3. **Shared Album Invites & Joining**: Allows album owners to enable/disable shareable invite codes and links with optional password protection, and lets any signed-in user join an album by pasting the link or code (plus password when protected).
- **Target Audience / Persona**: Existing and new Memora ViEn users (bilingual English/Vietnamese) sharing high-resolution moments, collaborative albums, and admin-curated MP3 tracks.
- **Key Value**: Eliminates frustrating UI freezes and one-way language lock-ins while making group memory collection effortless without needing prior friend-list setup.

---

## 2. User Experience & Visual Design

### Key User Flows

1. **Instant Bilingual Toggle (`VI <-> EN`)**:
   - On Language Picker, Onboarding, Google Sign-In, Main Top Bar, and Settings, tapping `VI / EN` updates persisted preferences atomically and re-composes every visible string immediately in either direction.
2. **Resilient Media & MP3 Upload**:
   - User composes a post/story (or Admin selects an `.mp3` track) and taps Share / Upload.
   - Progress bar advances smoothly as batched chunks upload.
   - If the connection drops, times out, or fails validation, the spinner stops immediately, the button re-enables, and a clear localized error message appears while keeping the user's caption, edits, and selected files intact for one-tap retry.
3. **Sharing & Joining an Album**:
   - **Share (Owner / Member)**: Inside an album modal, tapping the Share icon opens the **Share Album** sheet showing the 8-character invite code (e.g., `MV8K4P2N`), copyable invite link (`https://memoravien.app/album/MV8K4P2N`), system share action, and—for the owner—controls to enable/disable invites, regenerate the code, or set/update/remove an optional password.
   - **Join (Recipient)**: In the **Albums** tab, tapping **Join Album** opens a modal accepting either a raw code or pasted invite link (or opens pre-filled from a tapped deep link). The app previews the album title and password requirement, verifies the optional password if needed, and immediately adds the album to the user's list with full access to existing and new items.

### Visual Identity & Styling

- **Aesthetic Direction**: Continues Memora ViEn's Liquid Glass Material 3 aesthetic—translucent frosted cards (`GlassCard`, `GlassModal`), ocean-to-green brand gradient pills (`GlassButton`), animated mesh backdrop, and crisp bilingual typography.
- **Error & Recovery States**: Uses high-contrast `MemoraDanger`-tinted glass alert banners with clear retry affordances directly above the action bar on upload screens and inside the MP3 upload dialog.
- **Touch & Safe Areas**: Preserves edge-to-edge `WindowInsets`, 48dp minimum interactive targets on all new Share/Copy/Join controls, and full English/Vietnamese copy parity.

---

## 3. Key Product Decisions & Trade-Offs

- **Atomic Preference Toggle in DataStore**
  - *Chosen Approach*: Perform `VI <-> EN` toggling atomically inside `PreferencesRepository` by reading the persisted language inside the DataStore transaction (fallback to device locale if unset), and expose a single eagerly-shared `StateFlow`.
  - *Why*: Eliminates the uncollected secondary `StateFlow` bug that caused `toggleLanguage()` to stay stuck on `AppLanguage.EN` and wrongly flip `VI` back to `VI`.
  - *Alternatives Considered*: Passing current UI state back into `toggleLanguage()`; rejected as fragile against rapid double-taps.

- **Batched Chunk Writes + Deterministic Timeouts**
  - *Chosen Approach*: Commit original photo and MP3 chunks in Firestore `WriteBatch` groups (up to 8 chunks per batch) wrapped in bounded `withTimeout` guards, enforce `try/catch/finally` in ViewModels, catch `Throwable` (including `OutOfMemoryError`) in bitmap processing, and clean up incomplete metadata docs if chunk writes fail.
  - *Why*: Cuts network round-trips dramatically, prevents Firestore `.await()` from hanging forever on stalled connections, and guarantees loading spinners always clear.
  - *Alternatives Considered*: Keeping 32–45 sequential `.set().await()` calls with longer waits; rejected because sequential round-trips compound latency and cause UI timeouts.

- **Zero-Trust Salted Password Verification for Album Joins**
  - *Chosen Approach*: Pair `/albums/{albumId}` with a get-by-exact-code `/album_invites/{inviteCode}` lookup doc. The lookup doc exposes only non-sensitive metadata (`albumId`, `albumTitle`, `passwordProtected`, `active`) and denies `list` queries, while the salted `SHA-256` `passwordHash` stays strictly on the protected `/albums/{albumId}` document and is verified server-side by Firestore security rules during self-join updates.
  - *Why*: Prevents non-members from listing private albums or reading password hashes while still allowing anyone with the exact invite link/code (and password if set) to join securely.
  - *Alternatives Considered*: Storing `passwordHash` inside the readable invite doc or weakening `/albums` read rules; rejected due to security exposure.

---

## 4. Technical Architecture & Data Strategy

### Architecture & Component Diagram

```
┌──────────────────────────────────────────────────────────────────────────┐
│                       MemoraRootApp (Composition Root)                   │
│  • Observes single eager Preferences StateFlow (VI <-> EN)               │
│  • Captures deep-link invite codes (memoravien:// / https://...)         │
└──────────────┬──────────────────────────┬────────────────────┬───────────┘
               │                          │                    │
               ▼                          ▼                    ▼
┌──────────────────────────┐ ┌────────────────────────┐ ┌──────────────────┐
│  Preferences Repository  │ │  Create & Music Flows  │ │ Albums & Invites │
│  & ViewModel             │ │  & Media Processor     │ │ (Social Repo/VM) │
├──────────────────────────┤ ├────────────────────────┤ ├──────────────────┤
│ • Atomic DataStore edit  │ │ • try/finally resets   │ │ • ShareSheet     │
│   toggleLanguage()       │ │ • Batched chunk writes │ │ • JoinAlbumModal │
│ • Single Eagerly flow    │ │ • withTimeout guards   │ │ • Deep-link hook │
│ • LanguageTogglePill     │ │ • OOM-safe bitmap path │ │ • SHA-256 hash   │
└──────────────────────────┘ └───────────┬────────────┘ └────────┬─────────┘
                                         │                       │
                                         ▼                       ▼
                      ┌────────────────────────────────────────────────────┐
                      │         Cloud Firestore & Security Rules           │
                      │  • /music_tracks + chunks   • /albums + /items     │
                      │  • /original_media + chunks • /album_invites/{code}│
                      │  • Server-enforced self-join & passwordHash check  │
                      └────────────────────────────────────────────────────┘
```

### Data Model & State

- **Preferences**: Single authoritative `AppPreferences` stream started eagerly so `preferencesState` and toggle actions never diverge.
- **Upload States**:
  - Post/Story creation, MP3 upload, and Album media addition each maintain explicit loading progress, error state, and `finally` resets so UI controls recover cleanly on error or timeout.
- **Shared Album Invite Fields**:
  - `SharedAlbum` gains `inviteCode`, `inviteEnabled`, `passwordProtected` (and server-checked `passwordHash` written on updates when configured).
  - `AlbumInvite` (`/album_invites/{inviteCode}`) stores `inviteCode`, `albumId`, `albumTitle`, `ownerId`, `passwordProtected`, `active`, and timestamps.
  - Album items subcollection list/get rules check live membership on the parent album so newly joined members immediately see existing photos and videos in the album.

### Interactive Component & State Mapping

- **Language Toggle (`VI / EN`) & Settings Chips**: Triggers atomic DataStore mutation -> emits updated `AppPreferences` -> updates `LocalStrings` across every active destination.
- **Create Studio Publish & Admin MP3 Upload**: Triggers `isPublishing` / `isUploading` -> validates & encodes media safely -> writes metadata + batched chunks with timeouts -> on failure, cleans up partial doc, resets loading in `finally`, retains inputs, and renders error banner + retry action.
- **Album Share Button -> Share Modal**: Displays invite code, shareable URL (`https://memoravien.app/album/{code}`), Copy Code, Copy Link, and OS Share Sheet; owner can toggle invite access, regenerate code, and set/clear optional password.
- **Albums Tab Join Button -> Join Modal**: Parses raw code or pasted URL -> looks up `/album_invites/{code}` -> prompts for password only if `passwordProtected == true` -> computes salted `SHA-256` proof and executes atomic self-join update on `/albums/{albumId}` -> opens the newly joined album.

### Verification Plan

- **Firestore Rules Emulator Suite**: Add tests covering `/album_invites` lookup privacy (denying `list`, allowing `get` by exact code), self-join with and without password protection, rejection of wrong passwords or arbitrary field tampering, and newly joined member read access to existing album items.
- **Compile, Deploy & Package**: Deploy verified rules via Firebase RPC, compile Kotlin & unit tests, assemble APK/AAB, and export updated `MemoraViEn-debug.apk` and `MemoraViEn-debug.aab`.
