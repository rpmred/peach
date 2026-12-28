plugins {
    id("com.android.application") version "8.7.3"
    kotlin("android") version "2.1.20"
}

repositories { google(); mavenCentral() }

android {
    namespace = "peach.smoke"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
}

dependencies { implementation(project(":peach-agent")) }
