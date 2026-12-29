<p><img src="assets/readme-header.svg" width="100%" alt="Unbound Core · Android 12+ · Beta" /></p>

**Unbound Core is a replacement home screen for Android.** It brings Trebuchet, the launcher that comes with LineageOS, to your phone without requiring you to install LineageOS.

Once you set Core as your home app, pressing Home takes you to a screen you can arrange with shortcuts, folders and widgets. Swipe up to search all your apps. Long-press an empty spot to lock the layout, change app suggestions or hide apps.

<p align="center">
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/latest"><img src="assets/get-unbound.svg" width="46%" alt="Download Unbound" /></a>
  &nbsp;
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1"><img src="assets/get-core.svg" width="46%" alt="Download Unbound Core" /></a>
</p>

## Choosing an edition

[**Unbound**](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2) lets you change the grid, apply icon packs and assign actions to swipes and double-taps. You can back up your layout locally and restore it later.

[**Unbound Core**](https://github.com/thsnek/Unbound-Launcher/tree/core) keeps Trebuchet’s original layout and settings, including **Hidden &amp; Protected apps**. If you miss the home screen you had on LineageOS, start here.

Both editions can stay installed alongside your current launcher. To switch back, search for **Home app** in Android’s settings and select your previous launcher.

## Install Unbound Core

1. Open [Unbound Core 0.1.1](https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1) and download `Unbound-Core-0.1.1-2.apk` under **Assets**.
2. Install the APK and open **Unbound Core**.
3. Tap **Set as default launcher** and choose **Unbound Core**.

You don’t need root or an account. Unbound Core has no ads, analytics or tracking.

For updates, go to **Home settings → About → Check for updates**. Each edition checks its own releases and verifies the APK’s SHA-256 checksum and signing certificate before installation.

[Changelog](CHANGELOG.md) · [Report a bug](https://github.com/thsnek/Unbound-Launcher/issues/new/choose)

<details>
<summary>Build Unbound Core from source</summary>

Core is based on LineageOS 22.2 Trebuchet (`893f247c`). The package name is `app.unbound.core`.

To run the tests and build a debug APK, use

```bash
./gradlew testDebugUnitTest assembleDebug
```

For signed release builds, set `UNBOUND_CORE_KEYSTORE`, `UNBOUND_CORE_STORE_PASSWORD`, `UNBOUND_CORE_KEY_ALIAS`, and `UNBOUND_CORE_KEY_PASSWORD`, then run

```bash
./gradlew assembleRelease
```

</details>

## License and credits

- Licensed under the [Apache License 2.0](LICENSE).
- Built on Trebuchet from [LineageOS 22.2](https://lineageos.org/) (`lineage-22.2`) and Launcher3 / IconLoaderLib / SystemUI from the [Android Open Source Project](https://source.android.com/).
