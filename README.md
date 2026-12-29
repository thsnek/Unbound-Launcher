<p><img src="assets/readme-header.svg" width="100%" alt="Unbound Core · Android 12+ · Beta" /></p>

**Unbound Core** is a standalone port of Trebuchet, the default launcher in LineageOS 22.2. It runs on Android 12 and newer without root or a custom ROM.

Core keeps Trebuchet’s home screen, app drawer and settings intact. The main changes let it run outside LineageOS and receive updates directly from GitHub.

<p align="center">
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1"><img src="assets/get-core.svg" width="46%" alt="Download Unbound Core" /></a>
  &nbsp;
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/latest"><img src="assets/get-unbound.svg" width="46%" alt="Download Unbound" /></a>
</p>

<p align="center">
  <img src="assets/screenshots/welcome.png" width="30%" alt="Set Unbound Core as the default launcher" />
  &nbsp;
  <img src="assets/screenshots/home.jpg" width="30%" alt="Core home screen with a folder and five apps in the dock" />
  &nbsp;
  <img src="assets/screenshots/settings.jpg" width="30%" alt="Home settings for layout, notifications and hidden apps" />
</p>

## Unbound and Unbound Core

[**Unbound**](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2) adds icon packs, custom gestures and local backups for layouts and settings. Its redesigned Home settings include a search bar and separate controls for dock size, icon spacing and app drawer opacity.

[**Unbound Core**](https://github.com/thsnek/Unbound-Launcher/tree/core) follows Trebuchet’s original design. It keeps the compact settings list from LineageOS, including app suggestions, layout locking and **Hidden &amp; Protected apps**.

The two editions have separate package names and update independently, so you can install both on the same device.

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
