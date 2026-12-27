# Android Auto

**Status (2026-12-27): turned off in the store build.** Google rejected 1.7.10 (27) on 2026-12-26 with "No auto function": the app declared Android Auto but did not show in the Auto launcher. 1.7.11 (28) removes the `com.google.android.gms.car.application` meta-data and `res/xml/automotive_app_desc.xml`, as Google's notice allows. The browse tree below stays in the code; phones, earbuds and Assistant still use it.

To turn Auto back on, restore both, and add `<action android:name="android.media.browse.MediaBrowserService" />` to the `ElsewherePlaybackService` intent filter: Android Auto finds media apps by that action, and the filter only lists the Media3 actions. Then pass the Desktop Head Unit check below before submitting.

Elsewhere exposes a Media3 `MediaLibrarySession` for Android Auto. Its browse tree is built from the on-device kept list and cached station catalog, so it remains available without a network refresh. It contains **Kept**, **Live now** (the place-hour shortcuts), and **Sounds** (the sixteen genres with matching cached stations). No station starts until the driver selects it.

## Test with the Desktop Head Unit

1. In Android Studio > SDK Manager > SDK Tools, install **Android Auto Desktop Head Unit Emulator**.
2. On an Android 9+ phone, enable Android Auto developer mode (Android Auto settings > About > tap the version area ten times), install the debug app, and update Android Auto from Play Store.
3. Connect the phone to the development machine using a supported DHU connection. From `$ANDROID_SDK_ROOT/extras/google/auto`, run `./desktop-head-unit` (make it executable first on macOS/Linux).
4. Open Elsewhere in the DHU and check the three browse folders, station selection, play/pause and next/previous controls. Check both a populated cache and a fresh install with no cached stations. The Media Controller Test app can also inspect the media session.

The DHU is a development check. Before submission, test the applicable media scenarios and car quality criteria on Android Auto; use Internal App Sharing or an Internal test track for trusted-source vehicle testing.

## Google Play review before shipping

Declaring Android Auto support does not itself approve distribution. Opt the app into Android Auto distribution in Play Console, complete any requested car app details, then submit a release containing the Android Auto compatible artifact. Google reviews it against the Android Auto media app quality guidelines. Wait for the review decision before claiming car distribution is approved; Google sends the outcome to the Play developer account email. Review the current [distribution steps](https://developer.android.com/training/cars/distribute) and [car quality guidelines](https://developer.android.com/docs/quality-guidelines/car-app-quality) when preparing the release.
