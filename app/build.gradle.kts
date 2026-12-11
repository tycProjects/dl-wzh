plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.vmshader.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.vmshader.app"
        minSdk = 30
        targetSdk = 34
        versionCode = 45
        versionName = "45"
        ndk { abiFilters += listOf("arm64-v8a") }
        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17"
            }
        }
    }

    // v35: a biblioteca do injetor (libvmshader_inject.so) é compilada JUNTO com o app, pelo NDK/CMake.
    // Ela fica dentro do APK deste app (lib/arm64-v8a/libvmshader_inject.so) - continua precisando ser
    // EXTRAÍDA e patcheada no Roblox/Umesat com tools/patch_apk.py, porque um app não injeta código no
    // processo de outro sem esse passo (ver README.md).
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.1")
}
