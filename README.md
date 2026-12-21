# AntennaPod for Android TV

This unofficial fork adds a TV interface to [AntennaPod 3.13.0](https://github.com/AntennaPod/AntennaPod/tree/3.13.0) on the `android-tv` branch. It uses the same local feeds, playback service and sync settings as the phone interface within this installation. The phone launcher still opens the standard interface on phones.

## Try it on a TV

The test build uses the free flavour and the application ID `de.danoeh.antennapod.debug`. It can coexist with the official release and starts with a separate library. A debug build signed by a different key cannot update it in place. Export your data before switching builds. The app is not published on Google Play.

1. Sideload the APK on an Android TV or Google TV device running Android 6 or later. With an authorised ADB connection, run `adb install -r AntennaPod-TV-3.13.0-debug.apk`.
2. Open the AntennaPod tile in Apps. Select **Add podcast** and type a show name or a full RSS address. Submit with the keyboard search action or move down to **Search** and press OK.
3. Open a result and press OK on **Subscribe**. Move right to browse episodes or left to return to **Subscribe** while previewing a show.
4. Press OK on an episode to play it. On the audio player, use Left and Right to select rewind, play/pause or fast-forward, then press OK. The skip intervals follow your playback preferences.
5. Press Back to browse while listening. **Now playing** reopens the player. Back from a search result returns to search, then Back returns to subscriptions.

Settings, including sync and import/export, still use the upstream interface. Some advanced screens may require a keyboard or pointer. A phone and TV do not share data automatically. The debug build is intended for testing.

## Build from source

Use JDK 21, Android SDK Platform 36 and Build Tools 36.0.0. From the repository root run the following commands.

```sh
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/free/debug/app-free-debug.apk
adb shell am start -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -p de.danoeh.antennapod.debug
```

The last command can also be used on a landscape emulator to open the TV interface. The TV navigation tests use an embedded HTTP server and clear the debug app’s library and preferences. Run them only on a disposable emulator.

```sh
./gradlew :app:connectedFreeDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=de.test.antennapod.ui.TvNavigationTest
```

## Upstream AntennaPod

[![GitHub check runs](https://img.shields.io/github/actions/workflow/status/AntennaPod/AntennaPod/checks.yml?branch=develop)](https://github.com/AntennaPod/AntennaPod/actions/workflows/checks.yml?query=branch%3Adevelop)
[![License: GPL v3](https://img.shields.io/github/license/AntennaPod/AntennaPod)](https://www.gnu.org/licenses/gpl-3.0)
[![GitHub Release](https://img.shields.io/github/v/release/AntennaPod/AntennaPod)](https://github.com/AntennaPod/AntennaPod/releases)
[![https://img.shields.io/github/commits-since/AntennaPod/AntennaPod/latest/develop](https://img.shields.io/github/commits-since/AntennaPod/AntennaPod/latest/develop)](https://github.com/AntennaPod/AntennaPod/commits/develop/)
[![Translations on Weblate](https://hosted.weblate.org/widget/antennapod/app/svg-badge.svg?native=1)](https://hosted.weblate.org/engage/antennapod/)
[![Good first issue](https://img.shields.io/github/issues-search?query=repo%3AAntennaPod%2FAntennaPod%20is%3Aopen%20is%3Aissue%20label%3A%22Good%20first%20issue%22&label=Good%20first%20issue&labelColor=grey&color=%235F1984)](https://github.com/AntennaPod/AntennaPod/labels/Good%20first%20issue)

[The official repository](https://github.com/AntennaPod/AntennaPod) hosts AntennaPod, the easy-to-use, flexible and open-source podcast manager for Android.

[<img src="https://play.google.com/intl/en_us/badges/images/generic/en_badge_web_generic.png"
      alt="Get it on Google Play"
      height="70">](https://play.google.com/store/apps/details?id=de.danoeh.antennapod)
[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png"
      alt="Get it on F-Droid"
      height="70">](https://f-droid.org/app/de.danoeh.antennapod)

<img src="https://raw.githubusercontent.com/AntennaPod/StoreMetadata/main/listings/en-US/graphics/phone-screenshots/00.png" alt="Screenshot 0" height="200"> <img src="https://raw.githubusercontent.com/AntennaPod/StoreMetadata/main/listings/en-US/graphics/phone-screenshots/01.png" alt="Screenshot 1" height="200"> <img src="https://raw.githubusercontent.com/AntennaPod/StoreMetadata/main/listings/en-US/graphics/phone-screenshots/02.png" alt="Screenshot 2" height="200"> <img src="https://raw.githubusercontent.com/AntennaPod/StoreMetadata/main/listings/en-US/graphics/phone-screenshots/03.png" alt="Screenshot 3" height="200"> <img src="https://raw.githubusercontent.com/AntennaPod/StoreMetadata/main/listings/en-US/graphics/phone-screenshots/04.png" alt="Screenshot 4" height="200"> <img src="https://raw.githubusercontent.com/AntennaPod/StoreMetadata/main/listings/en-US/graphics/phone-screenshots/05.png" alt="Screenshot 5" height="200">


## Feedback
You can use the [AntennaPod Forum](https://forum.antennapod.org/) for discussions about the app or just podcasting in general.

Bug reports and feature requests can be submitted [here](https://github.com/AntennaPod/AntennaPod/issues) (please read the [instructions](https://github.com/AntennaPod/AntennaPod/blob/develop/CONTRIBUTING.md) on how to report a bug and how to submit a feature request first!).

We also hold regular community calls to discuss anything AntennaPod-related. [Come join the next call](https://forum.antennapod.org/t/monthly-community-call/1869)!

## Help to test AntennaPod
AntennaPod has many users and we don't want them to run into trouble when we add a new feature. It's important that we have a significant group test our app, so that we know all possible combinations of phones, Android versions and use cases work as expected. Check out our wiki on how to join our [Beta testing program](https://antennapod.org/documentation/general/beta)! If a bug is reported during the beta period, chances are high that it will be fixed before the upcoming stable version. If it is reported later, fixing might take another full beta cycle. So definitely let us know if something is not right.

## License

AntennaPod is licensed under the GNU General Public License (GPL-3.0). You can find the license text in the [LICENSE](https://github.com/AntennaPod/AntennaPod/blob/develop/LICENSE) file.

## Translating AntennaPod

If you want to translate AntennaPod into another language, you can visit our [Weblate page](https://hosted.weblate.org/projects/antennapod/).


## Building AntennaPod

You can build AntennaPod just like any other Android project. Refer to the [instructions](https://github.com/AntennaPod/AntennaPod/blob/develop/CONTRIBUTING.md) for more details.

