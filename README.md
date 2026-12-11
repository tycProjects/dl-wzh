# MyAutoDraw v29 (ban nang cap)

## Da sua / nang cap
- **Man hinh nhap key** khi mo app: o nhap key + nut **GETKEY** (ben canh) + nut **BAM DANG NHAP**.
  Muon lam getkey / check key that: sua duy nhat file `KeyAuth.java`
  (`GETKEY_URL` va ham `verify()`; hien tai verify chi kiem tra khong de trong).
- **Fix anh bi meo / det (400x10)**: loi chia so nguyen `h / w` -> doi sang so thuc
  (MainActivity, AutoDrawService.changeSize/loadDataFromMain). Cung loi nay lam khung ve cao 0 nen khong hien anh.
- **Fix toa do ve** bi lech (chia so nguyen khi doi ty le khung -> anh), them tam pixel +0.5.
- **Khung ve hien anh mo** dung ti le; keo thanh "Kich thuoc khung" hoac nut -/+ de chinh.
- **Menu overlay**: dung dp (khong con to ca man hinh), rong 300dp, nen anh bo goc + lop phu toi.
  Keo thanh tieu de de di chuyen; nut — thu nho, nut X tat. Them nut **VE** ngay trong menu.
- Icon thu nho cung keo duoc; khung ve chi nhan cham khi menu mo (luc ve / thu nho thi cham xuyen qua game).
- Sua loi 2 luong ve chay chong nhau khi Tam dung -> Tiep tuc.
- Overlay dung kieu AccessibilityOverlay (Android 5.1+) nen khong bat buoc cap quyen cua so noi.
- Giao dien app + man hinh key lam lai (toi, bo goc, gradient), xoa class ADRT khong dung.
- Tach mau chinh xac hon (lay gia tri giua moi muc), thu nho anh muot hon, xoay anh theo EXIF.

## Build trong Code Assist
Open thu muc co `settings.gradle` -> doi Gradle sync -> Build APK(s). Key ky: `myautodraw.keystore`
(pass/alias: myautodraw) nen cai de len ban cu duoc.

## v32 — 08/12/2026: sửa lỗi nút GETKEY

- GETKEY giờ mở web lấy key **ngay trong app** (WebView toàn màn hình, có nút ‹ quay lại và ↻ tải lại) — không phụ thuộc trình duyệt ngoài, không còn bị nhảy vào app.
- Bỏ tự-động-vào-app khi mở app (trước đây app tự xác minh key đã lưu rồi nhảy thẳng vào trong, nên bấm GETKEY bị nhảy vào app).
- Web phát key xong → app tự bắt key `KHUY-...`, tự điền vào ô và đăng nhập luôn.
- Bấm link TikTok trong web → mở trình duyệt ngoài, trang đếm ngược trong app vẫn giữ nguyên.
- File sửa: `app/src/main/java/com/myautodraw/GetKeyActivity.java` (mới), `LoginActivity.java`, `AndroidManifest.xml` (versionCode 32), `build-apk.sh`.

## v33 — 09/12/2026: UI siêu đẹp + Fast Draw 1-5ms

- **Giao diện**: nâng cấp drawables (gradient, bo góc, stroke), card/glass/button premium hơn, logo ring đẹp hơn.
- **Vẽ siêu nhanh 1-5ms không lag / không văng**:
  - Cache vị trí khung 1 lần / batch.
  - Batch các điểm liền kề thành **stroke liên tục** (Path) thay vì click từng điểm → giảm tải gesture queue rất mạnh.
  - Batch size tự động theo delay (1-5ms → tối đa 48 điểm/stroke).
  - Yield nhỏ sau mỗi stroke để hệ thống xử lý mượt.
- Logic màu / layer / auto sync / setup / menu **giữ nguyên 100%**.
- VersionCode / Name = 33.

## v34 — 10/12/2026: Splash + GetKey UI siêu đẹp

- **Splash**: layout mới (logo trong logo_ring, chip version, progress trong card glass, top glow hồng), progress bar gradient hồng→tím→cyan.
- **GetKey (in-app)**: header premium — nút back/reload dạng glass tròn, title + subtitle KHUY, badge ● LIVE xanh, dải gradient accent dưới header.
- **Web getkey**: card glass sâu hơn, glow hồng, badge LIVE đẹp hơn, hero có text-shadow.
- Logic getkey / bridge / auto điền key / splash flow **giữ nguyên**.

## v35 — 11/12/2026: NOEL EDITION + lõi C++ + xoá nền

- **Giao diện Noel toàn bộ**: bảng màu đỏ / xanh thông / vàng / tuyết; nút có bóng sáng + viền vàng + hiệu ứng nhấn; thanh trượt, ô nhập, thẻ, chip, segmented đều làm lại.
  Tuyết rơi (`SnowView`), dây đèn nhấp nháy (`LightsView`), logo mũ ông già Noel + vòng kẹo gậy (`XmasLogoView`), thanh tiến trình sọc kẹo, đếm ngược đến 25/12 ở splash.
  Ảnh nền, menu và icon app được vẽ lại (đêm thông tuyết, đèn bokeh, icon có mũ Noel). Overlay menu/khung vẽ/tâm ngắm cũng đổi hết.
- **Xoá nền** (màn chính): TẮT / ✨ TỰ ĐỘNG (nhận màu nền từ viền rồi loang) / 👆 CHỌN MÀU (chạm vào ảnh), có độ nhạy + ăn viền; bỏ bụi nhỏ tự động. Ô nền trong suốt không bị vẽ.
- **Số màu tối đa**: gộp màu ít dùng vào màu gần nhất → ít lần đổi màu, vẽ nhanh hơn. Xem trước ẢNH / BẢN VẼ.
- **Lõi C++** (`app/src/main/cpp/xmasdraw.cpp`, JNI `XmasCore`): lượng tử màu, xoá nền, gộp nét. Có **bản Java cùng thuật toán** (`XmasCore.java`) tự dùng khi không có `.so` — kết quả giống hệt (đã test đối chiếu).
- **Engine vẽ mới**: các ô liền kề gộp thành nét liền (chỉ giữ điểm đầu/cuối đoạn thẳng), gửi tối đa 10 nét / 1 lần `dispatchGesture` và **chờ onCompleted** trước khi gửi tiếp (trước đây gửi liên tục làm hệ thống huỷ nét cũ → mất nét/lag). Callback chạy luồng riêng nên UI overlay không giật. Delay 1ms = nhanh nhất mà hệ thống Android cho phép.
- Build C++: `build.gradle` tự bật CMake nếu có NDK (`ndk.dir` / `ANDROID_NDK_HOME`), `build-apk.sh` tự biên dịch .so nếu thấy NDK trong SDK; không có NDK thì vẫn build bình thường (chạy bản Java).
- Web (`web/getkey`, `web/admin`): đổi sang tông Noel + tuyết rơi. Cần deploy lại lên server để WebView lấy bản mới.
- Dữ liệu dùng chung giờ là `DrawData` (thay `MainActivity.colorLayers/previewBitmap`).
