plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.carrom.aim"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.carrom.aim"
        minSdk = 26
        targetSdk = 28
        versionCode = 1
        versionName = "1.0"
    }
}
