# Third-party notices — HoangSub

HoangSub sử dụng các thư viện mã nguồn mở sau. Mỗi thư viện giữ nguyên bản quyền
và giấy phép của tác giả gốc. Tệp này liệt kê các thành phần chính; danh sách đầy
đủ có trong metadata POM/AAR của từng gói khi tải qua Gradle.

## AndroidX / Jetpack (Apache License 2.0)
- androidx.core:core-ktx
- androidx.activity:activity-compose
- androidx.lifecycle:lifecycle-runtime-ktx, lifecycle-runtime-compose, lifecycle-viewmodel-compose
- androidx.compose.* (BOM 2024.12.01): ui, foundation, material3, material-icons-extended
- androidx.navigation:navigation-compose
- androidx.datastore:datastore-preferences
- androidx.documentfile:documentfile
- androidx.work:work-runtime-ktx
- androidx.security:security-crypto (Apache License 2.0)

## Media3 (Apache License 2.0)
- androidx.media3:media3-exoplayer
- androidx.media3:media3-transformer
- androidx.media3:media3-effect
- androidx.media3:media3-ui

## Kotlin / JetBrains (Apache License 2.0)
- Kotlin Standard Library, kotlinx.coroutines, kotlinx.serialization

## OkHttp / Okio (Apache License 2.0)
- com.squareup.okhttp3:okhttp
- com.squareup.okio:okio

## Google ML Kit (Terms of Service của Google)
- com.google.mlkit:text-recognition
- com.google.mlkit:text-recognition-chinese
- com.google.mlkit:language-id
- com.google.mlkit:translate

ML Kit chạy trên thiết bị. Việc sử dụng các mô hình ML Kit tuân theo Điều khoản
dịch vụ của Google cho ML Kit. Một số mô hình được tải xuống lần đầu qua dịch vụ
của Google (cần mạng), sau đó xử lý cục bộ.

## JUnit (Eclipse Public License 1.0)
- junit:junit — chỉ dùng cho unit test.

## Dịch vụ bên ngoài (không kèm mã nguồn)
- Máy chủ HoangSub API (`https://hoang-sub-api.onrender.com`) xử lý phiên âm,
  dịch và render video.
- Nhà cung cấp AI tùy chọn do người dùng cấu hình trong Cài đặt (ví dụ API tương
  thích OpenAI). Khoá API do người dùng nhập, không nằm trong mã nguồn.
- Android Text-to-Speech (TTS) của hệ điều hành cho giọng đọc trên thiết bị.

## Ghi chú
- Không có mô hình, font, câu lệnh (prompt) độc quyền nào từ ứng dụng tham khảo
  được sao chép vào dự án này.
- Nếu phân phối lại, giữ nguyên các tệp LICENSE/NOTICE đi kèm thư viện và tuân
  thủ điều khoản của Google ML Kit và nhà cung cấp AI mà bạn chọn.
