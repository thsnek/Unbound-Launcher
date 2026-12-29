
<div align="center">

<img src="assets/unbound-icon.svg" width="96" height="96" alt="Unbound logo" />

# Unbound

A standalone Android launcher based on LineageOS Trebuchet, available in full **Unbound** and minimal **Unbound Core** editions.

[**Download the APK**](https://github.com/thsnek/Unbound-Launcher/releases) · [Unbound Core](https://github.com/thsnek/Unbound-Launcher/tree/core) · [Changelog](CHANGELOG.md) · [Report an issue](https://github.com/thsnek/Unbound-Launcher/issues/new/choose)

</div>

> [!WARNING]
> Unbound is still in beta, so expect some bugs and changes between releases. If you run into any issues, please report them on GitHub.

<p align="center">
  <img src="assets/screenshots/welcome.jpg" width="28%" alt="Welcome screen" />
  <img src="assets/screenshots/home.jpg" width="28%" alt="Home screen" />
  <img src="assets/screenshots/settings.jpg" width="28%" alt="Home settings" />
</p>

## Editions

This repository maintains two separate editions based on LineageOS 22.2 Trebuchet (Android 15). Each edition has its own branch, application ID, release tags, and updater channel, so both can be installed side by side on the same device without interfering with each other.

| | **Unbound** ([`lineage-22.2`](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2)) | **Unbound Core** ([`core`](https://github.com/thsnek/Unbound-Launcher/tree/core)) |
|---|---|---|
| **Application ID** | `app.unbound.launcher` | `app.unbound.core` |
| **Upstream base** | LineageOS 22.2 Trebuchet (Android 15) | LineageOS 22.2 Trebuchet (Android 15) |
| **Goal** | Standalone Trebuchet with extended customization | As close to vanilla Trebuchet as possible |
| **Customization** | Custom grid/dock sizing, icon packs, icon & label editor, gestures, backups, redesigned settings | Native upstream Trebuchet settings and behavior only |
| **Release tags** | `vX.Y.Z` (e.g. `v0.1.1-build6`) | `core-vX.Y.Z` (e.g. `core-v0.1.1`) |
| **APK asset name** | `Unbound-<version>-<code>.apk` | `Unbound-Core-<version>-<code>.apk` |

### What's the difference?

- **Unbound** is the full-featured edition. It builds on Trebuchet with extra layout controls, icon packs, per-app icon and label editing, home gestures, local backup/restore, and a redesigned settings experience.
- **Unbound Core** is built directly from upstream LineageOS 22.2 Trebuchet rather than disabling features from full Unbound. It keeps Trebuchet's original interface, native Material launcher settings, home screen, app drawer, widgets, folders, and Hidden & Protected apps—adding only what is needed to run standalone on stock Android 12–15, direct post-install setup, a native About page, and an isolated updater that only tracks `core-v*` releases.

Neither edition includes ads, analytics, tracking, accounts, or subscriptions.

## Features (Unbound)

Unbound is based on Trebuchet from LineageOS 22.2 and works on Android 12 and newer. You don't need root or a custom ROM to use it.

- **Home screen and dock:** Change the grid size, icon size, labels and spacing. You can also hide the dock, change how many icons it holds or lock your home screen layout.
- **App drawer:** Change the number of columns and visible rows, adjust the background opacity, hide apps and search through your installed apps.
- **Appearance:** Supports light and dark themes, icon packs, themed icons and different icon shapes. You can also change the icon and name of individual apps.
- **Gestures:** Choose what happens when you swipe up, swipe down or double-tap on the home screen.
- **Backup and restore:** Save your home screen layout and settings to a local file and restore them later.
- **Updates:** Check for new releases directly from the launcher. APK signatures and SHA-256 checksums are verified automatically.

## Installation

1. Download and install the APK for the edition you want from [GitHub Releases](https://github.com/thsnek/Unbound-Launcher/releases):
   - **Unbound:** `Unbound-*.apk` from `v*` releases
   - **Unbound Core:** `Unbound-Core-*.apk` from `core-v*` releases
2. Open the launcher and set it as your default home app. You can also do this later from Home settings.
3. To check for updates, go to **Home settings → About → Check for updates**. Each edition only checks for its own releases.

If you find a bug or have an idea for a new feature, feel free to [open an issue](https://github.com/thsnek/Unbound-Launcher/issues/new/choose).

## License & Attribution

- Unbound and Unbound Core are licensed under the [Apache License 2.0](LICENSE).
- Based on Trebuchet by [LineageOS](https://lineageos.org/) and Launcher3 / SystemUI from the [Android Open Source Project](https://source.android.com/).
- Brand icons are from [Simple Icons v13](https://github.com/simple-icons/simple-icons/tree/13.0.0) (CC0). All trademarks belong to their respective owners.
