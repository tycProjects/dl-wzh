# NEXUS PROXY VPN — Android Native Kotlin

Dự án Android Native (`minSdk 26`) dùng `VpnService` và tunnel engine native `hev-socks5-tunnel` để chuyển tiếp lưu lượng qua một SOCKS5 server do người dùng cung cấp. Mã nguồn tunnel engine cùng các submodule và giấy phép gốc được vendor tại `app/src/main/jni/hev-socks5-tunnel/`.

## Phạm vi giao thức và phát hiện cấu hình

Bản này **chỉ chạy SOCKS5/SOCKS5h** khi trích xuất được endpoint cụ thể và hợp lệ:

- `DAT`: không giả định DAT là cấu hình. Chỉ nhận dạng URI `socks5://` hoặc `socks5h://` đọc được trong nội dung UTF-8.
- `MOBILECONFIG`: chỉ đọc XML/plist văn bản. Tìm URI SOCKS5 hoặc cặp khóa server/port có dấu hiệu SOCKS. Không cài profile và không áp dụng cấu hình hệ thống. Binary plist chưa hỗ trợ.
- `CRT`: phân tích X.509, issuer, subject, thời hạn, serial và cờ CA. Chứng chỉ không phải proxy; chưa có TLS-proxy adapter nên không dùng chứng chỉ cho kết nối.
- `OBB`: nhận diện magic ZIP phổ biến và có thể đọc metadata cùng tối đa 32 tên entry từ central directory trong vùng 8 MiB. Không giải nén entry và không xem OBB là VPN config.
- `DEX`: đọc header/version/kích thước/endian. Không load hoặc thực thi bytecode.
- `SO`: đọc ELF class/endian/machine và quét chuỗi tên `lib*.so` trong vùng đọc giới hạn. Không `dlopen` hoặc thực thi thư viện.

HTTP CONNECT, HTTP proxy thường, TLS-wrapped proxy và các tunnel/protocol tùy chỉnh **không được bật**. Parser không suy đoán tác dụng từ phần mở rộng. Tệp đọc tối đa 8 MiB trong bộ nhớ; không upload và không lưu bản sao nội dung.

## Tình trạng và đo đạc

Ứng dụng thực hiện TCP connect cùng SOCKS5 method/auth handshake trên mạng nền trước khi tạo TUN. Handshake không gửi lệnh CONNECT tới một đích kiểm tra. Do đó “SOCKS5 đã trả lời / chờ lưu lượng” không được trình bày là “đã kết nối”. Trạng thái “ĐÃ KẾT NỐI” chỉ xuất hiện sau khi bộ đếm TUN ghi nhận gói phản hồi. Nếu engine thoát, quyền bị thu hồi hoặc mạng nền đổi/mất, dịch vụ dừng tunnel; bản này không tự reconnect. **Dừng một Android VPN không tự bật lockdown**: khi TUN đóng, Android có thể đưa ứng dụng trở lại mạng thường. Nếu cần chặn rò lưu lượng khi tunnel ngắt, người dùng phải tự bật tuỳ chọn Android “Block connections without VPN” cho VPN/Always-on VPN tương thích; ứng dụng không thể tự bật lockdown bằng `VpnService` thông thường.

`Ping` trong giao diện được ghi rõ là thời gian SOCKS5 handshake (từ sau TCP connect tới phản hồi handshake), không phải ICMP ping. Download/upload là chênh lệch byte/giây từ bộ đếm native tunnel, không phải số giả lập. Trước khi có lưu lượng, các số tốc độ là 0; không có dữ liệu thật thì RTT hiển thị “chưa đo”.

DNS map được bật trong tunnel và UI ghi rõ chưa có probe độc lập. Ứng dụng không gửi truy vấn thử tới resolver bên ngoài không khai báo chỉ để tạo số liệu “DNS OK”. Việc phân giải DNS của ứng dụng cần proxy SOCKS5 hỗ trợ UDP relay; khả năng UDP chưa được xác nhận bằng handshake TCP.

Tunnel cấu hình IPv4/IPv6 default route và DNS map của engine. DNS của ứng dụng được chuyển qua tunnel sau khi TUN hoạt động. **Hostname của chính SOCKS5 server cần được phân giải trước khi VPN lên**, qua mạng Android chỉ định làm mạng nền; tên server đó có thể lộ cho DNS của mạng nền. SOCKS5 trong bản này không mã hóa đoạn client→proxy; xác thực username/password cũng không được mã hóa bởi SOCKS5. Chỉ dùng proxy tin cậy hoặc một SOCKS5 server được bảo vệ bởi lớp mã hóa bên ngoài mà người dùng tự quản lý. Không nhập thông tin nhạy cảm trên Wi‑Fi không tin cậy nếu không có lớp bảo vệ upstream.

