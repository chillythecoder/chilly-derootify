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
        // Kadb (com.flyfishxu:kadb) depends transitively on
        // com.github.Flyfish233:spake2-java, a JitPack-hosted GitHub artifact
        // (the com.github.<user> group id is JitPack's convention) that is not
        // published to Maven Central or Google's repository.
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "ChillyDeRootify"
include(":app")
