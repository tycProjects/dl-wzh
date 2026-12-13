# HoangSub — Giai đoạn 1: Phân tích APK tham khảo & trạng thái đầu vào

Ngày: 2026-12-13
Trạng thái: **Đang chờ source ZIP** — chưa thể kết luận về source hiện tại.

## 1. Tệp đầu vào thực tế nhận được

| Tệp | Kích thước | Trạng thái |
|---|---|---|
| `base.apk` (tên gốc: vTranslate.apk) | 44.361.569 bytes | Đã nhận, đọc được |
| `HOANG-SUB-source-updated.zip` | — | **KHÔNG có trên máy** |

Đã kiểm tra: thư mục uploads chỉ có `base.apk`; không tìm thấy ZIP trong home/projects,
/sdcard (không có quyền đọc bộ nhớ điện thoại). Vì vậy **chưa có cơ sở để phân tích source,
chưa có mã nguồn nào bị sửa**.

## 2. Thông tin APK tham khảo (đã xác minh bằng aapt + đọc binary)

- Tên hiển thị: **vTranslate**
- Package: `com.tieuhongtuyen.vtranslate.gp`
- versionName `1.0.5`, versionCode `21`
- minSdk `26`, targetSdk/compileSdk `36`
- Kiến trúc: Kotlin + Jetpack Compose + Navigation Compose + Hilt + Room + DataStore
  + Media3/ExoPlayer + OkHttp + kotlinx.serialization + FFmpeg-Kit (arthenica)
  + ONNX Runtime + sherpa-onnx + ncnn (PaddleOCR) + ML Kit (OCR, dịch offline)
- Bảo vệ: wrapper **PairIP** (`com.pairip.application.Application`), Firebase
  Analytics/Remote Config/Database/App Check, Play Billing 8.0.0.
- **Đây là APK base của App Bundle, không phải APK đầy đủ**: manifest khai báo
  `requiredSplitTypes="base__abi,base__density"`, trong APK không có thư mục `lib/`.
  Các engine native (`*.so`) nằm ở split APK ABI không được cung cấp. Vì vậy không thể
  chạy thử APK này độc lập và không thể kết luận đầy đủ về native layer.

### 2.1 Chức năng suy ra từ manifest / service / quyền

| Bằng chứng | Chức năng |
|---|---|
| `MainActivity` + Compose + Navigation | App một activity, UI Compose |
| `BubbleService` + `SYSTEM_ALERT_WINDOW` | Dịch màn hình realtime bằng bong bóng nổi |
| `CapturePermissionActivity` + `MediaProjection` | Chụp màn hình để OCR/dịch |
| `SubtitleForegroundService` (`specialUse` = "Subtitle OCR extraction") | Trích phụ đề bằng OCR chạy nền, có notification |
| `RECORD_AUDIO`, `FOREGROUND_SERVICE_MICROPHONE` | Ghi âm / nhận giọng nói |
| `READ/WRITE_EXTERNAL_STORAGE` (giới hạn SDK cũ) | Chọn/xuất video, phụ đề |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Gọi backend/API AI |
| `POST_NOTIFICATIONS`, `WAKE_LOCK` | Tiến trình dài, thông báo |

### 2.2 Tài nguyên AI có trong base APK

- **PaddleOCR PP-OCRv5**: `ch_PP-OCRv5_mobile_det.bin` (2.36 MB) + `rec.bin` (8.24 MB),
  `paddleocr_keys.txt`, `ppocrv5_keys.txt`.
- **ML Kit OCR**: model Hani/Kore/Latn, layout analysis, `tflite_langid`.
- **VieNeu-TTS**: tokenizer, `vieneu_vi_g2p.json`, 14 giọng `.npy`, file quản lý model.
- **Kokoro**: `cmudict_ipa.dict`, 14 giọng `.npy`, từ điển tiếng Việt.
- **Piper**: toàn bộ `espeak-ng-data` (358 tệp) — model giọng `.onnx` không có trong base,
  nhiều khả năng tải từ Hugging Face khi dùng.
- **59 font** cho phụ đề/typography (Fira, Lora, Playfair, Lobster, font Việt...).
- **ML Kit Translate**: model dịch offline đóng gói kèm (`translate_models_metadata.json`).

### 2.3 Pipeline và tích hợp mạng phát hiện trong DEX

