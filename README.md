<div align="center">

<img src="assets/unbound-icon.svg" width="96" height="96" alt="Unbound logo" />

# Unbound

A home screen app for Android 12 and newer, based on LineageOS Trebuchet.

[**Download the APK**](https://github.com/thsnek/android_packages_apps_Trebuchet/releases/latest) · [Changelog](CHANGELOG.md) · [Report an issue](https://github.com/thsnek/android_packages_apps_Trebuchet/issues/new/choose)

</div>

<p align="center">
  <img src="assets/screenshots/welcome.png" width="22%" alt="Welcome screen" />
  <img src="assets/screenshots/drawer.png" width="22%" alt="App drawer" />
  <img src="assets/screenshots/search.png" width="22%" alt="App search" />
  <img src="assets/screenshots/settings.png" width="22%" alt="Settings" />
</p>

## About

Unbound is a fork of the LineageOS 22.2 Trebuchet launcher that installs like a normal app. It needs no root and no custom ROM. It has no ads, accounts or analytics.

You can change the grid, dock, app drawer, icons, labels and gestures, use icon packs and themed icons, and back up or restore your layout.

## Install

1. Download the latest APK from [GitHub Releases](https://github.com/thsnek/android_packages_apps_Trebuchet/releases/latest) and install it.
2. Tap **Open**. If another launcher is active, Unbound offers to become your default home app. You can skip this and do it later from Home settings.
3. Future updates: **Home settings > About > Check for updates**. Unbound only checks when you ask. It verifies the file size, SHA-256 hash, package name and signing certificate before handing the APK to Android.

Found a bug or want a feature? [Open an issue](https://github.com/thsnek/android_packages_apps_Trebuchet/issues/new/choose).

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
