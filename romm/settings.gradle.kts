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
rootProject.name = "nethersx2-romm"

include(":emulator-api", ":loader", ":part")

// The part of the RomM integration that emulator apps share.
include(":romm-kit")
project(":romm-kit").projectDir = file("RomM-On-Demand/android/kit")
