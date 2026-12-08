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
    }
}

rootProject.name = "ozkey"

include(":app")
include(":core:model")
include(":core:datastore")
include(":core:database")
include(":core:design")
include(":data")
include(":keyboard:engine")
include(":keyboard:service")
