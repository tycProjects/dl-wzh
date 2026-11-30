# Ethio Tik (Android)

Short-form vertical video social media Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Media3 ExoPlayer**, **CameraX**, **Room**, and **Firebase Authentication & Cloud Firestore**.

## Core Capabilities Implemented

- **Authentication & Security**: Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption` + silent `GetGoogleIdOption`), root auth-gated navigation (`key(uid)`), zero-trust Firestore security rules (`firestore.rules`) verified with `@firebase/rules-unit-testing`.
- **Vertical Video Feed**: For You (ranked by `RuleBasedRecommendationEngine`), Following, and Friends tabs backed by Media3 `ExoPlayer` tuned for 2GB RAM devices (low-memory `DefaultLoadControl`, `beyondViewportPageCount = 0`, lifecycle-bound release, HLS `.m3u8` + MP4 + local URI support, double-tap like, playback speed/mute, error recovery).
- **CameraX Recording & Video Editor**: Runtime `CAMERA` / `RECORD_AUDIO` flow, CameraX `VideoCapture<Recorder>`, zero-permission Android Photo Picker (`PickVisualMedia.VideoOnly`), `MediaMetadataRetriever` metadata & thumbnail extraction, clip trimming, Ethiopian color grade filters, Music Library selection, offline Room Drafts, and upload progress with cancellation.
- **Social, Discovery & Messaging**: Real-time Likes, Comments, Bookmarks, Follows, Shares, Notifications, Direct Messages, Discover search with Room history, Trending Hashtags, LIVE Broadcast Hub, Creator Studio Analytics, Wallet Ledger, Settings & Privacy, Help Center, and Admin Moderation Dashboard.

## Build & Test Commands

```bash
# Run unit tests
gradle :app:testDebugUnitTest

# Build debug APK
gradle :app:assembleDebug

# Run Firestore security rules tests (with Firestore emulator on port 8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

## External Production Infrastructure Notes

The Android app is wired to a live Firebase Auth + Firestore backend. To scale to a full multi-region production deployment, connect the following external services with your own credentials:
- **Object Storage + CDN + FFmpeg Transcoding**: S3-compatible bucket (e.g., AWS S3 / Cloudflare R2) + FFmpeg HLS transcoding pipeline for uploading local recorded MP4 files into global `.m3u8` CDN URLs.
- **Low-Latency LIVE Video Ingest**: External WebRTC/RTMP media server (e.g., LiveKit, Mux, or AWS IVS) paired with the Firestore LIVE room signaling layer.
- **Payment Gateways**: Merchant credentials for Telebirr, Chapa, or Google Play Billing for real coin purchases and creator ETB payouts.
