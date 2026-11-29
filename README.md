# MyShop (Android WebView e-commerce)

Application ID `com.myshop.app` · minSdk 24 · target/compileSdk 34 · AGP 8.5.2 · Gradle 8.7 · JDK 17

## Membuka project
1. Instal Android Studio (Koala atau lebih baru) dengan JDK 17 dan Android SDK 34.
2. File > Open > pilih folder `MyShop`. Android Studio akan membuat Gradle wrapper dan sync otomatis.

## Build APK
Lewat Android Studio: Build > Build Bundle(s) / APK(s) > Build APK(s).

Lewat terminal (setelah wrapper dibuat oleh Android Studio, atau jalankan `gradle wrapper --gradle-version 8.7` bila Gradle terpasang):

    ./gradlew assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
    ./gradlew assembleRelease    # app/build/outputs/apk/release/app-release.apk (ditandatangani kunci debug; ganti keystore sebelum rilis)

## Catatan
- Seluruh UI ada di `app/src/main/assets/www` dan berjalan offline.
- Data (keranjang, wishlist, pesanan, produk, profil) disimpan di localStorage perangkat: mode demo.
- Passcode dashboard penjual hanya gerbang demo di perangkat. Keamanan admin sungguhan, akun online, sinkronisasi antarperangkat, dan pembayaran memerlukan backend.
