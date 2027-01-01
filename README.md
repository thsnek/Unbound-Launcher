<p align="center">
  <img src="assets/unbound-icon.svg" width="120" alt="Unbound logo">
</p>

<h1 align="center">Unbound</h1>

<p align="center">
  Trebuchet as a standalone launcher for Android 12 and newer.<br>
  No root. No custom ROM.
</p>

<p align="center">
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/latest"><strong>Download Unbound</strong></a>
  &nbsp;·&nbsp;
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1">Download Unbound Core</a>
  &nbsp;·&nbsp;
  <a href="CHANGELOG.md">Changelog</a>
</p>

<p align="center">
  <img src="assets/screenshots/home.jpg" width="31%" alt="Unbound home screen">
  <img src="assets/screenshots/settings.jpg" width="31%" alt="Unbound Home settings">
  <img src="assets/screenshots/fonts.jpg" width="31%" alt="Font picker in Unbound">
</p>

Trebuchet is the launcher from LineageOS. Unbound is a standalone build of it that you can install on a normal Android phone.

Its settings use Material 3 Expressive, with a live preview while you change things. There are no ads, no analytics, and no account to sign up for.

## Features

- **Home screen and dock:** separate grids for the home screen and app drawer, icon spacing, padding, label color, page indicator styles, and dock background, opacity, height, and corner radius
- **App drawer:** background themes including AMOLED black, backdrop blur, sorting, search bar styles, and opening animations
- **Icons:** icon packs, themed icons, adaptive shapes, masking for older icons, and per-app icon and label editing
- **Folders:** shape, background, grid size, preview style, and label settings
- **Fonts:** Roboto Flex by default, plus 1,900+ Google Fonts, device fonts, built-in fonts, and custom `.ttf` / `.otf` import
- **Appearance:** wallpaper dynamic color or a custom accent, light and dark themes, animation speed, and reduced motion
- **Gestures:** swipe up, swipe down, double tap, pinch, and two-finger swipes on empty home screen space
- **Backup and presets:** local backup and restore, and shareable customization presets
- **Widgets:** the LineageOS 24 widget picker, with Featured and Browse tabs and search

## Editions

### Unbound

The full version, and the one most people should install.

- Based on Trebuchet from **LineageOS 24.0**
- Material 3 Expressive settings with live previews
- Fonts, gestures, icon packs, folder styling, dock and drawer styling, and presets
- Package: `app.unbound.launcher`
- [Download the latest release](https://github.com/thsnek/Unbound-Launcher/releases/latest)

### Unbound Core

Trebuchet kept close to stock, for people who only want it running outside LineageOS.

- Based on Trebuchet from **LineageOS 22.2**
- Original LineageOS settings, including app suggestions, layout locking, and Hidden & Protected apps
- Stock Trebuchet customization, without the extra settings
- Package: `app.unbound.core`
- [Download Unbound Core 0.1.1](https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1)

The two editions use different package names and update separately, so both can be installed on the same phone.

## Install

1. Download the APK from the [latest release](https://github.com/thsnek/Unbound-Launcher/releases/latest).
2. Install it and open Unbound.
3. Set Unbound as your default home app when Android asks.

## FAQ

**Do I need root or LineageOS?**
No. Unbound installs like any other app on Android 12 and newer.

**Why is Recents still my stock launcher's?**
Android only lets the system launcher own Recents. Unbound is a regular installed app, so that screen stays stock.

**How do updates work?**
Home settings → About → Check for updates. Unbound checks its GitHub releases and verifies the APK's SHA-256 checksum and signing certificate before installing.

**Where do I report a bug?**
[Open an issue](https://github.com/thsnek/Unbound-Launcher/issues/new/choose).

## Credits

Made by thsnek.

Based on Trebuchet from [LineageOS](https://lineageos.org/), built on Launcher3 and SystemUI from the [Android Open Source Project](https://source.android.com/).

Licensed under the [Apache License 2.0](LICENSE).
