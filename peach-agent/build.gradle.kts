import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("multiplatform") version "2.1.20"
    kotlin("plugin.serialization") version "2.1.20"
}

group = "org.peach"

repositories { mavenCentral() }

kotlin {
    // Plain JVM bytecode for Android hosts. No SDK, Activity or UI dependency.
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    listOf(macosArm64(), macosX64()).forEach {
        it.binaries.framework { baseName = "PeachAgent" }
    }
    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
        }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}

tasks.named<Test>("jvmTest") {
    inputs.file("../peach-code/examples.json")
}
