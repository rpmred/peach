// One engine of the desktop test bed: Chromium Embedded Framework through its Java binding.
// See ../README.md for what every engine is asked to do.
import java.time.Duration

plugins {
    kotlin("jvm") version "2.1.20"
}

repositories { mavenCentral() }

dependencies {
    // Downloads the CEF build for this machine the first time the test runs.
    implementation("me.friwi:jcefmaven:152.0.6")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.10.1")
}

kotlin { jvmToolchain(17) }

tasks.test {
    useJUnitPlatform()
    timeout.set(Duration.ofMinutes(8))
    inputs.file("../../../src/peach/extension/page.js")
    jvmArgs("--add-exports=java.desktop/sun.awt=ALL-UNNAMED", "--add-exports=java.desktop/sun.lwawt=ALL-UNNAMED",
        "--add-exports=java.desktop/sun.lwawt.macosx=ALL-UNNAMED")
    testLogging {
        events("passed", "failed")
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
