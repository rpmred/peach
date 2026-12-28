plugins {
    kotlin("multiplatform") version "2.1.20"
    kotlin("plugin.serialization") version "2.1.20"
}

group = "org.peach"

repositories { mavenCentral() }

kotlin {
    // Plain JVM bytecode for Android hosts. No SDK, Activity or UI dependency.
    jvm()
    // The same agent as JavaScript modules, for the desktop browser extension.
    js(IR) {
        browser()
        useEsModules()
        binaries.library()
    }
    listOf(macosArm64(), macosX64()).forEach {
        it.binaries.framework { baseName = "PeachAgent" }
    }
    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
        }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}

tasks.named<Test>("jvmTest") {
    inputs.file("../peach-code/examples.json")
    inputs.files("steps/own.json", "steps/format.examples.json")
}

// The desktop extension runs the agent as JavaScript. The files are built by this task wherever the
// extension is tested or packaged. They are not kept in the repository.
tasks.register<Copy>("extensionAgent") {
    from(tasks.named("jsBrowserProductionLibraryDistribution"))
    include("*.mjs")
    into("../src/peach/extension")
}
