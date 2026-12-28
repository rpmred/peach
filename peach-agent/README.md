# peach-agent

The first portable piece is `peach.agent.PageContext`. It checks proposed heading actions against the latest [observation](../peach-code/README.md). It has no browser handle, model, network client, prompt loop or Codude dependency. The mobile app can use its own browser and decide whether to load the library at all.

## Integration

Use one instance per browser surface. Serialize calls on the host event loop. Pass only an observation the user has chosen to share. Invalidate it on withdrawal, navigation, tab change or cancellation. An invalid observation also revokes the previous one.

```kotlin
val context = PageContext()
if (context.observe(observationJson)) {
    when (context.checkHeading(observationId, headingRef)) {
        "ready" -> browser.requestScroll(observationId, headingRef)
        "stale" -> showReviewAgain()
        "unavailable" -> showReadOnly()
    }
}
```

The example's browser and UI callbacks belong to the app. A delayed proposal can become stale even after a ready decision. Recheck control, identity and permission at dispatch. Never bind a queued request to whichever tab happens to be visible.

* Android hosts can depend on this Gradle project. Its JVM variant uses Kotlin and kotlinx.serialization. See the [Android consumer](smoke/android/settings.gradle.kts) and its [build](smoke/android/build.gradle.kts). Use Gradle’s `includeBuild` to keep the library’s plugin versions separate, then add `implementation("org.peach:peach-agent")`. Gradle substitutes the local library and resolves its runtime dependencies.
* macOS hosts can import the native PeachAgent framework from Swift. See the [Swift consumer](smoke/Consumer.swift). Build Intel and Apple Silicon variants separately.
* iOS is a future target. Keep browser handles, platform UI and process management outside common Kotlin. An iOS integration still needs device and simulator builds and lifecycle checks.

Branch CI uses Gradle 8.11.1 and JDK 17. It runs JVM tests, assembles a consumer APK, runs native tests and the Swift consumer on Intel macOS, and cross-links an Apple Silicon framework. Source builds are separate from the desktop loader release.

## Where future work belongs

Conversation state, planning, tool selection, cancellation and result verification can live here as independent pieces. Choose a runtime when there is a concrete task to run. Model access and browser effects should be supplied by the host. Browsing must remain functional when an agent stops or fails.
