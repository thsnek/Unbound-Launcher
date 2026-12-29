
<div align="center">

<img src="assets/unbound-icon.svg" width="88" height="88" alt="Unbound" />

# Unbound

**A standalone Android launcher based on LineageOS 22.2 Trebuchet.**

[![Android 12+](https://img.shields.io/badge/Android-12%2B-18181B?style=flat-square&logo=android&logoColor=A78BFA)](https://github.com/thsnek/Unbound-Launcher/releases)
[![LineageOS 22.2](https://img.shields.io/badge/Base-LineageOS%2022.2%20(A15)-18181B?style=flat-square)](https://github.com/LineageOS/android_packages_apps_Trebuchet)
[![License](https://img.shields.io/badge/License-Apache%202.0-18181B?style=flat-square)](LICENSE)

[**Download**](https://github.com/thsnek/Unbound-Launcher/releases) &nbsp;·&nbsp; [**Unbound Core**](https://github.com/thsnek/Unbound-Launcher/tree/core) &nbsp;·&nbsp; [**Changelog**](CHANGELOG.md) &nbsp;·&nbsp; [**Report an Issue**](https://github.com/thsnek/Unbound-Launcher/issues/new/choose)

</div>

<br />

<p align="center">
  <img src="assets/screenshots/welcome.jpg" width="28%" alt="Welcome screen" />
  &nbsp;
  <img src="assets/screenshots/home.jpg" width="28%" alt="Home screen" />
  &nbsp;
  <img src="assets/screenshots/settings.jpg" width="28%" alt="Home settings" />
</p>

> [!NOTE]
> Both editions are currently in beta and work on Android 12 or newer. No root or custom ROM required. Neither edition contains ads, analytics or tracking, and no account is needed.

## Editions

Both editions are based on LineageOS 22.2 Trebuchet (Android 15). They have separate package IDs and update channels, so you can install and use both on the same device.

<table>
  <tr>
    <td width="50%" valign="top">
      <div align="center">
        <br />
        <img src="assets/unbound-icon.svg" width="56" height="56" alt="Unbound" />
        <h3>Unbound</h3>
        <p><em>Trebuchet with extra customization options and redesigned settings.</em></p>
      </div>
      <ul>
        <li>Adjust the home screen grid, dock, spacing, icon and label sizes</li>
        <li>Use icon packs, change icon shapes and edit individual app icons and names</li>
        <li>Customize the app drawer layout, background opacity and hidden apps</li>
        <li>Set actions for swipe up, swipe down and double-tap gestures</li>
        <li>Back up and restore your layout and settings locally</li>
        <li>Redesigned Material 3 settings with built-in search</li>
      </ul>
      <div align="center">
        <a href="https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2"><code>lineage-22.2</code></a> &nbsp;·&nbsp; <code>app.unbound.launcher</code>
      </div>
      <br />
    </td>
    <td width="50%" valign="top">
      <div align="center">
        <br />
        <img src="assets/unbound-core-icon.svg" width="56" height="56" alt="Unbound Core" />
        <h3>Unbound Core</h3>
        <p><em>The original Trebuchet launcher with the changes needed to run as a standalone app.</em></p>
      </div>
      <ul>
        <li>Based directly on LineageOS 22.2 Trebuchet</li>
        <li>Original home screen, dock, app drawer, widgets and folders</li>
        <li>Original Trebuchet settings, including Hidden &amp; Protected apps</li>
        <li>No extra customization options, gestures or Easter eggs</li>
        <li>Compatibility fixes for stock Android 12 and newer</li>
        <li>About page with its own built-in update checker</li>
      </ul>
      <div align="center">
        <a href="https://github.com/thsnek/Unbound-Launcher/tree/core"><code>core</code></a> &nbsp;·&nbsp; <code>app.unbound.core</code>
      </div>
      <br />
    </td>
  </tr>
</table>

<details>
<summary><b>Release channels and package information</b></summary>

<br />

| Edition | Branch | Package ID | Release Tag | APK Asset |
| :--- | :--- | :--- | :--- | :--- |
| **Unbound** | [`lineage-22.2`](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2) | `app.unbound.launcher` | `vX.Y.Z` | `Unbound-<ver>-<code>.apk` |
| **Unbound Core** | [`core`](https://github.com/thsnek/Unbound-Launcher/tree/core) | `app.unbound.core` | `core-vX.Y.Z` | `Unbound-Core-<ver>-<code>.apk` |

Each edition checks for updates from its own release channel. The APK checksum (SHA-256) and signing certificate are verified before installation.

</details>

## Installation

1. Download the APK for the edition you want from [GitHub Releases](https://github.com/thsnek/Unbound-Launcher/releases).
2. Install the APK, open the app and set it as your default launcher.
3. To check for updates, go to **Home settings → About → Check for updates**.

If you find a bug or have a suggestion, feel free to [open an issue](https://github.com/thsnek/Unbound-Launcher/issues/new/choose).

## License & Credits

- Licensed under the [Apache License 2.0](LICENSE).
- Based on Trebuchet by [LineageOS](https://lineageos.org/) and Launcher3 / SystemUI from the [Android Open Source Project](https://source.android.com/).
- Brand icons are from [Simple Icons v13](https://github.com/simple-icons/simple-icons/tree/13.0.0) (CC0). All trademarks belong to their respective owners.
