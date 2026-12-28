pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}

rootProject.name = "peach-android-consumer"
include(":peach-agent")
project(":peach-agent").projectDir = file("../..")
