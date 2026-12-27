// Top-level build file. Individual module config lives in app/build.gradle.kts.
plugins {
    id("com.android.application") version "8.6.1" apply false
    // The Compose compiler Gradle plugin (org.jetbrains.kotlin.plugin.compose) was
    // introduced in Kotlin 2.0 — it does not exist for 1.9.x, where the Compose
    // compiler was instead configured via composeOptions.kotlinCompilerExtensionVersion.
    // Both Kotlin plugins must stay on the same version as each other.
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}

tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory)
}
