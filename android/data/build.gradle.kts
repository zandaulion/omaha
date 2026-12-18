plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

val standalone = providers.gradleProperty("standalone").map(String::toBoolean).orElse(false).get()

android {
    namespace = "com.zandaulion.omaha.data"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    // Kotlin 2.5 makes kotlin.sourceSets an error under AGP's built-in Kotlin; AGP owns them.
    sourceSets.getByName("main").kotlin.srcDir(
        if (standalone) "src/standalone/kotlin" else "src/cloud/kotlin"
    )
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    sourceSets {
        getByName("androidTest") {
            // The engine, read out of assets exactly as the app will read it.
            assets.srcDir("../engine-android/build/generated/coreAssets")
            // The PWA-produced backup, taken live from core/ rather than
            // copied here — a copy is a fixture that can quietly go stale.
            assets.srcDir("../../core/__fixtures__")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":engine-android"))

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // JsonElement only — no @Serializable classes, so no compiler plugin. The
    // interchange shape is defined by core/backup.js, not by a Kotlin type,
    // and mirroring it as data classes would be a second definition of it.
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    // These SDKs and their implementations are absent from the standalone APK.
    if (!standalone) {
        implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
        implementation("com.google.firebase:firebase-auth")
        implementation("com.google.firebase:firebase-functions")
        implementation("androidx.credentials:credentials:1.6.0")
        implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
        implementation("com.google.android.libraries.identity.googleid:googleid:1.2.1")
        implementation("com.android.billingclient:billing-ktx:9.2.1")
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")
    }

    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.room:room-testing:2.8.5")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    androidTestImplementation(kotlin("test"))

    // JVM unit tests. DcfParityTest needs no device: it compares Kotlin
    // arithmetic against vectors recorded from the JS module.
    testImplementation(kotlin("test"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
}

// The engine bundle has to exist before the instrumented tests can read it.
tasks.matching { it.name.contains("AndroidTest") }.configureEach {
    dependsOn(":engine-android:stageCoreAssets")
}
