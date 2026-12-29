# Unbound

Standalone build of [LineageOS Trebuchet](https://github.com/LineageOS/android_packages_apps_Trebuchet/tree/893f247c0e6768ec09288eb95c7b700af1cbf98b), branch lineage-22.2, commit 893f247. The 0.1.0 beta uses the original Launcher3 workspace, drawer, folders, widgets, animation code and settings.

See the [beta release notes](CHANGELOG.md) for customization, backup scope and platform limits.

## Install

Install the signed APK and select **Settings → Apps → Default apps → Home app → Unbound**. Names vary by manufacturer. To switch back, choose the previous Home app there. Long-press empty space on the home screen and open Home settings for About. Grant notification access only if you want notification dots. Widgets may need individual Android consent.

## Build

Use JDK 17, Android SDK Platform 35, build-tools 35.0.0 and platform-tools. Set ANDROID_HOME or sdk.dir in local.properties. Run `./gradlew assembleDebug` for a development APK or `./gradlew assembleRelease` for an unsigned release in build/outputs/apk/release. Sign the release with Android build-tools apksigner using your own keystore. Keep the same signing key and increment versionCode for updates. No key is in this repository.

The application ID is app.unbound.launcher. Java and resource namespaces stay com.android.launcher3 for upstream merges. The manifest minimum is API 31 and the target is API 35. These are build settings, not a compatibility guarantee.

## Standalone changes

* Gradle selects src, src_no_quickstep, the disabled Compose facade, plugin interfaces, shared protocol classes, and src_build_config from the upstream tree. The original Soong files and Quickstep sources are retained for reference. Use Gradle for Unbound.
* standalone/AndroidManifest.xml combines both upstream manifests, removes system permissions and the test provider, scopes provider access to the app signature and registers HOME and DEFAULT. The OS handles Recents, system taskbar, gesture navigation and privileged transition animations.
* No LineageSettings provider, Quickstep feed, SystemUI plugins, private profile integration or privileged grid editor. Widget binding goes through Android consent. Availability of work profiles, suggestions and wallpaper tools depends on the system. Hiding apps in a launcher does not prevent opening them elsewhere.
* Settings use Android screen feature detection, AndroidX preferences and a native scrolling About activity. The source link points to the workspace fork. Its issue tracker was disabled during development, so Report an issue opens a shareable template. It sends nothing automatically.
* The supplied artwork is transcribed as an adaptive vector with a single-color themed layer. The launcher label is Unbound.

## Publishing updates

The About screen checks [this fork’s releases](https://github.com/thsnek/android_packages_apps_Trebuchet/releases) only when opened through Check for updates. Public releases and prereleases participate. Drafts are excluded. The app selects the largest compatible Android version code across pages. No account or background polling is required.

1. Increase versionCode for every release and set versionName to a three-part numeric version. Update the beta notes in About.kt and CHANGELOG.md.
2. Build a universal APK. Sign with the original private key, then run apksigner verify and test installation over the previous version.
3. Attach the signed file as `Unbound-0.1.0-3.apk` for this beta. The format is `Unbound-<versionName>-<versionCode>.apk`. Minimum SDK defaults to 31. Append `-minNN` before .apk if the SDK floor changes. Include release notes in the GitHub release body.
4. Confirm the GitHub API supplies the asset size, uploaded state and SHA-256 digest. The updater ignores missing digests and nonmatching names. It checks the digest, length, package, SDK floor, versions and signing certificates before handing the file to Android for final signature verification and confirmation. If prompted, allow installs from Unbound and tap Install update again.

Downloads stay in private cache. Leaving the update activity cancels unfinished work. A verified download can be reused after a fresh check. Successful replacement clears the update directory.

## Updating the port

Review Android.bp source groups and both manifests on each upstream merge. Keep the standalone manifest and dependency list in sync. Standalone support sources include iconloaderlib, Interpolators, contextual education and MSDL from [LineageOS frameworks/libs/systemui](https://github.com/LineageOS/android_frameworks_libs_systemui/tree/e2b0c39c352979b7ecc4ed8a3e10259d64d54bbd). The icon library shares the launcher R namespace and uses the launcher profile badge dimension. Minimal plugin interfaces and stats constants stand in for system-only components.

Review standalone/src/com/android/launcher3/Flags.java against aconfig and [bp1a release defaults](https://github.com/LineageOS/android_build_release/tree/21e962554fefc2ec742a238ad7bedf261bf1efec/aconfig/bp1a/com.android.launcher3). Platform integrations default off. Archive and generated preview features require API 35. Regenerate checked-in atom classes with protoc 25.5 when schemas change.

    protoc -Iprotos -Iprotos_overrides --java_out=lite:standalone/src protos/launcher_atom.proto protos_overrides/launcher_atom_extension.proto

## Attribution

The GitHub, LineageOS and Android marks use [Simple Icons v13](https://github.com/simple-icons/simple-icons/tree/13.0.0) vector paths under CC0. Trademarks belong to their owners. Unbound is an independent fork.

Trebuchet by LineageOS, Launcher3 and SystemUI by AOSP, and their contributors. See LICENSE (Apache 2.0), individual file headers and standalone/res/raw for license texts including Protocol Buffers. Upstream files retain their notices. The Google Feed jar in the upstream tree is excluded from Unbound.

## Historical checks on the first private build

Built with Gradle 8.9 and JDK 17. Release lint passes with one targeted ResAuto exception for the literal namespace used by AutoInstallsLayout in default_workspace XML. Android build-tools verified APK v3 signing and alignment. The Android 12 x86_64 AOSP emulator installed the signed build, resolved the HOME intent to Unbound after selection, displayed the workspace and About preferences, and resumed Launcher on Home.

Software emulation was slow enough to cause launch timeouts and system process restarts. No performance conclusions, physical-device tests, additional OS versions or vendor compatibility claims. Widgets, work profiles, backup/restore and notification access need further device testing. Run standalone/smoke-test.sh with a signed APK and one unlocked emulator for a basic regression check.

Android 12 fixes include using collectors and Kotlin list operations in place of Stream.toList(), avoiding String.isBlank() in restore and using a local back callback instead of requiring Android 14 interfaces during class loading. The non-Quickstep build uses normal back dispatch. Predictive back animations tied to Quickstep are unavailable.

Known test issue: the final build produced an Android “not responding” dialog during the settings/Home test. ActivityManager reported a 5011 ms wait for FocusEvent(hasFocus=false). Selecting Wait restored the workspace in the same process. Other system apps timed out too. The cause is unresolved. Treat the APK as a test build until responsiveness is verified on hardware.
