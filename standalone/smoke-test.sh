#!/bin/sh
# Use with one unlocked disposable emulator. Leaves the default Home choice unchanged.
set -eu
apk=${1:?Pass the path to the signed Unbound APK}
package=app.unbound.launcher
adb install -r "$apk"
adb shell cmd package query-activities --brief -a android.intent.action.MAIN \
    -c android.intent.category.HOME | grep -F "$package/com.android.launcher3.Launcher"
adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME \
    -n "$package/com.android.launcher3.Launcher"
sleep 5
adb shell dumpsys activity activities | grep -E "(topResumedActivity|mResumedActivity).*app.unbound.launcher/com.android.launcher3.Launcher"
adb shell am start -W -n "$package/com.android.launcher3.settings.SettingsActivity"
sleep 3
adb shell uiautomator dump /data/local/tmp/unbound.xml
adb shell cat /data/local/tmp/unbound.xml | grep -q 'Appearance'
adb shell pidof "$package"
