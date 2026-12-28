// Google's library for running a model is newer than this Android plugin, whose own converter cannot read it.
buildscript {
    repositories { google(); mavenCentral() }
    dependencies { classpath("com.android.tools:r8:9.6.3") }
}

// The versions that peach-agent is built with: a build that includes another shares its Gradle and Kotlin.
plugins {
    id("com.android.application") version "8.7.3"
    kotlin("android") version "2.1.20"
}

repositories { google(); mavenCentral() }

// The script that reads a page is the one the Chrome host uses. It is copied, never changed.
val sharedScript = tasks.register<Copy>("sharedScript") {
    from("../src/peach/extension/page.js")
    into(layout.buildDirectory.dir("shared/assets"))
}

android {
    namespace = "peach.host"
    compileSdk = 35
    defaultConfig {
        applicationId = "org.peach.host"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("shared/assets"))
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // The same library was made with Kotlin 2.4. Its calls are plain enough for 2.1 to read.
    kotlinOptions { jvmTarget = "17"; freeCompilerArgs += "-Xskip-metadata-version-check" }
}

tasks.named("preBuild") { dependsOn(sharedScript) }

dependencies {
    implementation("org.peach:peach-agent")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.webkit:webkit:1.18.0")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
