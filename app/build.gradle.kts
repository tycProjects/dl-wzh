import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// API key tertanam saat build. Urutan: -PRC_API_KEY, env RC_API_KEY, lalu keys.properties.
// Tidak ada UI untuk mengganti key: ganti hanya dengan build ulang.
val keyFromFile: String = Properties().let { p ->
    val f = rootProject.file("keys.properties")
    if (f.exists()) f.inputStream().use { p.load(it) }
    p.getProperty("RC_API_KEY", "")
}
val rcKey: String = (project.findProperty("RC_API_KEY") as String?)
    ?.takeIf { it.isNotBlank() }
    ?: System.getenv("RC_API_KEY")?.takeIf { it.isNotBlank() }
    ?: keyFromFile

android {
    namespace = "com.hyouken.ai"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.hyouken.ai"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
        buildConfigField("String", "RC_API_KEY", "\"$rcKey\"")
        buildConfigField("String", "RC_BASE_URL", "\"https://api.runcomputer.id/v1\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Ditandatangani dengan debug key supaya APK langsung bisa dipasang.
            // Untuk Play Store, ganti dengan keystore sendiri.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-service:2.8.4")
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")
    implementation("androidx.activity:activity-compose:1.9.1")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("io.coil-kt:coil-compose:2.6.0")
}
