# kotlinx.serialization keeps its own consumer rules, these are belt-and-braces for our models.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.kiwii.browser.data.**$$serializer { *; }
-keepclassmembers class com.kiwii.browser.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.kiwii.browser.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# WebView JS bridge / client callbacks
-keepclassmembers class * extends android.webkit.WebViewClient { *; }
-keepclassmembers class * extends android.webkit.WebChromeClient { *; }

# Credential Manager / Google ID
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }
