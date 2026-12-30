import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.swiftexport.ExperimentalSwiftExportDsl

plugins {
    kotlin("multiplatform") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
}

group = "org.peach"

repositories { mavenCentral() }

kotlin {
    // Plain JVM bytecode for Android hosts. No SDK, Activity or UI dependency.
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    macosArm64()

    export {
        @OptIn(ExperimentalSwiftExportDsl::class)
        swift {
            moduleName = "PeachAgent"
            rootPackage = "peach.agent"
            swiftPackageIntegration {
                outputDirectory.set(layout.buildDirectory.dir("SwiftPackage"))
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
        }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}

tasks.named<Test>("jvmTest") {
    inputs.file("../peach-code/examples.json")
}
