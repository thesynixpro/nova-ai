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

rootProject.name = "NOVA AI"

include(":app")
include(":core")
include(":network")
include(":database")
include(":providers")
include(":settings")
include(":workspace")
include(":agenttools")
include(":engine")
include(":chat")
include(":editor")
include(":ui")
