plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.droidstore.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.droidstore.app"
        minSdk = 29          // Android 10
        targetSdk = 36       // Android 16
        versionCode = 21
        versionName = "0.21.0"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // Старый d8 не понимает invokedynamic: лямбды и склейку строк собираем обычным байткодом
        freeCompilerArgs.addAll("-Xlambdas=class", "-Xstring-concat=inline", "-Xsam-conversions=class")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.foundation)
    implementation(libs.androidx.material3)
    implementation("androidx.security:security-crypto:1.0.0")
    implementation("com.google.firebase:firebase-messaging:24.0.3")
    implementation("androidx.compose.material:material-icons-core:1.6.2")
    // Закрепляем версии Kotlin-библиотек, чтобы stdlib и корутины совпадали на устройстве
    implementation("org.jetbrains.kotlin:kotlin-stdlib:2.4.21")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

}

// Google Services (Firebase) подключаем только вне WZH: сборщик на телефоне меняет имя пакета,
// и тогда плагин не находит нужный клиент в google-services.json. Вне WZH всё работает как обычно.
val isTermuxBuild = System.getenv("PREFIX")?.contains("com.termux") == true
if (!isTermuxBuild) {
    apply(plugin = "com.google.gms.google-services")
}
