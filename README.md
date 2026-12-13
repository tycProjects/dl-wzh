# HoangSub

Ứng dụng Android dịch video, biên tập phụ đề và lồng tiếng, giao diện tối
charcoal/tím/xanh. Xây dựng bằng Kotlin + Jetpack Compose, Media3, OkHttp và
backend FastAPI của HoangSub.

> Trạng thái: mã nguồn hoàn chỉnh, `:core` có 54 unit test chạy qua. Các luồng
> cần thiết bị thật hoặc token backend được đánh dấu rõ trong bảng trạng thái
> bên dưới — không có tính năng nào được báo "hoàn thành" khi chưa kiểm thử.

## Tính năng

| # | Màn hình | Chức năng |
|---|----------|-----------|
| 1 | Dịch video | Chọn video/audio → tải lên → phiên âm → dịch → lưu SRT, chạy nền với tiến trình và huỷ |
| 2 | AI voice | Tạo giọng đọc bằng TTS trên thiết bị hoặc backend, ghép theo mốc thời gian phụ đề |
| 3 | SRT editor | Nhập/xuất SRT, VTT, ASS; sửa cue, tách/gộp/dịch thời gian, sửa overlap, tìm kiếm |
| 4 | Video tools | Cắt video, tách/xuất âm thanh, burn phụ đề trực tiếp trên máy |
| 5 | AI tools | Trợ lý AI (tóm tắt, dịch, biên tập phụ đề) qua API tương thích OpenAI do người dùng cấu hình |
| 6 | My Projects | Danh sách dự án, mở, đổi tên, xoá, xuất kết quả |
| 7 | Settings | Token backend, base URL, kiểu header, nhà cung cấp AI, giọng TTS, thông tin |

### Xử lý ở đâu?

| Luồng | Nơi xử lý |
|-------|-----------|
| Phiên âm, dịch máy, render video, TTS giọng backend | Backend HoangSub (`https://hoang-sub-api.onrender.com`) |
| TTS giọng hệ thống, OCR ảnh/phụ đề cứng, cắt video, burn phụ đề | Trên thiết bị (Android TTS, ML Kit, Media3 Transformer) |
| Trợ lý AI | Nhà cung cấp bên ngoài do người dùng cấu hình (mặc định endpoint tương thích OpenAI) |

Không có API key nào được nhúng trong ứng dụng. Token backend và khoá AI do
người dùng nhập trong **Cài đặt** và được lưu bằng Android Keystore
(EncryptedSharedPreferences) khi thiết bị hỗ trợ.

## Yêu cầu

- Android 8.0 (API 26) trở lên, khuyến nghị Android 10+.
- JDK 17.
- Android SDK Platform 35 + Build-Tools 35.0.0 (Android Studio tự tải).
- Kết nối mạng cho các luồng dùng backend/AI. Backend Render free tier có thể
  mất 15–30 giây khởi động nguội.

## Build

### Android Studio

1. Mở thư mục `hoangsub/` bằng Android Studio (Ladybug hoặc mới hơn).
2. Chờ Gradle sync (lần đầu tải khoảng 300–500 MB thư viện).
3. Chọn thiết bị/emulator API 26+ rồi Run.

### Dòng lệnh

```bash
cd hoangsub
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Bản release cần keystore riêng:

```bash
./gradlew :app:assembleRelease
# APK chưa ký: app/build/outputs/apk/release/app-release-unsigned.apk
```

### Chỉ chạy unit test lõi (không cần Android SDK)

Module `:core` là JVM thuần, có thể kiểm thử trên máy không có SDK:

```bash
./gradlew -PskipAndroid=true :core:test
```

## Thiết lập backend

1. Mở **Settings → Backend**.
2. Nhập token do quản trị viên HoangSub cấp.
3. Giữ base URL `https://hoang-sub-api.onrender.com` (có thể đổi nếu tự host).
4. Nhấn **Kiểm tra kết nối**.

Ứng dụng tự dò tên header xác thực theo thứ tự:

1. `Authorization: Bearer <token>`
2. `X-API-Token: <token>`
3. `X-Api-Key: <token>`
4. `X-Token: <token>`
5. `Authorization: <token>` (raw)

Kiểu hoạt động được ghi nhớ. Nếu tất cả đều trả 401, kiểm tra lại token — thông
báo lỗi thực tế từ máy chủ sẽ hiển thị trong ứng dụng.

## Quyền và dữ liệu

- Chỉ dùng Storage Access Framework (SAF) để chọn/xuất tệp; không xin quyền
  đọc toàn bộ bộ nhớ.
- Video/âm thanh tạm nằm trong bộ nhớ riêng của ứng dụng, có thể xoá trong
  **Settings → Bộ nhớ tạm**.
- Không có Firebase, Play Billing, analytics hay quảng cáo.
- `allowBackup=false`; token lưu trong Keystore.

## Kiến trúc

```
app/    Android UI, Media3, ML Kit, Android TTS, pipeline nền
core/   JVM thuần: model, SRT/VTT/ASS, WAV, HTTP client, upload, parse
```

- `ui/` — Compose screens + ViewModel nhỏ gọn (`rememberViewModel`).
- `pipeline/` — `PipelineController` điều phối upload → transcribe → translate,
  `PipelineService` chạy foreground service.
- `data/` — `ProjectStore` (JSON nguyên tử), `SettingsRepository`, `SecretStore`.
- `media/` — `VideoEditor` (Media3 Transformer), `SubtitleOverlay`, `DeviceTts`.
- `ocr/` — ML Kit text recognition; `translation/` — ML Kit dịch cục bộ.
- `core/backend/` — `HoangSubHttpClient` (retry/backoff, upload từng phần, poll
  job), `ResumableUploader`.

## Trạng thái kiểm thử

| Hạng mục | Trạng thái | Ghi chú |
|----------|-----------|---------|
| SRT/VTT/ASS codec, timecode, split/merge/shift | ✅ Unit test | 54 test `:core` |
| WAV gain/concat | ✅ Unit test | |
| HTTP client, parse lỗi, upload resume | ✅ Unit test | Dùng MockWebServer |
| Compile toàn bộ app + APK debug | ✅/⚠️ | Xem ghi chú build cuối README |
| Dịch video end-to-end | ⏳ Chưa kiểm thử | Cần token backend thật |
| TTS thiết bị | ⏳ Chưa kiểm thử trên máy | Cần giọng TTS cài sẵn |
| OCR / burn phụ đề / cắt video | ⏳ Chưa kiểm thử trên máy | Cần video thật |
| AI tools | ⏳ Chưa kiểm thử | Cần API key người dùng |

## Giấy phép và bên thứ ba

Xem [NOTICE.md](NOTICE.md). Không có mô hình/font/prompt độc quyền từ ứng dụng
tham khảo nào được sao chép.
