<p><img src="assets/readme-header.svg" width="100%" alt="Unbound Core · Android 12+ · Beta" /></p>

Both editions bring Trebuchet, the LineageOS launcher, to Android 12 and newer. You can install them like any other app.

<p align="center">
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/latest"><img src="assets/get-unbound.svg" width="46%" alt="Download Unbound" /></a>
  &nbsp;
  <a href="https://github.com/thsnek/Unbound-Launcher/releases?q=core-v"><img src="assets/get-core.svg" width="46%" alt="Download Unbound Core" /></a>
</p>

## Choosing an edition

[**Unbound**](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2) lets you change the grid, apply icon packs and assign actions to swipes and double-taps. You can back up your layout locally and restore it later.

[**Unbound Core**](https://github.com/thsnek/Unbound-Launcher/tree/core) keeps Trebuchet’s original layout and settings, including **Hidden &amp; Protected apps**. If you miss the home screen you had on LineageOS, start here.

You can keep both installed. To switch, open Android’s settings and search for **Home app**.

## Install Unbound Core

1. Open [Core releases](https://github.com/thsnek/Unbound-Launcher/releases?q=core-v) and choose the newest **Unbound Core** entry. Under **Assets**, download the APK that starts with `Unbound-Core-`.
2. Install the APK, open **Unbound Core** and select it as your default home app.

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
