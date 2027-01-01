package com.android.launcher3

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.android.launcher3.settings.SettingsActivity
import com.android.launcher3.views.OptionsPopupView

/** Opt-in global actions only. No window content, events, or gesture monitoring. */
class Gestures : AccessibilityService() {
    override fun onServiceConnected() { active = this }
    override fun onDestroy() { if (active === this) active = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    companion object {
        private var active: Gestures? = null
        @JvmStatic fun defaultUp(c: Context) = Custom.prefs(c).getString("ub_up", "App drawer") == "App drawer"

        @JvmStatic fun requiresAccessibility(action: String): Boolean =
            action in setOf("Lock screen", "Notifications", "Quick settings", "Recents")

        @JvmStatic fun run(home: Launcher, key: String): Boolean {
            val defaultVal = if (key == "ub_up") "App drawer" else "None"
            val value = Custom.prefs(home).getString(key, defaultVal) ?: defaultVal
            if (value == "None") return false
            try {
                when (value) {
                    "Open search" -> {
                        home.stateManager.goToState(LauncherState.ALL_APPS, false)
                        home.appsView.openGestureSearch()
                    }
                    "App drawer" -> home.stateManager.goToState(LauncherState.ALL_APPS)
                    "Home settings" -> home.startActivity(Intent(home, SettingsActivity::class.java))
                    "Widgets" -> com.android.launcher3.popup.WorkspaceLongPressOptions.openWidgetPicker(home)
                    "Lock screen", "Notifications", "Quick settings", "Recents" -> {
                        val action = when (value) {
                            "Lock screen" -> GLOBAL_ACTION_LOCK_SCREEN
                            "Notifications" -> GLOBAL_ACTION_NOTIFICATIONS
                            "Quick settings" -> GLOBAL_ACTION_QUICK_SETTINGS
                            else -> GLOBAL_ACTION_RECENTS
                        }
                        if (active?.performGlobalAction(action) != true) {
                            Toast.makeText(home, "Enable Unbound gestures in Accessibility", Toast.LENGTH_LONG).show()
                            home.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    }
                    else -> {
                        val component = ComponentName.unflattenFromString(value) ?: return false
                        home.startActivity(Intent.makeMainActivity(component))
                    }
                }
            } catch (_: RuntimeException) {
                Toast.makeText(home, R.string.activity_not_found, Toast.LENGTH_SHORT).show()
            }
            return true
        }
    }
}
