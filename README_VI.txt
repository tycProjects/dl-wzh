DEVICE GUARD – Android 9 – mã nguồn thử nghiệm
=================================================
Đây là SOURCE ZIP, không phải APK đã biên dịch.

Có giao diện 2 tab, toggle Auto xóa Memory, trạng thái quyền, dung lượng thiết bị
và console. Phần native chỉ thử gọi API PackageManager ẩn xóa CACHE khi có quyền
DELETE_CACHE_FILES. Không gọi clearApplicationUserData và không xóa dữ liệu ứng dụng.

QUAN TRỌNG:
- CLEAR_APP_CACHE / DELETE_CACHE_FILES là quyền signature|privileged trên AOSP.
- APK cài bình thường không tự nhận được quyền này bằng cách khai báo Manifest.
- Muốn chạy chức năng dọn cache app khác cần firmware cho phép cài dưới dạng
  privileged system app và allowlist quyền trong cấu hình hệ thống.
- ROM Vsmart có thể chặn API ẩn; phải thử trên firmware thực tế.
- Khi thiếu quyền, toggle không bật và ứng dụng báo rõ. Không ghi nhận thành công giả.
- Project cần Android Studio/Gradle; WZH HTML-only không chạy được Kotlin native service.

GHI CHÚ THỬ NGHIỆM:
- Khi quyền đặc quyền có mặt, service quét app và gửi yêu cầu xóa cache theo chu kỳ
  30 phút. Mỗi kết quả chỉ ghi thành công khi callback hệ thống trả true.
- Dung lượng cache đã xóa theo MB chưa được đo chính xác trong bản này; console
  hiển thị kết quả callback, không bịa số MB.
- Cần build và kiểm thử trên đúng firmware. Không có bảo đảm compile/run trên WZH.
