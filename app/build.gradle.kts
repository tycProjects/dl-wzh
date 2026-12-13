plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.example.ioslockscreen"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.ioslockscreen"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "3.0"
    }
}
