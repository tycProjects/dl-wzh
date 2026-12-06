# ForgeAPK: tidak ada aturan khusus (minify dimatikan).
# Jika isMinifyEnabled diaktifkan, pertahankan kelas Room & OkHttp:
-keep class androidx.room.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
