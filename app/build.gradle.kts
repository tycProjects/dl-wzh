plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.xyya.mouse"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.xyya.mouse"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }
}
