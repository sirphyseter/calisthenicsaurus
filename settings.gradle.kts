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
        // Maven Central limits downloads of Robolectric's large Android runtime jar per IP address.
        // Google's mirror of Maven Central serves the same file.
        maven("https://maven-central.storage-download.googleapis.com/maven2") {
            content { includeModule("org.robolectric", "android-all-instrumented") }
        }
        mavenCentral {
            content { excludeModule("org.robolectric", "android-all-instrumented") }
        }
    }
}
rootProject.name = "aloy-plan"
include(":rules", ":app")
