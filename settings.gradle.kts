rootProject.name = "SwipeGap"
include(":core:analytics")
if (providers.gradleProperty("websiteOnly").orNull != "true") {
    include(":app", ":hidden_api", ":selector", ":core:policy", ":core:designsystem")
}

apply(from = "gradle/security-dependency-policy.settings.gradle.kts")

pluginManagement {
    repositories {
        mavenLocal()
        mavenCentral()
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        maven("https://jitpack.io")
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenLocal()
        mavenCentral()
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        maven("https://jitpack.io")
    }
}

/*
 * CI stores task outputs separately from setup-gradle's immutable dependency
 * snapshot. Gradle still validates every task's complete build-cache key.
 * No configuration-cache data, signing credentials or APK promotion is added.
 */
providers.environmentVariable("SWIPEGAP_CI_TASK_CACHE_DIR").orNull?.let { cacheDirectory ->
    buildCache {
        local {
            directory = java.io.File(cacheDirectory)
        }
    }
}
