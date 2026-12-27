// Top-level build file. Individual module config lives in app/build.gradle.kts.
plugins {
    // kadb-android (a transitive dependency of the Kadb ADB client) declares in its
    // AAR metadata that it requires compileSdk 37 or later. AGP 8.6.1's maximum
    // recommended compileSdk is 35, so it must move up to a 9.x release — AGP 9.5
    // is the one whose own compatibility table lists API level 37 support, and it
    // in turn requires Gradle 9.6.0 (see the "Set up Gradle" step in the CI workflow).
    id("com.android.application") version "9.5.3" apply false
    // The Compose compiler Gradle plugin (org.jetbrains.kotlin.plugin.compose) was
    // introduced in Kotlin 2.0 — it does not exist for 1.9.x, where the Compose
    // compiler was instead configured via composeOptions.kotlinCompilerExtensionVersion.
    // Both Kotlin plugins must stay on the same version as each other.
    id("org.jetbrains.kotlin.android") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
}

tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory)
}
