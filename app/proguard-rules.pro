# Kozuo Shader ProGuard Rules

# Keep all app classes (small app — safe to keep all)
-keep class com.kozuo.shader.** { *; }

# Keep JSON parsing
-keep class org.json.** { *; }

# Keep Android components
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.service.quicksettings.TileService
-keep public class * extends android.view.View

# Keep SharedPreferences keys (string constants)
-keepclassmembers class com.kozuo.shader.Constants {
    public static final java.lang.String *;
}

# Remove logging in release
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}
