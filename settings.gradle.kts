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

rootProject.name = "UniversalRemoteGlobalControl"

include(":app")
include(":core:ir-engine")
include(":core:drivers")
include(":core:database")
include(":core:discovery")
include(":feature:smart-finder")
include(":feature:remote-ui")
