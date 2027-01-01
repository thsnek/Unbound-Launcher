<p align="center">
  <img src="assets/readme-banner.jpg" width="100%" alt="Unbound, Trebuchet as a standalone launcher for Android 12 and newer">
</p>

<p align="center">
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/latest"><img src="https://img.shields.io/github/v/release/thsnek/Unbound-Launcher?label=latest%20release&color=7c4dff" alt="Latest release"></a>
  <a href="https://github.com/thsnek/Unbound-Launcher/releases"><img src="https://img.shields.io/github/downloads/thsnek/Unbound-Launcher/total?label=downloads&color=2ea043" alt="Downloads"></a>
  <img src="https://img.shields.io/badge/Android-12%2B-2ea043" alt="Android 12 and newer">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache--2.0-7c4dff" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/latest"><img src="assets/get-unbound.svg" width="42%" alt="Download Unbound"></a>
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1"><img src="assets/get-core.svg" width="42%" alt="Download Unbound Core"></a>
</p>

<p align="center">
  <a href="#features">Features</a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#editions">Editions</a> ·
  <a href="#install">Install</a> ·
  <a href="#faq">FAQ</a> ·
  <a href="CHANGELOG.md">Changelog</a>
</p>

## Overview

Trebuchet is the launcher from LineageOS. **Unbound** is a standalone build of it for Android 12 and newer, based on **LineageOS 24.0**. It installs on a normal Android phone, with no root and no custom ROM.

The settings use **Material 3 Expressive**, with live previews across Appearance, Home screen, Dock, Icons, Folders, and App drawer. **Roboto Flex** is the default font, and the whole launcher can be set to a different one.

There are no ads, no analytics, and no account to sign up for.

### Highlights

- **Material 3 Expressive settings** with spring animations, shape morphing, and live previews
- **1,900+ fonts** from Google Fonts, plus device fonts, built-in fonts, and custom font import
- **Deep customization** for the home screen, dock, app drawer, icons, and folders
- **Gestures, backup, and shareable presets**, with verified in-app updates

## Screenshots

<p align="center">
  <img src="assets/screenshots/home.jpg" width="48%" alt="Home screen">
  <img src="assets/screenshots/home-themed.jpg" width="48%" alt="Home screen with themed icons">
</p>

<p align="center">
  <img src="assets/screenshots/settings.jpg" width="48%" alt="Home settings">
  <img src="assets/screenshots/fonts.jpg" width="48%" alt="Font picker">
</p>

<p align="center">
  <img src="assets/screenshots/gestures.jpg" width="48%" alt="Gesture settings">
</p>

## Features

### Home screen and dock

- Separate grids for the home screen and the app drawer
- Icon spacing, vertical padding, and label color
- Page indicator styles: Pill, Dots, Line, or Hidden
- Wallpaper scrolling toggle
- Dock background, opacity, corner radius, height, and padding, with an optional dock search bar
- Layout locking, so icons and widgets stay where you put them

### App drawer

- Background themes, including AMOLED black
- Backdrop blur on Android 12 and newer
- Sorting by name, recently installed, or most recently updated
- Search bar styles and custom opening animations
- Hidden apps

### Icons and folders

- Icon packs and themed icons
- Adaptive icon shapes, including Squircle, Teardrop, Pebble, and Clover
- Automatic masking for older icons that do not follow the adaptive icon format
- Per-app icon and label editing, even while an icon pack is active
- Folder shapes, backgrounds, grid size, preview styles (Grid, Fan, Stacked, Compact), opening animations, and label controls

### Fonts

- Roboto Flex across the whole launcher by default
- 1,900+ Google Fonts with live previews and offline caching
- Fonts already installed on your device
- Built-in fonts that work offline
- Custom `.ttf` and `.otf` import from storage or a URL
- Applied to the home screen, dock, app drawer, folders, popups, widgets, and settings

### Appearance and gestures

- Wallpaper-based dynamic color, or a custom accent palette
- Light, dark, and system themes
- Status bar toggle, animation speed, and reduced motion mode
- Swipe up, swipe down, double tap, pinch in, pinch out, and two-finger swipes, each assignable on empty home screen space
- Per-category resets, so one section can go back to defaults without touching the rest

### Backup, presets, and widgets

- Local backup and restore for your layout and settings
- Shareable customization presets
- The LineageOS 24 Material 3 widget picker, with Featured and Browse tabs and instant search

## Editions

Unbound comes in two editions. **Unbound** is the full version. **Unbound Core** keeps Trebuchet close to stock.

<p align="center">
  <img src="assets/unbound-icon.svg" width="88" alt="Unbound logo">
</p>

<h3 align="center">Unbound</h3>

<p align="center">
  <strong>The full version, and the one most people should install.</strong>
</p>

- **Base:** Trebuchet from LineageOS 24.0
- **Settings:** Material 3 Expressive, with live previews
- **Customization:** custom fonts, icon packs, extra gestures, dock, drawer, and folder styling
- **Extras:** backup, shareable presets, and the LineageOS 24 widget picker
- **Package:** `app.unbound.launcher`

<p align="center">
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/latest"><img src="assets/get-unbound.svg" width="64%" alt="Download Unbound"></a>
</p>

<p align="center">
  <img src="assets/unbound-core-icon.svg" width="88" alt="Unbound Core logo">
</p>

<h3 align="center">Unbound Core</h3>

<p align="center">
  <strong>Trebuchet kept close to stock, running outside LineageOS.</strong>
</p>

- **Base:** Trebuchet from LineageOS 22.2
- **Settings:** the original LineageOS settings
- **Customization:** stock Trebuchet options, without the extra settings
- **Extras:** app suggestions, layout locking, and Hidden & Protected apps
- **Package:** `app.unbound.core`

<p align="center">
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1"><img src="assets/get-core.svg" width="64%" alt="Download Unbound Core"></a>
</p>

The two editions use different package names and update separately, so both can be installed on the same phone.

## Install

**Requirements:** Android 12 or newer. Root is not required.

1. Download the APK from the [latest release](https://github.com/thsnek/Unbound-Launcher/releases/latest).
2. Install it and open **Unbound**.
3. Set Unbound as your default home app when Android asks.

### Updates

Open **Home settings → About → Check for updates**. Unbound checks its GitHub releases and verifies the downloaded APK against its SHA-256 checksum and signing certificate before installing it. Unbound Core does the same against the Core releases.

## FAQ

**Do I need root or LineageOS?**
No. Unbound installs like any other app on Android 12 and newer.

**Which edition should I install?**
Unbound, unless you specifically want Trebuchet's original settings and nothing extra. That is what Core is for.

**Why is Recents still my stock launcher's?**
Android only lets the system launcher own Recents. Unbound is a regular installed app, so that screen stays stock.

**Does Unbound collect anything?**
No ads, no analytics, and no account. Your layout and settings stay on your phone, including backups.

**Where do I report a bug?**
[Open an issue](https://github.com/thsnek/Unbound-Launcher/issues/new/choose). The [changelog](CHANGELOG.md) lists what changed in each release.

## Credits

Made by **thsnek**.

Based on Trebuchet from [LineageOS](https://lineageos.org/), built on Launcher3 and SystemUI from the [Android Open Source Project](https://source.android.com/). Brand icons in the download buttons are from [Simple Icons](https://simpleicons.org/) (CC0). All trademarks belong to their respective owners.

## License

Licensed under the [Apache License 2.0](LICENSE).