Tất cả lưu lượng ứng dụng khác được route trong VPN khi VPN hoạt động; ứng dụng NEXUS tự loại khỏi VPN để tránh vòng lặp. Hỗ trợ UDP phụ thuộc khả năng UDP ASSOCIATE của proxy server. Giai đoạn handshake không xác minh relay UDP; nếu server không hỗ trợ UDP, lưu lượng UDP/DNS có thể lỗi dù TCP SOCKS5 hoạt động.

## Cấu trúc chính

```text
app/src/main/
  AndroidManifest.xml
  java/com/nexus/proxyvpn/
    MainActivity.kt       # UI, SAF picker, Android VPN consent
    FileAnalyzer.kt       # parser chỉ đọc cho sáu định dạng
    ProxyVpnService.kt    # foreground VpnService, kiểm tra SOCKS5, lifecycle, stats
    NativeTunnel.kt       # JNI facade và sinh cấu hình engine
  jni/
    Android.mk
    Application.mk
    hev-socks5-tunnel/    # engine C/C++, JNI bridge, submodules, license notices
```

- `AndroidManifest.xml`: `INTERNET`, foreground service, VPN binding. Không khai báo quyền đọc toàn bộ bộ nhớ.
- Storage Access Framework: `ACTION_OPEN_DOCUMENT` qua `OpenDocument`, không cần `MANAGE_EXTERNAL_STORAGE`.
- Tệp không được lưu lên backend; parser chỉ nhận URI SAF và đọc tại chỗ. Cấu hình xác thực được truyền trong bộ nhớ tới service/native engine, không được lưu vào SharedPreferences.
- `app/src/test/.../ProxyConfigTest.kt` có unit tests cho validation và quote YAML.

## Build APK

Cần JDK 17 trở lên, Android SDK Platform 35, Android Build Tools, Android NDK `27.2.12479018`, và internet lần đầu để Gradle tải plugin/dependencies. Mở dự án này bằng Android Studio rồi đồng ý cài các SDK component được yêu cầu, hoặc chạy từ thư mục gốc:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Debug APK được tạo tại:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Release APK:

```bash
./gradlew assembleRelease
```

Để phân phối release, cần ký APK bằng keystore do chủ dự án quản lý; không đưa keystore/password vào source control. Trên thiết bị Android 8.0+, cài APK đã tạo và mở ứng dụng. Khi nhấn CHẠY, Android hiển thị hộp thoại xin quyền VPN; người dùng phải đồng ý. Android 13+ có thể yêu cầu thêm quyền thông báo để hiển thị thông báo foreground đầy đủ.

## Chưa build hoặc kiểm chứng trong phiên này

Phiên tạo mã nguồn hiện không có Android SDK, Android NDK hay Gradle cài sẵn và không có thiết bị Android/emulator để chạy. Vì vậy **chưa tạo APK**, chưa biên dịch Kotlin/C bằng toolchain Android, chưa chạy unit test, chưa cài APK, và chưa kiểm thử tunnel end-to-end với proxy SOCKS5 thật. Mã nguồn đã vendor native engine và khai báo Gradle/NDK build; điều đó không đồng nghĩa ứng dụng đã build hoặc hoạt động trên thiết bị. Cần chạy lệnh build/test ở trên và kiểm thử trên thiết bị thật trước khi coi là phát hành được.

Việc kiểm chứng thiết bị cần bao gồm ít nhất: proxy SOCKS5 đúng/sai, xác thực sai, server chỉ hỗ trợ TCP, UDP ASSOCIATE có/không, IPv4/IPv6, DNS, revoke quyền VPN, chuyển đổi/mất mạng, dừng foreground service, Android lockdown/Always-on và memory/CPU khi nhiều kết nối.

## Giấy phép

Mã nguồn do dự án này viết được phát hành theo MIT License trong `LICENSE`. Tunnel engine `hev-socks5-tunnel` là MIT; third-party notices/giấy phép của submodule được giữ trong cây `app/src/main/jni/hev-socks5-tunnel/` và tóm tắt ở `THIRD_PARTY_NOTICES.md`. Giữ các copyright/license notices khi phân phối APK hoặc source.

Tài liệu tham khảo kỹ thuật: [Android VPN guide](https://developer.android.com/develop/connectivity/vpn), [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel).
