pluginManagement {
    repositories {
        google()         // 🔹 Needed for AndroidX, Firebase, ML Kit, Play Services
        mavenCentral()   // 🔹 Needed for Coil & other libraries
        gradlePluginPortal() // 🔹 For Gradle plugins
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "MobileTrafficViolationApp"
include(":app")
