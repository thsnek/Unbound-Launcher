<p align="center">
  <img src="assets/unbound-icon.svg" width="96" alt="Unbound icon" />
</p>

<h1 align="center">Unbound</h1>

<p align="center">
  Android launcher based on Trebuchet from LineageOS 24.0.<br />
  Runs on Android 12 and newer. Root and a custom ROM are not required.
</p>

<p align="center">
  <strong><a href="https://github.com/thsnek/Unbound-Launcher/releases/latest">Download Unbound</a></strong>
  &nbsp;·&nbsp;
  <a href="https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1">Download Unbound Core</a>
  &nbsp;·&nbsp;
  <a href="CHANGELOG.md">Changelog</a>
</p>

<p align="center">
  <img src="assets/screenshots/home.jpg" width="32%" alt="Unbound home screen" />
  <img src="assets/screenshots/home-themed.jpg" width="32%" alt="Unbound home screen with themed icons" />
  <img src="assets/screenshots/settings.jpg" width="32%" alt="Unbound Home settings" />
</p>

<p align="center">
  <img src="assets/screenshots/fonts.jpg" width="32%" alt="Font picker in Unbound" />
  <img src="assets/screenshots/gestures.jpg" width="32%" alt="Gesture settings in Unbound" />
</p>

Unbound started as a standalone build of Trebuchet for phones that do not run LineageOS. Version 0.3.0 moved it to the LineageOS 24.0 base and replaced the settings screens with a Material 3 Expressive interface. The home screen itself should still feel familiar if you have used Trebuchet or Launcher3.

## Features

- **Home screen and dock:** separate grids for the home screen and app drawer, icon spacing and padding controls, label color, page indicator styles, wallpaper scrolling, and dock background, opacity, height, padding, and corner radius.
- **App drawer:** background themes including AMOLED black, backdrop blur, sorting by name or recent installs and updates, search bar styles, and opening animations.
- **Icons and folders:** icon packs, themed icons, adaptive icon shapes, masking for older icons, and per-app icon and label editing. Folders have their own shape, background, grid, preview style, and label settings.
- **Fonts:** Roboto Flex by default. You can choose from more than 1,900 Google Fonts, a font already installed on the device, or one of the built-in fonts. Custom `.ttf` and `.otf` files can be imported from storage or a URL.
- **Appearance:** wallpaper-based dynamic color, custom accent colors, light and dark themes, animation speed, and a reduced motion option.
- **Gestures:** assign actions to swipe up, swipe down, double tap, pinch, and two-finger swipes on empty home screen space.
- **Backup and presets:** back up your layout and settings locally, restore them later, or share a customization preset.
- **Widgets:** the LineageOS 24 widget picker, with Featured and Browse tabs and search.

Settings pages for Appearance, Home screen, Dock, Icons, Folders, and App drawer show a live preview, so most changes can be checked before leaving the page.

## Editions

|  | Unbound | Unbound Core |
| --- | --- | --- |
| Based on | Trebuchet from LineageOS 24.0 | Trebuchet from LineageOS 22.2 |
| Interface | Material 3 Expressive settings | Original LineageOS settings |
| Customization | Fonts, gestures, icon packs, folders, dock and drawer styling, presets | Stock Trebuchet options |
| Package | `app.unbound.launcher` | `app.unbound.core` |
| Branch | [`lineage-22.2`](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2) | [`core`](https://github.com/thsnek/Unbound-Launcher/tree/core) |
| Download | [Latest release](https://github.com/thsnek/Unbound-Launcher/releases/latest) | [Core 0.1.1](https://github.com/thsnek/Unbound-Launcher/releases/tag/core-v0.1.1) |

The branch name for Unbound is left over from the first fork. The code on it is now based on LineageOS 24.0.

The two editions use different package names and update separately. Both can be installed on the same phone.

## Install

1. Download the APK from the [latest release](https://github.com/thsnek/Unbound-Launcher/releases/latest).
2. Install it and open Unbound.
3. Set Unbound as your default home app when Android asks.

There are no ads or analytics, and no account is needed.

## Updates

Open **Home settings → About → Check for updates**. Unbound checks its own GitHub releases, then verifies the downloaded APK against its SHA-256 checksum and signing certificate before installing it. Unbound Core does the same against the Core releases.

Updating from an older Unbound build keeps your layout, widgets, folders, custom icons, and settings.

## Known limitation

Unbound is installed as a regular app, so it cannot take over the system Recents screen. That part stays with your phone's stock launcher. This is an Android restriction for launchers that are not part of the system image.

## Support

- [Changelog](CHANGELOG.md)
- [Report a bug](https://github.com/thsnek/Unbound-Launcher/issues/new/choose)

## License and credits

Unbound is licensed under the [Apache License 2.0](LICENSE).

It is based on Trebuchet from [LineageOS](https://lineageos.org/), which is built on Launcher3 and SystemUI from the [Android Open Source Project](https://source.android.com/).
