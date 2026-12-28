# Peach's Android host

The shared agent (`peach-agent`) and guard (`HostGuard`) behind Android's WebView, for issue #3. It is not the finished browser: which browser Peach builds on is open (ADR-0001, issue #4). Only `WebPage.kt` knows the engine.

**What it does:** you write what to do, and the agent works on a page you can watch. Touch the page and it is yours at once; "Let Peach go on" gives it back. Leave the app and the same page goes on working on a display that exists only in memory. Come back and it is in front of you again.

**What it cannot do yet,** and says so in `hello`: confirm a step with a fingerprint (so anything that needs that is refused), follow what you press while it is unsure, use tools that a site offers, sign in, or send forms.

**The model** has to run on this phone and answer like llama.cpp's server, at `http://127.0.0.1:8080/v1` unless you change it with the "Model" button. Without one, the app says that nothing answers.

## Build and test

Gradle 8.11.1, JDK 17 and Android platform 35. These are the versions of `peach-agent`, which this build includes.

```sh
gradle assembleDebug assembleDebugAndroidTest
adb install -r -t build/outputs/apk/debug/peach-mobile-host-debug.apk
adb install -r -t build/outputs/apk/androidTest/debug/peach-mobile-host-debug-androidTest.apk
adb shell am instrument -w org.peach.host.test/androidx.test.runner.AndroidJUnitRunner
```

The test needs a real phone, unlocked, with a recent WebView. It opens a small site inside the test, plays the model's part, and uses every control in the app. On Xiaomi phones someone has to tap Install.
