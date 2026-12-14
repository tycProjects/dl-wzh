pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://verve.jfrog.io/artifactory/verve-gradle-release/") }
    }
}
rootProject.name = "UNIVERSAL"
include(":app")
