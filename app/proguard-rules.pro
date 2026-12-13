# Quy tắc ProGuard/R8 cho HoangSub.
# Giữ metadata kotlinx.serialization để các @Serializable không bị xoá.
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.hoangsub.core.model.**$$serializer { *; }
-keepclassmembers class com.hoangsub.core.model.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp/Okio cảnh báo không ảnh hưởng chức năng.
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Media3 / Transformer
-keep class androidx.media3.transformer.** { *; }
-dontwarn androidx.media3.**

# ML Kit (phản chiếu nội bộ)
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Giữ tên lớp dịch vụ và activity do manifest tham chiếu.
-keep class com.hoangsub.app.MainActivity { *; }
-keep class com.hoangsub.app.pipeline.PipelineService { *; }
