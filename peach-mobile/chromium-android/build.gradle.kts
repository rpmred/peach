// Modern Android Chromium thin-bridge module (Kotlin 2.5.0 / AGP 8.9+).
// Hosts only OS bridges: BiometricGate, AgentForegroundService, LiteRtLmAdapter,
// and Android Glic BottomSheet wiring. Never hosts android.webkit.WebView.
plugins {
    id("com.android.library") version "8.9.1"
    kotlin("android") version "2.5.0"
}

android {
    namespace = "org.peach.chromium"
    compileSdk = 36

    defaultConfig {
        minSdk = 29
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
