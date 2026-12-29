<div align="center">

<img src="assets/unbound-icon.svg" width="88" height="88" alt="Unbound" />

# Unbound

**Standalone Android launcher built on LineageOS 22.2 Trebuchet.**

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
> Unbound is currently in active beta. No root or custom ROM required—just Android 12 or newer, with zero ads, analytics, accounts, or tracking.

---

## Editions

Both editions are built on **LineageOS 22.2 Trebuchet (Android 15)** and use separate package IDs, branches, and verified update channels—so they can be installed side by side on the same device.

<table>
  <tr>
    <td width="50%" valign="top">
      <div align="center">
        <br />
        <img src="assets/unbound-icon.svg" width="56" height="56" alt="Unbound" />
        <h3>Unbound</h3>
        <p><em>Full customization, Trebuchet foundation.</em></p>
      </div>
      <ul>
        <li>Custom home grid, dock count, spacing, and icon/label sizing</li>
        <li>Icon packs, custom icon shapes, and per-app icon &amp; label editing</li>
        <li>Drawer columns, visible rows, background opacity, and hidden apps</li>
        <li>Home gestures (swipe up, swipe down, double-tap)</li>
        <li>Local layout &amp; settings backup and restore</li>
        <li>Redesigned Material 3 settings with search</li>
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
        <p><em>Pure upstream Trebuchet, standalone.</em></p>
      </div>
      <ul>
        <li>Built directly from upstream LineageOS 22.2 Trebuchet</li>
        <li>Original home screen, dock, app drawer, widgets, and folders</li>
        <li>Native upstream launcher settings and Hidden &amp; Protected apps</li>
        <li>No custom icon/label editors, extra gestures, or Easter eggs</li>
        <li>Standalone compatibility fixes for stock Android 12–15</li>
        <li>Clean Material About page and independent Core updater</li>
      </ul>
      <div align="center">
        <a href="https://github.com/thsnek/Unbound-Launcher/tree/core"><code>core</code></a> &nbsp;·&nbsp; <code>app.unbound.core</code>
      </div>
      <br />
    </td>
  </tr>
</table>

### Release Channels

| Edition | Branch | Package ID | Release Tag | APK Asset |
| :--- | :--- | :--- | :--- | :--- |
| **Unbound** | [`lineage-22.2`](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2) | `app.unbound.launcher` | `vX.Y.Z` | `Unbound-<ver>-<code>.apk` |
| **Unbound Core** | [`core`](https://github.com/thsnek/Unbound-Launcher/tree/core) | `app.unbound.core` | `core-vX.Y.Z` | `Unbound-Core-<ver>-<code>.apk` |

Each edition's built-in updater only detects releases for its own channel and verifies both **SHA-256 checksums** and **APK signing certificates** before installing.

---

## Installation

1. Download the APK for your preferred edition from [**GitHub Releases**](https://github.com/thsnek/Unbound-Launcher/releases).
2. Install and launch the app to set it as your default home launcher.
3. Check for future updates anytime from **Home settings → About → Check for updates**.

---

## License & Credits

- Licensed under the [**Apache License 2.0**](LICENSE).
- Built on **Trebuchet** by [LineageOS](https://lineageos.org/) and **Launcher3 / SystemUI** from the [Android Open Source Project](https://source.android.com/).
- Brand icons via [Simple Icons v13](https://github.com/simple-icons/simple-icons/tree/13.0.0) (CC0). All trademarks belong to their respective owners.
