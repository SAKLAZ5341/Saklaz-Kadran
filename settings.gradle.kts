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
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Kadran doğrulayıcısının bir bağımlılığı yalnızca JitPack'te
        maven("https://jitpack.io") { content { includeGroup("com.github.xgouchet") } }
    }
}

rootProject.name = "Saklaz-Kadran"
include(":core", ":tools", ":mobile", ":wear")
