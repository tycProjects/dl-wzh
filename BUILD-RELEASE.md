# Build APK

## Debug APK
1. Ekstrak ZIP.
2. Buka folder `JASTMIN_CAM_ULTRA` melalui Android Studio.
3. Pastikan JDK 17 dan Android SDK Platform 35 terpasang.
4. Tunggu Gradle Sync selesai.
5. Jalankan `gradle :app:assembleDebug` atau `./build-apk.sh`.
6. Hasil: `app/build/outputs/apk/debug/app-debug.apk`.

## Release APK
1. Di Android Studio pilih **Build > Generate Signed Bundle / APK**.
2. Pilih **APK**, lalu buat atau pilih keystore pribadi.
3. Pilih build variant `release`, lalu selesaikan wizard.
4. Simpan keystore dan password dengan aman. Jangan kirim keystore kepada orang lain.

Release signing belum dikonfigurasi karena membutuhkan keystore pribadi milik pemilik aplikasi.
