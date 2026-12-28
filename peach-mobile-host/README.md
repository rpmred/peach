# Peach's Android host

The shared agent (`peach-agent`) and guard (`HostGuard`) behind Android's WebView, for issue #3. It is not the finished browser: which browser Peach builds on is open (ADR-0001, issue #4). Only `WebPage.kt` knows the engine.

**What it does:** you write what to do, and the agent works on a page you can watch. Touch the page and it is yours at once; "Let Peach go on" gives it back. Leave the app and the same page goes on working on a display that exists only in memory. Come back and it is in front of you again.

**What it cannot do yet,** and says so in `hello`: confirm a step with a fingerprint (so anything that needs that is refused), follow what you press while it is unsure, use tools that a site offers, sign in, or send forms.

**The model** runs on this phone. The "Model" button takes either of two things:

* The path of a `.litertlm` file. The app runs it on the graphics chip with Google's LiteRT-LM, so nothing else is needed. It holds about 3 GB of memory while a job runs, and gives it back afterwards.
* The address of a program on this phone that answers like llama.cpp's server. This is what a new installation has, at `http://127.0.0.1:8080/v1`.

Without a model the app says so.

## Build and test

Gradle 8.11.1, JDK 17 and Android platform 35. These are the versions of `peach-agent`, which this build includes.

```sh
gradle assembleDebug assembleDebugAndroidTest
adb install -r -t build/outputs/apk/debug/peach-mobile-host-debug.apk
adb install -r -t build/outputs/apk/androidTest/debug/peach-mobile-host-debug-androidTest.apk
adb shell am instrument -w org.peach.host.test/androidx.test.runner.AndroidJUnitRunner
```

The test needs a real phone, unlocked, with a recent WebView. It opens a small site inside the test, plays the model's part, and uses every control in the app. One more test lets the app do a job with its own model. It needs a model at `/data/local/tmp/peach/model.litertlm` and is skipped without one. On Xiaomi phones someone has to tap Install.

## A long job with the phone locked

A phone ends an app that uses much of the processor with the screen off, so a job has to be tried that way. This needs a job of more than the usual 15 steps. Write a higher number to `steps` in the app's settings, then start the job by hand and lock the phone:

```sh
adb shell "run-as org.peach.host sh -c 'mkdir -p shared_prefs; cat > shared_prefs/peach.xml'" < peach.xml
```

This works for the debug build only. The instrumented test does not show it, because Android treats an app under test differently.
