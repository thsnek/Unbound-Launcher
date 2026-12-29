<div align="center">

<img src="assets/unbound-core-icon.svg" width="88" height="88" alt="Unbound Core" />

# Unbound Core

**Minimal, standalone LineageOS 22.2 Trebuchet for Android 12+.**

[![Android 12+](https://img.shields.io/badge/Android-12%2B-121216?style=flat-square&logo=android&logoColor=A0A0AA)](https://github.com/thsnek/Unbound-Launcher/releases)
[![LineageOS 22.2](https://img.shields.io/badge/Base-LineageOS%2022.2%20(A15)-121216?style=flat-square)](https://github.com/LineageOS/android_packages_apps_Trebuchet)
[![License](https://img.shields.io/badge/License-Apache%202.0-121216?style=flat-square)](LICENSE)

[**Releases**](https://github.com/thsnek/Unbound-Launcher/releases) &nbsp;·&nbsp; [**Full Unbound**](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2) &nbsp;·&nbsp; [**Changelog**](CHANGELOG.md) &nbsp;·&nbsp; [**Report an Issue**](https://github.com/thsnek/Unbound-Launcher/issues/new/choose)

</div>

<br />

> [!NOTE]
> Built directly from upstream LineageOS 22.2 Trebuchet (`893f247c`) rather than stripping down full Unbound. No root, no ads, no analytics, no accounts, and no custom Easter eggs.

---

## Editions

Both editions share the same **LineageOS 22.2 Trebuchet (Android 15)** upstream base with independent package IDs, branches, and verified updaters—so both can be installed side by side.

<table>
  <tr>
    <td width="50%" valign="top">
      <div align="center">
        <br />
        <img src="assets/unbound-core-icon.svg" width="56" height="56" alt="Unbound Core" />
        <h3>Unbound Core</h3>
        <p><em>Pure upstream Trebuchet, standalone.</em></p>
      </div>
      <ul>
        <li>Original home screen, dock, app drawer, widgets, and folders</li>
        <li>Native upstream launcher settings and Hidden &amp; Protected apps</li>
        <li>No custom icon/label editors, extra gestures, or visual redesigns</li>
        <li>Standalone compatibility fixes for stock Android 12–15</li>
        <li>Direct post-install default launcher setup flow</li>
        <li>Native Material About page and Core-only updater</li>
      </ul>
      <div align="center">
        <a href="https://github.com/thsnek/Unbound-Launcher/tree/core"><code>core</code></a> &nbsp;·&nbsp; <code>app.unbound.core</code>
      </div>
      <br />
    </td>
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
  </tr>
</table>

### Release Channels

| Edition | Branch | Package ID | Release Tag | APK Asset |
| :--- | :--- | :--- | :--- | :--- |
| **Unbound Core** | [`core`](https://github.com/thsnek/Unbound-Launcher/tree/core) | `app.unbound.core` | `core-vX.Y.Z` | `Unbound-Core-<ver>-<code>.apk` |
| **Unbound** | [`lineage-22.2`](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2) | `app.unbound.launcher` | `vX.Y.Z` | `Unbound-<ver>-<code>.apk` |

Each edition's updater only tracks its own release channel and verifies **SHA-256 digests** and **APK signing certificates** before installing.

---

## Installation

1. Download `Unbound-Core-*.apk` from a `core-v*` release on [**GitHub Releases**](https://github.com/thsnek/Unbound-Launcher/releases).
2. Install and open **Unbound Core** to set it as your default launcher.
3. Check for future updates anytime from **Home settings → About → Check for updates**.

## Building

```bash
./gradlew testDebugUnitTest assembleDebug
```

For signed release builds, set `UNBOUND_CORE_KEYSTORE`, `UNBOUND_CORE_STORE_PASSWORD`, `UNBOUND_CORE_KEY_ALIAS`, and `UNBOUND_CORE_KEY_PASSWORD`, then run:

```bash
./gradlew assembleRelease
```

---

## License & Credits

- Licensed under the [**Apache License 2.0**](LICENSE).
- Built on **Trebuchet** by [LineageOS](https://lineageos.org/) (`lineage-22.2`) and **Launcher3 / IconLoaderLib / SystemUI** from the [Android Open Source Project](https://source.android.com/).
