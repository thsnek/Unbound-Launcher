<div align="center">

<img src="assets/unbound-icon.svg" width="128" alt="Unbound logo">

# Unbound

Trebuchet as a standalone launcher for Android 12 and newer.

[![Release](https://img.shields.io/github/v/release/thsnek/Unbound-Launcher?color=7c4dff)](https://github.com/thsnek/Unbound-Launcher/releases/latest)
[![Platform](https://img.shields.io/badge/platform-Android%2012%2B-7c4dff)]()
[![License](https://img.shields.io/badge/license-Apache--2.0-7c4dff)](LICENSE)

</div>

## What is this

Trebuchet is the launcher from LineageOS. Unbound is a standalone build of it, based on LineageOS 24.0, that you can install on a normal Android phone. No root, no custom ROM.

The settings are rebuilt with Material 3 Expressive, with live previews while you change things. There are no ads, no analytics, and no account to sign up for.

## Download

Get **Unbound** from the [latest release](https://github.com/thsnek/Unbound-Launcher/releases/latest), install the APK, then set it as your default home app.

## Screenshots

| Home | Settings | Fonts |
| :---: | :---: | :---: |
| <img src="assets/screenshots/home.jpg" width="240" alt="Unbound home screen"> | <img src="assets/screenshots/settings.jpg" width="240" alt="Unbound Home settings"> | <img src="assets/screenshots/fonts.jpg" width="240" alt="Font picker in Unbound"> |

## Features

- **Home screen and dock:** separate grids for the home screen and app drawer, icon spacing, padding, label color, page indicator styles, and dock background, opacity, height, and corner radius
- **App drawer:** background themes including AMOLED black, backdrop blur, sorting, search bar styles, and opening animations
- **Icons:** icon packs, themed icons, adaptive shapes, masking for older icons, and per-app icon and label editing
- **Folders:** shape, background, grid size, preview style, and label settings
- **Fonts:** Roboto Flex by default, plus 1,900+ Google Fonts, device fonts, built-in fonts, and custom `.ttf` / `.otf` import from storage or a URL
- **Appearance:** wallpaper dynamic color or a custom accent, light and dark themes, animation speed, and reduced motion
- **Gestures:** swipe up, swipe down, double tap, pinch, and two-finger swipes on empty home screen space
- **Backup and presets:** local backup and restore for your layout and settings, and shareable customization presets
- **Widgets:** the LineageOS 24 widget picker, with Featured and Browse tabs and search

## Unbound Core

[Unbound Core](https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1) is the plain version: Trebuchet from LineageOS 22.2 with its original settings, made to run outside LineageOS. It uses a different package name (`app.unbound.core`), so both editions can be installed on the same phone.

## FAQ

**Do I need root or LineageOS?**
No. Unbound installs like any other app on Android 12 and newer.

**Why is Recents still my stock launcher's?**
Android only lets the system launcher own Recents. Unbound is a regular installed app, so that screen stays stock.

**How do updates work?**
Home settings → About → Check for updates. Unbound checks its GitHub releases and verifies the APK's SHA-256 checksum and signing certificate before installing.

**Where do I report a bug?**
[Open an issue](https://github.com/thsnek/Unbound-Launcher/issues/new/choose). The [changelog](CHANGELOG.md) lists what changed in each release.

## Credits

Made by thsnek.

Based on Trebuchet from [LineageOS](https://lineageos.org/), built on Launcher3 and SystemUI from the [Android Open Source Project](https://source.android.com/).

Licensed under the [Apache License 2.0](LICENSE).
