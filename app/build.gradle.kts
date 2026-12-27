plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.chilly.derootify"
    // kadb-android requires compileSdk 37+ (see root build.gradle.kts comment on the
    // AGP version bump this forced). targetSdk is bumped alongside it, since AGP/the
    // Play-adjacent tooling generally expects targetSdk to track compileSdk closely;
    // this does not change minSdk, so device compatibility (Quest 2 and up) is unaffected.
    //
    // Google now publishes API 37 as minor-versioned platforms (android-37.0, 37.1,
    // 37.2, ...), and compileSdk alone (a plain Int) only ever selects the .0 revision.
    // The Compose BOM's 1.13.1 artifacts declare in their own AAR metadata that they
    // require compileSdk 37.1 or later, so compileSdkMinor must be set explicitly too
    // (the CI workflow installs the matching "platforms;android-37.2" package).
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.chilly.derootify"
        // API 29 (Android 10) covers the oldest supported headset (Quest 2 / hollywood).
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // Release signing is intentionally NOT committed to the repo.
        // GitHub Actions decodes a base64-encoded keystore from a repository secret
        // (see .github/workflows/android-build.yml) and points to it here via env vars.
        // If those env vars are absent (e.g. a fork building without secrets configured),
        // the release build falls back to the debug keystore so the workflow still
        // produces an installable, functional (if unofficially-signed) APK.
        create("release") {
            val storeFilePath = System.getenv("CHILLY_RELEASE_KEYSTORE_PATH")
            if (storeFilePath != null) {
                storeFile = file(storeFilePath)
                storePassword = System.getenv("CHILLY_RELEASE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CHILLY_RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("CHILLY_RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (System.getenv("CHILLY_RELEASE_KEYSTORE_PATH") != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // The old android.kotlinOptions { jvmTarget = "17" } DSL is deprecated in this
    // Kotlin Gradle plugin version and now fails as a hard compiler error, not just a
    // warning, when used ("Please migrate to the compilerOptions DSL"). It's dropped
    // here rather than ported to kotlin.compilerOptions{}, since the Kotlin compiler's
    // JVM target already defaults to android.compileOptions.targetCompatibility (set
    // to 17 above), so no explicit jvmTarget setting is needed either way.

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.2")

    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.navigation:navigation-compose:2.8.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Kadb: a Kotlin ADB client (fork/continuation of mobile-dev-inc/Dadb) that implements
    // the wireless-debugging PAIR protocol (Kadb.pair(host, port, code)) and TLS connect,
    // so the app can pair and connect to adbd directly without a desktop adb binary.
    // https://github.com/flyfishxu/Kadb
    implementation("com.flyfishxu:kadb:2.1.5")
    implementation("org.conscrypt:conscrypt-android:2.5.2")
    // 1.8.1 (mid-2024) predates Kotlin 2.5.0's compiler by a long way. JetBrains'
    // own Kotlin 2.5.0 compatibility notes name 1.11.0 as the coroutines version
    // built against it; mismatched suspend/continuation bytecode between an old
    // coroutines runtime and a much newer Kotlin compiler is a very plausible cause
    // of MockK's coEvery call interception miscounting arguments (the
    // "Failed matching mocking signature" failures), independent of matcher style.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    implementation("com.google.code.gson:gson:2.11.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    // 1.13.12 fails at test runtime against Kotlin 2.5.0 with
    // "io.mockk.MockKException: Failed matching mocking signature" — its bytecode-level
    // matcher detection predates this Kotlin compiler's lambda codegen. 1.14.13 is
    // current and tested against newer Kotlin versions.
    testImplementation("io.mockk:mockk:1.14.13")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
