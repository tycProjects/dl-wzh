# Keep Kotlinx Serialization classes used for AI API requests/responses
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.aiscreentranslator.data.ai.**$$serializer { *; }
-keepclassmembers class com.aiscreentranslator.data.ai.** {
    *** Companion;
}
-keepclasseswithmembers class com.aiscreentranslator.data.ai.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep ML Kit classes
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
