<p align="center">
  <img src="resources/icon.png" width="128" alt="Lowkey Social icon">
</p>

# Lowkey Social

**Hush the feed. Keep the friends.**

[![Build](https://github.com/jR1P621/LowkeySocial/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/jR1P621/LowkeySocial/actions/workflows/build.yml)
[![Latest release](https://img.shields.io/github/v/release/jR1P621/LowkeySocial)](https://github.com/jR1P621/LowkeySocial/releases/latest)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a-Coffee-FFDD00?logo=buymeacoffee&logoColor=black)](https://www.buymeacoffee.com/lowkeycodes)

Lowkey Social is an unofficial Android app for a calmer Facebook experience. It shows Facebook in its own window, hides the distracting parts of the feed, and keeps the places you actually use one tap away.

Lowkey Social is not affiliated with or endorsed by Meta or Facebook. A Facebook account and an internet connection are required.

## Features

**A quieter feed**

- Hide Stories, suggested posts, Reels, and ads, each with its own switch
- People-you-may-know suggestions and friend request prompts are always hidden

**Navigation your way**

- Pick up to five links for the menu bar and drag them into order: Notifications, Marketplace, Groups, Events, Friends, Reels, or Pages
- Press Back on the home feed to refresh it, and again to exit

**Make it yours**

- System, Light, Dark, and AMOLED black display modes
- Twelve app icons, from quiet to loud

**Everyday basics**

- Links outside Facebook open in your default browser
- Upload photos and videos, and watch videos fullscreen
- Keep your place when you rotate your device or reopen the app

## App icons

<p align="center">
  <img src="resources/icons.png" width="720" alt="The twelve app icons">
</p>

Midnight (default), Paper, Hairline, Sage Fog, Just a Dot, Dusk Ember, Synthwave, Pop Art, Aurora, Woodblock Waves, 8-Bit, and Tropical Riot. Change yours under **Settings > Display > Icon**.

## Install

Lowkey Social supports Android 7.0 (API 24) and newer.

### Obtainium (recommended)

[Obtainium](https://github.com/ImranR98/Obtainium) installs apps straight from their GitHub releases and tells you when there's an update.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/jR1P621/LowkeySocial">
  <img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="60" alt="Get it on Obtainium">
</a>

1. Install [Obtainium](https://github.com/ImranR98/Obtainium/releases/latest) on your Android device.
2. Tap the badge above on that device. Or, in Obtainium, open **Add App** and paste `https://github.com/jR1P621/LowkeySocial`.
3. Tap **Add**, then **Install**. If Android asks, allow Obtainium to install apps.

### Direct download

Download the latest APK from [GitHub Releases](https://github.com/jR1P621/LowkeySocial/releases/latest) and open it on your device. Android may ask you to allow installation from your browser or file manager.

### Verify your download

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

The debug APK is written to `app/build/outputs/apk/debug/`.

To build a signed release APK, configure a signing keystore and set these environment variables before running `gradle assembleRelease`:

- `ANDROID_KEYSTORE_PATH`: path to the keystore file
- `ANDROID_KEYSTORE_PASSWORD`: the keystore password
- `ANDROID_KEY_ALIAS`: the signing key alias
- `ANDROID_KEY_PASSWORD`: the signing key password

Keep the keystore and credentials private, and do not commit them to source control.

### Running from Android Studio

If you change the app icon on a test device, Android Studio may fail to launch the app. In **Run > Edit Configurations**, set **Launch** to **Specified Activity** and choose `app.lowkeycodes.lowkey.social.MainActivity`.

## Troubleshooting

- **The home screen shortcut disappeared after changing the icon.** Some launchers remove it. Add it again from the app drawer.
- **The app closed when I changed the icon.** Android may do this. Open it again.
- **The first splash screen still shows the default icon.** Android 12 and 12L don't let apps change it.
- **Themed icons look the same for every choice.** With Android's themed icons on, all choices use the same one-color mark.

## Support the project

If Lowkey Social is useful to you, you can [Buy Me a Coffee](https://www.buymeacoffee.com/lowkeycodes). Bug reports and ideas are welcome in [GitHub Issues](https://github.com/jR1P621/LowkeySocial/issues).

## License and attributions

Lowkey Social is licensed under the [GNU General Public License v3.0](LICENSE). It includes:

| Component | License |
|---|---|
| [Fluent UI System Icons](https://github.com/microsoft/fluentui-system-icons) by Microsoft | [MIT](app/src/main/assets/licenses/fluent-ui-system-icons.txt) |
| [Nunito](https://github.com/googlefonts/nunito) font | [SIL Open Font License 1.1](app/src/main/assets/licenses/nunito-font.txt) |
| [AndroidX WebKit](https://developer.android.com/jetpack/androidx/releases/webkit) | [Apache 2.0](app/src/main/assets/licenses/androidx-webkit.txt) |
| [Kotlin Standard Library](https://github.com/JetBrains/kotlin) | [Apache 2.0](app/src/main/assets/licenses/kotlin-standard-library.txt) |
| [Simple Icons](https://simpleicons.org/) GitHub and Buy Me a Coffee logos | CC0 1.0 |
