# Menu Free Fire (Android 12+)

Ứng dụng mẫu Android bằng Kotlin:
- Xin quyền truy cập ảnh theo phiên bản Android.
- Chọn ngẫu nhiên một ảnh mà người dùng đã cấp quyền.
- Hiển thị ảnh xem trước.
- Chỉ đặt hình nền sau khi người dùng nhấn nút xác nhận.
- Có thể lấy ảnh ngẫu nhiên khác.

## Build APK
1. Cài Android Studio bản mới.
2. Mở thư mục `MenuFreeFire`.
3. Chờ Gradle Sync hoàn tất.
4. Chọn **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. APK thường nằm ở `app/build/outputs/apk/debug/app-debug.apk`.

Yêu cầu: Android 12 (API 31) trở lên; JDK 17; Android SDK 35.

Lưu ý: Đây là mã nguồn dự án, không phải APK đã biên dịch. Ứng dụng không chạy ẩn, không gửi ảnh ra ngoài và không tự đổi hình nền nếu người dùng chưa nhấn xác nhận.
