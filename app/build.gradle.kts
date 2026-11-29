plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "dev.ryu.corner"
    compileSdk = 34
    defaultConfig { applicationId = "dev.ryu.corner"; minSdk = 24; targetSdk = 34; versionCode = 178; versionName = "1.7.8" }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
