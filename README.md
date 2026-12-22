# AntennaPod for Android TV

This unofficial fork adds a TV interface to [AntennaPod 3.13.0](https://github.com/AntennaPod/AntennaPod/tree/3.13.0) on the `android-tv` branch. It uses the same local feeds, playback service and sync settings as the phone interface within this installation. The phone launcher still opens the standard interface on phones.

## Try it on a TV

AntennaPod TV requires Android 6 or later. On most Android TV and Google TV devices, you can install the APK directly without ADB.

1. Transfer the AntennaPod TV APK to your TV using a USB drive or a file transfer app. If you need an APK, [build one from source](#build-from-source).
2. Open the APK with a file manager on the TV. If prompted, enable **Install unknown apps** for that file manager. Select **Install**.
3. Open **AntennaPod TV** from **Apps**. You can start with an empty library or [copy your library from your phone](#copy-your-phone-library-optional) before adding podcasts.

### Listen to a podcast

1. Select **Add podcast** and type a show name or a full RSS address. Submit with the keyboard search action or move down to **Search** and press OK.
2. Open a result and press OK on **Subscribe**. Move right to browse episodes or left to return to **Subscribe** while previewing a show.
3. Press OK on an episode to open it. You can read the notes or save it before pressing **Play**. Browsing other episodes leaves the current stream alone. During playback use Left and Right to choose rewind, play/pause or fast-forward, then press OK.
4. Press Back to browse while listening. **Now playing** reopens the player. Back from a search result returns to search, then Back returns to subscriptions.
5. To unsubscribe, open a show, press Left from its episode list and select **Unsubscribe**. Select **Unsubscribe** again to confirm. Saved episodes stay in Favorites.

### Copy your phone library (optional)

**Importing replaces the library on your TV**, so do this before adding subscriptions or saving episodes there.

1. In AntennaPod on your phone, go to **Settings → Backup & restore → Database export**.
2. Transfer the exported database file to your TV.
3. In AntennaPod TV, go to **Settings → Backup & restore → Database import** and select the file.

This copies your library once. Downloaded audio and video stay on your phone. Later changes won’t sync automatically.

### Episode information, speed and favorites

From Play/Pause, press Down to reach **Speed**. During video playback press Up to reach the same row and Down to return to video controls.

- Move left from Speed and select **Info** to read the episode description. Scroll with Up or Down. Back closes the notes.
- Select **Speed** to choose 1×, 1.25×, 1.5×, 1.75× or 2×. Back cancels. The rate becomes the default for other episodes. Per-podcast speed settings take precedence when opening an episode.
- Move right from Speed and select **Save**. Select **Saved** to remove the star. Saving works before and during playback and leaves the queue unchanged.
- Select **Favorites** on the subscriptions screen for saved episodes from all shows, newest publication first. Press OK to open one.

### Storage on TV

Streaming uses an in-memory buffer. The app clears the old streaming cache on startup and disables automatic episode downloads on TV. Subscriptions, episode descriptions, favorites, playback progress and artwork can still take up local space. The update leaves existing downloaded episodes alone.

Settings, including sync and import/export, still use the upstream interface. Some advanced screens may require a keyboard or pointer. The debug build is intended for testing.

## Build from source

Use JDK 21, Android SDK Platform 36 and Build Tools 36.0.0. From the repository root, run the following command.

```sh
./gradlew :app:assembleDebug
```

The APK is at `app/build/outputs/apk/free/debug/app-free-debug.apk`. [Transfer it to your TV](#try-it-on-a-tv) or, if you use ADB, install and launch it with these commands.

```sh
adb install -r app/build/outputs/apk/free/debug/app-free-debug.apk
adb shell am start -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -p de.danoeh.antennapod.tv.debug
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

