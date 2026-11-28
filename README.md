# Memora ViEn

**Tagline:** *Keep every moment. Share what matters.* / *Lưu giữ từng khoảnh khắc. Chia sẻ điều ý nghĩa.*

A mobile-first Kotlin & Jetpack Compose social app built with a Liquid Glass Material 3 design system, bilingual **Vietnamese / English (VI | EN)** instant switching, **100% empty start** (zero demo posts, zero stock images), and real-time **Firebase Auth (Google Sign-In via Credential Manager) + Cloud Firestore** sync.

## Features
- **First-Launch Language Picker & Onboarding:** Choose Vietnamese or English on first launch, preview 3 onboarding slides, sign in with Google, and claim a unique `@username`.
- **Liquid Glass UI:** Translucent frosted glass panels, animated blue–ocean–green (`#3B82F6` → `#0EA5E9` → `#22C55E`) mesh background, Inter typography, spring animations, light/dark/system themes, reduced-motion support, and responsive bottom navigation bar / tablet navigation rail.
- **Home Feed & 24h Stories:** Multi-media carousel posts, double-tap heart burst, emoji reactions, threaded comments with `@mentions`, save collection, share to friends or copy link, and 24-hour stories.
- **Explore:** Masonry staggered grid of public posts, `#hashtag` / `@user` search, All/Photos/Videos filters, trending tags, and full-screen viewer.
- **Create Studio & Photo Editor (v1.1):** Pick multiple photos/videos via Android Photo Picker or capture via CameraX, open the dedicated Photo Edit modal (aspect crop presets, 90° rotation, color filters), trim video range, add captions, hashtags, location, audience selector (`Public`, `All friends`, `Specific friends`, `Only me`), and local drafts.
- **MP3 Music Player (v1.1):** Top-bar Music Library backed by ExoPlayer + floating persistent mini-player across tabs; all signed-in users can listen while Admin uploads/deletes `.mp3` tracks.
- **Admin Moderation Panel (v1.1):** Dedicated Shield dashboard restricted to `vansang2019lk@gmail.com` for managing users (suspend/unsuspend/delete), posts & stories, `.mp3` tracks, and safety reports.
- **Friends, Shared Albums & DMs:** Discover users, manage friend requests, block/report users, Shared With Me inbox, collaborative Shared Albums, Notifications Center, and 1-on-1 Direct Messages.
- **Profile & Settings:** Avatar/cover editing, Posts/Videos/Saved/Private tabs, "On This Day" memories, language/theme/privacy/notification toggles, blocked users management, log out, and full account deletion.

## Build & Export (APK / AAB)
- **Local Testing `.apk` & `.aab`:** Pre-built debug artifacts (`versionCode 2`, `versionName "1.1"`) are placed in `app/src/MemoraViEn-debug.apk` and `app/src/MemoraViEn-debug.aab` alongside Gradle's outputs under `app/build/outputs/`.
- **Google Play Release `.aab`:** Use AI Studio's Settings menu (**Export / Generate APK or AAB**) with your upload keystore credentials configured for Play Console distribution.
