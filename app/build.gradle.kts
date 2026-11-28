plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.alpha.ai"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.alphaai"
        minSdk = 23
        targetSdk = 35
        versionCode = 1133
        versionName = "2.0.0"
    }
}
dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
}
