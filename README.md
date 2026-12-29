<p><img src="assets/readme-header.svg" width="100%" alt="Unbound · Android 12+ · Beta" /></p>

**Unbound** is an open-source Android launcher based on Trebuchet, the default launcher in LineageOS 22.2. It runs on Android 12 and newer without root or a custom ROM.

Unbound keeps Trebuchet’s familiar layout and gives you finer control over it. The home screen and app drawer can use different grids, and you can override individual icons and labels even when an icon pack is active.

<p align="center">
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/latest"><img src="assets/get-unbound.svg" width="46%" alt="Download Unbound" /></a>
  &nbsp;
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1"><img src="assets/get-core.svg" width="46%" alt="Download Unbound Core" /></a>
</p>

<p align="center">
  <img src="assets/screenshots/welcome.jpg" width="30%" alt="Welcome screen" />
  &nbsp;
  <img src="assets/screenshots/home.jpg" width="30%" alt="Home screen" />
  &nbsp;
  <img src="assets/screenshots/settings.jpg" width="30%" alt="Home settings" />
</p>

## Unbound and Unbound Core

[**Unbound**](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2) adds icon packs, custom gestures and local backups for layouts and settings. Its redesigned Home settings include a search bar and separate controls for dock size, icon spacing and app drawer opacity.

[**Unbound Core**](https://github.com/thsnek/Unbound-Launcher/tree/core) follows Trebuchet’s original design. It keeps the compact settings list from LineageOS, including app suggestions, layout locking and **Hidden &amp; Protected apps**.

The two editions have separate package names and update independently, so you can install both on the same device.

## Install Unbound

1. Open [the latest Unbound release](https://github.com/thsnek/Unbound-Launcher/releases/latest) and download the APK under **Assets**.
2. Install the APK, open **Unbound** and select it as your default home app.

You don’t need root or an account. Unbound has no ads, analytics or tracking.

For updates, go to **Home settings → About → Check for updates**. Each edition checks its own releases and verifies the APK’s SHA-256 checksum and signing certificate before installation.

[Changelog](CHANGELOG.md) · [Report a bug](https://github.com/thsnek/Unbound-Launcher/issues/new/choose)

<details>
<summary>Package names and release tags</summary>

- **Unbound** uses `app.unbound.launcher` on the `lineage-22.2` branch. Release tags start with `v`, as in `v0.1.1-build6`.
- **Unbound Core** uses `app.unbound.core` on the `core` branch. Release tags start with `core-v`, as in `core-v0.1.1`.

</details>

## License and credits

- Licensed under the [Apache License 2.0](LICENSE).
- Based on Trebuchet from [LineageOS 22.2](https://lineageos.org/) and Launcher3 / SystemUI from the [Android Open Source Project](https://source.android.com/).
- Brand icons are from [Simple Icons v13](https://github.com/simple-icons/simple-icons/tree/13.0.0) (CC0). All trademarks belong to their respective owners.
