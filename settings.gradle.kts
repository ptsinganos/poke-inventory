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

rootProject.name = "PokeInventory"
include(
    ":app",
    ":domain",
    ":core:common",
    ":core:database",
    ":data:inventory",
    ":feature",
    ":testing"
)