- URL backend/API: `https://api.groq.com/openai/v1/audio/transcriptions` (Whisper),
  `chat.deepseek.com`, `gemini.google.com` (Gemini/DeepSeek **web client**, không phải API chính thức),
  `editor-api-sg.capcutapi.com` và endpoint TikTok (TTS), `127.0.0.1:7860`,
  model tải từ `huggingface.co/datasets/hongtuyen/vTranslate`.
- Khóa API do người dùng nhập: `gemini_api_key`, `google_api_key`, `groq_api_key`
  (không thấy khóa hardcode trong DEX).
- Prompt nghiệp vụ có sẵn: dịch phụ đề 1-1 theo ID, giữ ngữ cảnh/thể loại phim,
  lọc rác OCR, rút gọn phụ đề để vừa thời lượng TTS, OCR cleaner.
- Quy trình 6 bước trong app: nhập video → chọn vùng → OCR → dịch AI →
  TTS → căn timeline → xuất FFmpeg.
- Có Voice Cloning (VieNeu), dịch màn hình realtime, trình biên tập video,
  trợ lý AI (persona "toxic"/"cute" — **không phù hợp thương hiệu HoangSub**).

### 2.4 Kết luận về APK

APK là **bản tham khảo tính năng/giao diện**, không phải nguồn để khôi phục mã.
Không thể và không nên tuyên bố đã khôi phục source vTranslate: code bị PairIP bảo vệ,
native layer thiếu, và các model/font/prompt là tài sản riêng. Khi xây HoangSub sẽ:
- Chỉ dùng APK để đối chiếu luồng chức năng và bố cục.
- Không sao chép model/font/prompt độc quyền; dùng thư viện/model có giấy phép rõ ràng
  (PaddleOCR Apache-2.0, Piper MIT, Kokoro, ML Kit theo điều khoản Google, FFmpeg LGPL/GPL
  tùy build) và giữ NOTICE/license tương ứng.

## 3. Backend `https://hoang-sub-api.onrender.com`

Đã kiểm tra trực tiếp ngày 2026-12-13:

- `GET /` → 404; `GET /docs` → 200; `GET /openapi.json` → 200.
- OpenAPI: **"HOANG SUB API" v1.0.0**.
- `GET /api/status` → 200 `{"service":"hoang-sub","version":"1.0.0","authorized":false}`
- Các endpoint còn lại trả **401-style JSON** `{"error":{"code":"unauthorized",
  "message":"Token không đúng hoặc chưa nhập."}}` → **cần token**.
- OpenAPI không khai báo security scheme, nên chưa xác định được tên header token.
- Render free tier: cold start ~17–18 giây (cần timeout/retry/UI chờ trong app).

Các endpoint (đã đọc spec):

| Nhóm | Endpoint | Ghi chú |
|---|---|---|
| Upload | `POST /api/upload`, `POST /api/upload/init`, `GET /api/upload/{id}`, `PUT /api/upload/{id}` | Upload chunk, resume được |
| ASR | `POST /api/transcribe` | `file_id`, `language=auto`, engine `faster-whisper`/`sherpa-whisper`/`openai-api` |
| Dịch | `POST /api/translate` | `project_id`, `target_lang`, `segments[{id,text}]`, style natural/literal/concise |
| TTS | `POST /api/tts`, `GET /api/tts/voices?provider=&language=` | provider/voice/speed/format, `fit_to_timing`, segments |
| Render | `POST /api/render` | burn phụ đề, vị trí/cỡ/màu, âm lượng, delay, resolution, container, CRF |
| Audio | `POST /api/convert/audio` | mp3/wav/m4a |
| Jobs | `GET /api/jobs/{id}`, `DELETE /api/jobs/{id}` | tác vụ bất đồng bộ |
| Khác | `GET /api/providers`, `GET/DELETE /api/projects`, `GET /api/files/{id}` | provider, dự án, tải kết quả |
| Callback | `POST /api/vbee/callback` | tích hợp Vbee TTS |

Thiết kế này khớp trực tiếp với 4 khối: dịch video, TTS, dự án, xuất video. App cần
upload theo chunk + poll job + tải file, có retry khi mạng chập chờn.

## 4. Những gì chưa thể làm / chưa thể kết luận

1. **Không có source ZIP** → chưa biết source hiện có gì, chưa thể "giữ nguyên tính năng
   đang hoạt động", chưa thể build/kiểm thử.
