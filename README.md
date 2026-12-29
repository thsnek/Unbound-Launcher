<p><img src="assets/readme-header.svg" width="100%" alt="Unbound · Android 12+ · Beta" /></p>

**Unbound is an Android launcher.** It replaces the screen you see when you go Home and the app drawer you open with a swipe up. You can arrange widgets, group apps into folders and keep your favorites in the dock at the bottom.

Unbound is based on Trebuchet, the home screen that comes with LineageOS. It runs as a regular app on Android 12 and newer, so you can try it without changing your operating system.

<p align="center">
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/latest"><img src="assets/get-unbound.svg" width="46%" alt="Download Unbound" /></a>
  &nbsp;
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1"><img src="assets/get-core.svg" width="46%" alt="Download Unbound Core" /></a>
</p>

## Choosing an edition

[**Unbound**](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2) lets you change the grid, apply icon packs and assign actions to swipes and double-taps. You can back up your layout locally and restore it later.

[**Unbound Core**](https://github.com/thsnek/Unbound-Launcher/tree/core) keeps Trebuchet’s original layout and settings, including **Hidden &amp; Protected apps**. If you miss the home screen you had on LineageOS, start here.

Both editions can stay installed alongside your current launcher. To switch back, search for **Home app** in Android’s settings and select your previous launcher.

## Inside Unbound

<p align="center">
  <img src="assets/screenshots/welcome.jpg" width="30%" alt="Welcome screen" />
  &nbsp;
  <img src="assets/screenshots/home.jpg" width="30%" alt="Home screen" />
  &nbsp;
  <img src="assets/screenshots/settings.jpg" width="30%" alt="Home settings" />
</p>

Long-press an empty spot on your home screen and open **Home settings**. Search for “dock” to change how many apps fit along the bottom, or open **App drawer** to adjust the columns and how much of your wallpaper shows through.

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
