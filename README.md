# Lowkey Social

[![Build](https://github.com/jR1P621/LowkeySocial/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/jR1P621/LowkeySocial/actions/workflows/build.yml)
[![Latest release](https://img.shields.io/github/v/release/jR1P621/LowkeySocial)](https://github.com/jR1P621/LowkeySocial/releases/latest)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a-Coffee-FFDD00?logo=buymeacoffee&logoColor=black)](https://www.buymeacoffee.com/lowkeycodes)

Lowkey Social is an unofficial Android app for a calmer Facebook browsing experience. It puts Facebook in an app window and lets you hide distracting parts of the feed while keeping common destinations close at hand.

Lowkey Social is not affiliated with or endorsed by Meta or Facebook. A Facebook account and an internet connection are required.

## Get Lowkey Social

Download the latest APK from [GitHub Releases](https://github.com/jR1P621/LowkeySocial/releases/latest), install it on your Android device, and open Lowkey Social. Android may ask you to allow installation from your browser or file manager.

Lowkey Social supports Android 7.0 (API 24) and newer.

## Verification

- Android package name: `app.lowkeycodes.lowkey.social`
- SHA-256 fingerprint of the release signing certificate:

  ```text
  12:E0:C6:16:08:E3:8A:94:3F:50:EE:0B:2C:C0:92:BC:3B:DA:67:A9:ED:24:21:D2:4A:75:BB:AA:79:C9:22:E8
  ```

To check a downloaded APK with the Android SDK Build Tools, run:

```shell
apkanalyzer manifest application-id LowkeySocial.apk
apksigner verify --print-certs LowkeySocial.apk
```

Confirm the package name and signer certificate SHA-256 digest match the values above. The digest may be displayed without colons.

## Features

- Hide suggested posts, Reels, ads, people-you-may-know suggestions, and friend requests
- Choose, reorder, and customize the links in the navigation bar
- Open links outside Facebook in your default browser
- Upload photos and videos, and watch videos fullscreen
- Keep your place when rotating your device or reopening the app

Open the settings icon in the navigation bar to manage feed filters and navigation links, view app information, or browse open-source licenses.

## Support the project

If Lowkey Social is useful to you, you can [Buy Me a Coffee](https://www.buymeacoffee.com/lowkeycodes).

## Attributions

- [Fluent UI System Icons](https://github.com/microsoft/fluentui-system-icons) by Microsoft, MIT License. License text is included in [`app/src/main/assets/licenses/fluent-ui-system-icons.txt`](app/src/main/assets/licenses/fluent-ui-system-icons.txt).
- [Simple Icons](https://simpleicons.org/) Buy Me a Coffee and GitHub logos, CC0 1.0.
- [Kotlin Standard Library](https://github.com/JetBrains/kotlin), Apache License 2.0. License text is included in [`app/src/main/assets/licenses/kotlin-standard-library.txt`](app/src/main/assets/licenses/kotlin-standard-library.txt).

The Lowkey Social app is licensed under the [GNU General Public License v3.0](LICENSE).

## Build from source

### Requirements

- Android Studio or Android SDK
- JDK 17 or newer to run the Gradle build (the app is compiled for Java 17)
- Android SDK Platform 37
- Gradle 9.9.4

Open the project in Android Studio and sync Gradle, or from the repository root run:

```shell
gradle assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. To run the available unit tests, use:

```shell
gradle testDebugUnitTest
```

To build a signed release APK, configure a signing keystore and set these environment variables before running `gradle assembleRelease`:

- `ANDROID_KEYSTORE_PATH`: path to the keystore file
- `ANDROID_KEYSTORE_PASSWORD`: the keystore password
- `ANDROID_KEY_ALIAS`: the signing key alias
- `ANDROID_KEY_PASSWORD`: the signing key password

Keep the keystore and credentials private, and do not commit them to source control.
