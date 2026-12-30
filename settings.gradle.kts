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
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
            content {
                excludeGroup("com.github.maxrave-dev")
                excludeGroup("com.github.maxrave-dev.PipePipeExtractor")
                excludeGroup("com.github.TeamNewPipe")
                excludeGroup("com.github.BravePipeExtractor")
            }
        }
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven {
            url = uri("https://jitpack.io")
            content {
                includeGroup("com.github.maxrave-dev")
                includeGroup("com.github.maxrave-dev.PipePipeExtractor")
                includeGroup("com.github.TeamNewPipe")
                includeGroup("com.github.BravePipeExtractor")
                includeGroupByRegex("com\\.github\\.maxrave-dev\\..*")
            }
        }
        maven {
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
            content {
                excludeGroup("com.github.maxrave-dev")
                excludeGroup("com.github.maxrave-dev.PipePipeExtractor")
                excludeGroup("com.github.TeamNewPipe")
                excludeGroup("com.github.BravePipeExtractor")
                excludeGroupByRegex("com\\.github\\.maxrave-dev\\..*")
            }
        }
        maven {
            url = uri("https://raw.githubusercontent.com/bravepipeproject/maven-repo/master/repository")
        }
    }
}

rootProject.name = "My Karaoke"
include(":simpmusic")
include(":app")
