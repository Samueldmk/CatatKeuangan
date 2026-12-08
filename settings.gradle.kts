pluginManagement {
    repositories {
        google()
        // Mirror Maven Central milik Google (lebih stabil), lalu Maven Central asli
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Mirror Maven Central milik Google (lebih stabil), lalu Maven Central asli
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
rootProject.name = "CatatKeuangan"
include(":app")
