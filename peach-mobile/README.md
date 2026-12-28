# peach-mobile

A browser for Android phones, on GeckoView, the engine inside Firefox for Android. It opens web addresses, follows links and goes back. There is no agent in it yet.

Not there yet: searching from the address bar, several tabs, page dialogs, file uploads and downloads, camera and location requests, and passkeys.

It needs Gradle 9.5, Android platform 37.2 and a real arm64 phone:

```sh
gradle -p peach-mobile testDebugUnitTest assembleDebug
gradle -p peach-mobile connectedDebugAndroidTest   # with a phone connected
```
