<div align="center">

<img src="assets/unbound-core-icon.svg" width="96" height="96" alt="Unbound Core logo" />

# Unbound Core

A standalone, minimal Android launcher based directly on upstream LineageOS 22.2 Trebuchet (Android 15).

[**Releases**](https://github.com/thsnek/Unbound-Launcher/releases) · [Changelog](CHANGELOG.md) · [Report an issue](https://github.com/thsnek/Unbound-Launcher/issues/new/choose)

</div>

## Editions

This repository maintains two independent launcher editions on separate branches. Each edition uses its own application ID, release tags, and updater channel so both can be installed side by side on the same device:

| | **Unbound** ([`lineage-22.2`](https://github.com/thsnek/Unbound-Launcher/tree/lineage-22.2)) | **Unbound Core** ([`core`](https://github.com/thsnek/Unbound-Launcher/tree/core)) |
|---|---|---|
| **Application ID** | `app.unbound.launcher` | `app.unbound.core` |
| **Upstream base** | LineageOS 22.2 Trebuchet (Android 15) | LineageOS 22.2 Trebuchet (Android 15) |
| **Philosophy** | Standalone Trebuchet with extended customization | As close to vanilla Trebuchet as possible |
| **Customization** | Custom grids, icon packs, icon/label editor, gestures, backups, redesigned settings | Native upstream Trebuchet settings and behavior only |
| **Release tags** | `vX.Y.Z` (e.g. `v0.1.1-build6`) | `core-vX.Y.Z` (e.g. `core-v0.1.0`) |
| **APK asset name** | `Unbound-<version>-<code>.apk` | `Unbound-Core-<version>-<code>.apk` |

## What Unbound Core includes

Unbound Core is built directly on the latest upstream LineageOS 22.2 Trebuchet commit (`893f247c`) rather than disabling features from full Unbound. It includes only what is required to package and maintain Trebuchet as a standalone Android 12+ launcher:

- **Vanilla Trebuchet experience:** Original home screen, hotseat, app drawer, widgets, folders, Hidden & Protected apps, and native Material launcher settings.
- **Standalone compatibility:** Non-system compatibility fixes for running on stock Android (Android 12–15) without root or a custom ROM.
- **Direct launch & default setup:** Standard launcher icon so Unbound Core can be opened immediately after installation and set as the default home app.
- **Native About page & Core updater:** Clean Material About page inside Home settings with an independent updater that only tracks `core-v*` releases and verifies APK SHA-256 digests and signing certificates automatically.
- **Private and clean:** No ads, analytics, tracking, accounts, subscriptions, or custom Easter eggs.

## Installation

1. Download the latest `Unbound-Core-*.apk` from a `core-v*` release on [GitHub Releases](https://github.com/thsnek/Unbound-Launcher/releases).
2. Install the APK and open **Unbound Core** to set it as your default launcher.
3. To check for Unbound Core updates, go to **Home settings → About → Check for updates**.

## Building from source

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

For signed release builds, provide keystore environment variables (`UNBOUND_CORE_KEYSTORE`, `UNBOUND_CORE_STORE_PASSWORD`, `UNBOUND_CORE_KEY_ALIAS`, `UNBOUND_CORE_KEY_PASSWORD`) and run:

```bash
./gradlew assembleRelease
```

## License & Attribution

- Unbound Core is licensed under the [Apache License 2.0](LICENSE).
- Based on Trebuchet by [LineageOS](https://lineageos.org/) (`lineage-22.2`) and Launcher3 / IconLoaderLib / SystemUI from the [Android Open Source Project](https://source.android.com/).
