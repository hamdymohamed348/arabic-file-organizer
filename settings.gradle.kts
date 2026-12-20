pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Tesseract4Android is published on JitPack only (also mirrored in the
        // local offline repository injected by the build environment).
        maven { url = uri("https://jitpack.io") }
    }
}
rootProject.name = "FileOrganizerV2"
include(":app")
