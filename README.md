# SkyZenHub APK Builder (AndroidIDE Project)

Aplikasi Android untuk mengonversi file `index.html` atau arsip `.zip` project web menjadi `.apk` langsung di HP, lengkap dengan penandatanganan APK v1/v2/v3 (`apksig`).

## Cara Build di AndroidIDE
1. Ekstrak `SkyZenHub_APK_Builder.zip` ke penyimpanan HP.
2. Buka folder `SkyZenHub_APK_Builder` di **AndroidIDE**.
3. Tunggu Gradle sync selesai (modul `:stub` akan otomatis dikompilasi dan disalin ke `app/src/main/assets/stub_base.apk` saat build).
4. Tekan **Run / Build** untuk menghasilkan dan memasang aplikasi **SkyZenHub APK Builder**.
5. Output APK hasil konversi di dalam aplikasi otomatis tersimpan di `Download/SkyZenHub_APK/`.
