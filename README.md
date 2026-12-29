<div align="center">

<img src="assets/unbound-icon.svg" width="112" height="112" alt="Unbound icon" />

# Unbound

**A fast, lightweight, open-source Android home screen built on LineageOS Trebuchet.**

[![Latest Release](https://img.shields.io/github/v/release/thsnek/android_packages_apps_Trebuchet?include_prereleases&style=flat-square&color=A78BFA&label=Release)](https://github.com/thsnek/android_packages_apps_Trebuchet/releases/latest)
[![Android 12+](https://img.shields.io/badge/Android-12%2B%20(API%2031–35)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/thsnek/android_packages_apps_Trebuchet/releases)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue?style=flat-square)](LICENSE)
[![Issues](https://img.shields.io/github/issues/thsnek/android_packages_apps_Trebuchet?style=flat-square&color=6366F1)](https://github.com/thsnek/android_packages_apps_Trebuchet/issues)

*No root · No custom ROM · No ads · No tracking · No accounts*

[Download APK](https://github.com/thsnek/android_packages_apps_Trebuchet/releases/latest) · [Changelog](CHANGELOG.md) · [Report an Issue](https://github.com/thsnek/android_packages_apps_Trebuchet/issues/new/choose)

</div>

---

## Overview

**Unbound** is a standalone fork of [LineageOS Trebuchet](https://github.com/LineageOS/android_packages_apps_Trebuchet/tree/893f247c0e6768ec09288eb95c7b700af1cbf98b) (`lineage-22.2`, Android 15) packaged to run as a regular installable Home app on stock and custom Android 12+ devices. It keeps Launcher3's responsive workspace, app drawer, folders, widgets, and animations while adding practical customization, backup/restore, and signed in-app updates.

## Download & Install

1. Download the latest signed APK from [**GitHub Releases**](https://github.com/thsnek/android_packages_apps_Trebuchet/releases/latest) (`Unbound-0.1.1-4.apk`).
2. Install the APK using Android's package installer and tap **Open**.
3. On the welcome screen, tap **Set as default launcher** to choose Unbound through Android's native Home picker—or tap **Not now** to configure Home settings first.
4. You can switch your default launcher anytime from **Home settings → Set as default launcher** or **Android Settings → Apps → Default apps → Home app**.

> [!TIP]
> Grant notification access only if you want notification dots. Widget pinning and binding use Android's standard consent dialog.

## Key Features

| Area | Highlights |
| :--- | :--- |
| **Appearance** | System / Light / Dark modes, Material You dynamic colors, themed icons, icon shapes, `appfilter.xml` icon packs, and per-app custom icons & labels. |
| **Home Screen** | Custom grid columns & rows, side padding, dock visibility & icon count, independent home/drawer icon & label sizing, and layout lock. |
| **App Drawer & Search** | Fast memory-cached icon loading, full & partial case-insensitive search (including custom labels), hidden & protected apps, customizable columns/rows, and scrim opacity. |
| **Gestures** | Swipe up, swipe down, and double tap on empty home space to open the app drawer, jump straight into search, launch any app, expand notifications, or lock the screen (optional Accessibility service for notifications/lock only). |
| **Backup & Restore** | Export and restore workspace layouts, appearance settings, custom labels, and local icon images via Android's document picker. |
| **Built-in Updater** | On-demand GitHub Releases checker with formatted release notes, SHA-256 verification, and signing certificate checks. |

## Built-in Updater & Security

Unbound never polls in the background or sends analytics. To check for updates manually, open **Home settings → About → Check for updates**:

- Fetches compatible releases from [this repository's GitHub Releases](https://github.com/thsnek/android_packages_apps_Trebuchet/releases) (`Unbound-<versionName>-<versionCode>.apk`, optional `-minNN` suffix).
- Displays formatted, user-facing release notes for the available update.
- Verifies **file size**, **SHA-256 digest** (from GitHub's release asset API), **package name**, **version monotonicity**, **minimum SDK**, and **APK signing certificate match** before handing the APK to Android's package installer.
- Downloads stay in private app cache, cancel immediately if you leave the screen, and are automatically cleaned up after replacement.

## Building from Source

### Requirements
- **JDK 17+** (targeting Java 17 bytecode)
- **Android SDK Platform 35**, **Build-Tools 35.0.0**, and **Platform-Tools**
- `ANDROID_HOME` environment variable or `sdk.dir` in `local.properties`

### Build Commands

```bash
# Development APK
./gradlew assembleDebug

# Unsigned release APK (outputs to build/outputs/apk/release/)
./gradlew assembleRelease
```

Sign release builds with Android Build-Tools `apksigner` using your own keystore (`No signing key is stored in this repository`):

```bash
apksigner sign \
  --ks /path/to/unbound.jks \
  --out Unbound-0.1.1-4.apk \
  build/outputs/apk/release/Unbound-release-unsigned.apk

apksigner verify --print-certs Unbound-0.1.1-4.apk
```

> [!NOTE]
> Application ID is `app.unbound.launcher` (`minSdk 31`, `targetSdk 35`). Keep the same signing key and increment `versionCode` for in-place updates.

## Standalone Architecture Notes

- Gradle compiles `src`, `src_no_quickstep`, the disabled Compose facade, plugin interfaces, shared protocol classes, `src_build_config`, and `standalone/src`. Upstream Soong (`Android.bp`) and Quickstep sources remain in the tree to simplify upstream LineageOS merges.
- `standalone/AndroidManifest.xml` removes system-only permissions, scopes provider access to the app signature, registers `Launcher` (`HOME` / `DEFAULT`), and registers `LauncherEntryActivity` (`MAIN` / `LAUNCHER`) for standard Android Open support.
- Recents, system taskbar, overview transitions, and system gesture navigation remain handled by Android.
- Standalone support sources include `iconloaderlib`, `Interpolators`, contextual education, and MSDL from [LineageOS `frameworks/libs/systemui`](https://github.com/LineageOS/android_frameworks_libs_systemui/tree/e2b0c39c352979b7ecc4ed8a3e10259d64d54bbd).
- Regenerate checked-in protobuf lite classes with `protoc 25.5` when schemas change:
  ```bash
  protoc -Iprotos -Iprotos_overrides --java_out=lite:standalone/src \
    protos/launcher_atom.proto protos_overrides/launcher_atom_extension.proto
  ```

## Publishing Updates

1. Increment `versionCode` and update `versionName` in `build.gradle`, plus user-facing notes in `About.kt` and `CHANGELOG.md`.
2. Build a universal release APK, sign with the release keystore, verify with `apksigner verify`, and test upgrading over the previous release.
3. Attach the signed APK to a GitHub Release named `Unbound-<versionName>-<versionCode>.apk` (append `-minNN` before `.apk` if `minSdk` changes).
4. Wrap user-facing release notes in `<!-- user-notes-start -->` and `<!-- user-notes-end -->` (or standard `## New features` / `## Improvements` / `## Bug fixes` headings). Technical verification details and SHA-256 checksums can remain on GitHub outside the user-facing section.

## License & Attribution

- Licensed under the **Apache License 2.0** — see [LICENSE](LICENSE).
- Built on **Trebuchet** by [LineageOS](https://lineageos.org/), **Launcher3** and **SystemUI** by the [Android Open Source Project](https://source.android.com/), and their contributors. Upstream notices and third-party license texts are preserved in `standalone/res/raw/`.
- Brand marks use [Simple Icons v13](https://github.com/simple-icons/simple-icons/tree/13.0.0) under CC0. Trademarks belong to their respective owners. Unbound is an independent fork and excludes the upstream Google Feed jar.
