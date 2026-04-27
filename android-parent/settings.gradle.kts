pluginManagement {
    repositories {
        maven { url = uri("https://mirrors.cloud.tencent.com/gradle/") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        maven { url = uri("https://mirrors.cloud.tencent.com/gradle/") }
        google()
        mavenCentral()
    }
}

rootProject.name = "SafeKidsParent"
include(":app")