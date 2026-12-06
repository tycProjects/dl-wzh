# ULTRA MMO 2.0 (com.ultrammo.app)

Ứng dụng đa chức năng dành cho người làm MMO, kinh doanh online, affiliate và quản lý công việc — hỗ trợ **Android APK (Kotlin + WebViewAssetLoader)** và **Website tĩnh / GitHub Pages**.

## 1. Cấu trúc thư mục
- `app/src/main/java/com/ultrammo/app/MainActivity.kt`: Mã nguồn Kotlin Android sử dụng `WebViewAssetLoader` (HTTPS nội bộ) và `Credential Manager` cho Google Sign-In Native.
- `app/src/main/assets/www/`: Toàn bộ 24 trang HTML, CSS3 (Dark/Light Mode, Glassmorphism) và JavaScript (20 Module, 210 tính năng).
- `github-pages/`: Bản sao sẵn sàng deploy trực tiếp lên GitHub Pages.

## 2. Cấu hình Firebase (`proxy-b73b2`)
1. Mở Firebase Console -> Project **proxy-b73b2** -> **Authentication** -> Bật **Google** và **Email/Password**.
2. Vào **Project Settings** -> Thêm ứng dụng Android package `com.ultrammo.app` kèm mã **SHA-1** và **SHA-256**.
3. Tải tệp `google-services.json` thật thay thế vào `app/google-services.json`.
4. Dán **Web Client ID** vào `app/src/main/res/values/strings.xml` (`default_web_client_id`) và cập nhật `FIREBASE_CONFIG.apiKey` trong `app/src/main/assets/www/js/core.js`.

## 3. Build APK Android
Mở thư mục `ULTRA-MMO/` bằng Android Studio hoặc chạy lệnh Gradle trên máy tính / Termux:
```bash
gradle assembleDebug
```
File APK xuất ra tại: `app/build/outputs/apk/debug/app-debug.apk`.
