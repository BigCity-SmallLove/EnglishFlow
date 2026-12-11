pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        maven {
            name = "GoogleMavenCentralMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven {
            name = "GoogleMavenCentralMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
        }
    }
}

rootProject.name = "EnglishFlow"

include(":app")
include(":core:model")
include(":core:common")
include(":core:security")
include(":core:datastore")
include(":core:database")
include(":core:network")
include(":core:ui")
include(":core:testing")
include(":domain")
include(":data")
include(":feature:home")
include(":feature:movies")
include(":feature:reading")
include(":feature:listening")
include(":feature:vocabulary")
include(":feature:ai_tutor")
include(":feature:statistics")
include(":feature:settings")
