plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
repositories {
    google()
    mavenCentral()
}
android {
    namespace = "com.chatlock.app"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.chatlock.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.biometric:biometric:1.1.0")
}