2. **Chưa có token backend** → chưa gọi thử transcribe/translate/tts/render thực tế.
3. APK thiếu split ABI → không chạy được bản tham khảo trên máy.
4. Chưa có Android SDK/JDK trong môi trường Termux này. Việc build APK sẽ dùng
   GitHub Actions (ổn định, có sẵn SDK) hoặc Android Studio trên máy người dùng;
   tôi sẽ cung cấp workflow và hướng dẫn.

## 5. Kế hoạch ngay khi có source ZIP

### Giai đoạn 1 (tiếp) — Kiểm kê source
- Giải nén vào thư mục làm việc mới, **không sửa ZIP gốc**.
- Đọc `settings.gradle(.kts)`, các `build.gradle(.kts)`, `gradle/libs.versions.toml`,
  `AndroidManifest.xml`, `local.properties` mẫu, CI workflow.
- Lập bảng: module → màn hình → ViewModel/Repository → endpoint → trạng thái
  (hoạt động / dở dang / chỉ UI / không có xử lý).
- Chạy `./gradlew assembleDebug` (qua CI) để có baseline build; ghi lại lỗi hiện có.
- Đối chiếu từng mục A–F trong yêu cầu với source; đánh dấu rõ khoảng trống.

### Giai đoạn 2 — Nền tảng
- Sửa cấu trúc build, điều hướng, theme tối (đen than #121212, tím #7C4DFF,
  xanh dương #2979FF), rebrand toàn bộ chuỗi hiển thị sang HoangSub, bỏ thông tin tác giả cũ.
- Chuẩn hóa `ApiClient`: base URL, timeout cho Render cold start, retry/backoff,
  xử lý lỗi có mã, upload chunk resume, poll job.
- Cấu hình token qua `Settings` (nhập tay, lưu EncryptedSharedPreferences/DataStore)
  và/hoặc `BuildConfig` từ CI secret — **không hardcode**.

### Giai đoạn 3 — Tính năng (thứ tự ưu tiên)
1. Chọn video → transcribe → dịch → sửa phụ đề → xuất SRT → render (backend).
2. Trình sửa SRT offline đầy đủ (thêm/xóa/sửa, thời gian, shift, split/merge,
   đổi định dạng SRT/VTT/ASS, autosave).
3. TTS: text → chọn provider/giọng → speed/volume → nghe thử → xuất file;
   adapter mở cho Piper/VieNeu/Kokoro/ElevenLabs/OpenAI-compatible.
4. OCR video: trích frame theo khoảng thời gian, ML Kit OCR on-device trước;
   PaddleOCR/sherpa chỉ khi có model+license phù hợp.
5. Công cụ video FFmpeg: cắt, trích audio, convert, burn phụ đề, tiến trình + lỗi rõ.
6. Trợ lý AI: API tương thích OpenAI, dịch/biên tập/sửa ngữ pháp/tóm tắt.

### Giai đoạn 4 — Kiểm thử
- Unit test parser SRT, time shift, split/merge, retry/error mapping.
- Test API thật với token; test mạng yếu/ngắt giữa upload; video dài > 30 phút.
- Test quyền SAF (READ_MEDIA_VIDEO Android 13+), notification, foreground service.
- Chỉ đánh dấu hoàn thành khi có log/kết quả thực tế.

### Giai đoạn 5 — Bàn giao
- Source đầy đủ + GitHub Actions build APK + hướng dẫn build + bảng tính năng
  hoàn thành/chưa hoàn thành + giấy phép bên thứ ba.

## 6. Quyết định cần người dùng xác nhận

1. Gửi lại `HOANG-SUB-source-updated.zip` (bắt buộc để làm đúng yêu cầu).
2. Token backend: cấp qua đâu? (người dùng nhập trong Cài đặt / CI secret / backend
   mở endpoint cho app). Tuyệt đối không nhúng token vào source.
3. Có giữ Play Billing + Firebase như APK tham khảo không? Đề xuất **bỏ** cho bản
   HoangSub (không cần thanh toán/analytics, giảm dung lượng và quyền).
4. Có cần giữ các tính năng nâng cao của APK (dịch màn hình realtime, voice cloning,
   trình editor timeline) trong phạm vi đợt này, hay chỉ 7 mục trang chủ đã nêu?
