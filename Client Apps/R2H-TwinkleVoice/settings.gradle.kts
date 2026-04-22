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

rootProject.name = "R2H-TwinkleVoice"

include(":app")

// Pull engine-api directly from the engine monorepo so we always build against
// the same source as the engine service. No AAR publishing step required.
include(":engine-api")
project(":engine-api").projectDir = File("../../engine-api")
