<!-- user-notes-start -->
# Unbound 0.1.1

Reliability, icon loading performance, setup polish, and updater improvements for Unbound.

## New features

- Added a **welcome setup screen** when opening Unbound while another launcher is active, using Android's native default home picker.
- Added a **Set as default launcher** option in Home settings whenever Unbound is not currently your default launcher.
- Added standard Android **Open** entry support after APK installation and from App Info or other launchers.

## Improvements

- Reuses valid cached icons immediately when returning to the launcher for faster app drawer loading and smoother resumes.
- Applies single-app icon, label, and icon pack changes in place without rebuilding the entire workspace.
- Redesigned updater release notes and the changelog with formatted Markdown sections and Material 3 Expressive styling.

## Bug fixes

- Fixed app drawer search reliability across all installed apps, custom labels, hidden app rules, and the **Open search** gesture.
- Fixed icons briefly appearing gray when returning from other apps or using custom icon shapes.
- Fixed startup and profile-loading crashes on stock Android 12–14 devices when running as a regular user-installed app.
- Fixed **Report issue** in About to open Unbound's GitHub issue creation page directly.
<!-- user-notes-end -->

---

# Unbound 0.1.0 · First public beta

Unbound is a standalone fork of LineageOS Trebuchet from LineageOS 22.2 (Android 15). It runs as a regular Home app without root or a custom ROM.

## New features

- Customize the grid, dock, app drawer, icons, labels and gestures. Open search directly from a swipe or double tap.
- Export and restore a local backup with the Android file picker.
- Search Home settings to jump to a control. Open About to check GitHub Releases and download signed updates with Android installation confirmation.

## Improvements

- Settings use wallpaper colors, grouped preferences, collapsing headers and consistent back buttons.
- About separates project and upstream attribution, current release notes and licenses.

## Bug fixes

- Drawer search matches any part of an app label regardless of case, without a five-result limit.
- Light and dark settings use the theme surface. Rounded feedback replaces the rectangular highlight on shortcuts.
- Notification access opens Android's listener page with a fallback to the listener list.
