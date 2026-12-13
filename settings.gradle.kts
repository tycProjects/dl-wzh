pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "HoangSub"

include(":core")

// Cho phép chạy unit test của :core trên máy không có Android SDK:
//   ./gradlew -PskipAndroid=true :core:test
if (providers.gradleProperty("skipAndroid").orNull != "true") {
    include(":app")
}
