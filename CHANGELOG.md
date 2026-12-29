# Unbound 0.1.0 · First public beta

Unbound is a standalone fork of LineageOS Trebuchet from LineageOS 22.2 (Android 15). It runs as a regular Home app without root or a custom ROM. Please treat this as a beta. Device coverage is limited.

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
- Notification access opens Android’s listener page with a fallback to the listener list.

## Upgrading from a private build

The public release numbering starts at 0.1.0. Android uses version code 3, higher than the private 1.0.0 and 1.1.0 builds. Install over the existing app to preserve data. Do not uninstall first.

## Usage notes

- Appearance offers system, light and dark modes, themed icons, shape options, compatible appfilter.xml packs and personal app labels or local images. Choose an app under App icons and labels. Save a label and select an image separately. Reset clears both. Pack and image overrides use the personal profile to avoid removing work badges. Apps without a matching icon fall back to their installed artwork. Shapes mask the displayed artwork and cannot recover pixels removed by a publisher's own mask.
- Change the workspace columns and rows, side padding, dock count and visibility. Move items out of cells before shrinking a layout. Hiding the dock keeps its contents. Home and drawer icon sizes, text sizes and label visibility are independent. Drawer rows are a target constrained by content height and insets. The drawer remains scrollable.
- On empty Home space, assign swipe up, swipe down and double tap. Keep swipe up set to App drawer for Trebuchet's interactive transition. If you change it, assign the drawer to another gesture for convenient access. Notification expansion and screen lock use an optional Accessibility service. Enable Unbound gestures in system Accessibility only for these actions. It requests no window content and monitors no app events. Android or device policy can restrict this permission. An action can also open a selected installed app.
- Changes are saved in Trebuchet's preference file. Changes affecting view construction refresh the launcher activity when returning Home. Gesture assignments are read at use time.

## Backup scope

Use Backup and restore to save a JSON document with Android's file picker. It contains layout items, app identifiers, appearance settings, custom labels and local icon images. Keep it private. Only import your own backups. Import replaces the current layout after confirmation. Export the current layout first. A 16 MiB file limit protects memory.

Restoration uses Trebuchet's model thread and a database transaction. Unavailable apps, unsupported item types and absent profiles can be skipped. Matching widget bindings may be reused. Other widgets may require binding or configuration again. Android controls shortcut availability, widget host grants, profile access and permissions. Installed apps, icon pack files, hidden/protected app rules, permissions, widget provider data and wallpaper are not included. Install missing icon packs separately.

## Platform limits

Trebuchet's non-Quickstep build leaves Recents, system taskbar, privileged overview transitions and system gesture navigation to Android. The launcher cannot lock the device or expand the notification shade without an approved system facility. No root or custom ROM is required.
