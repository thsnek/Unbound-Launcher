package com.android.launcher3

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

/** Opt-in global actions only. No window content, events, or gesture monitoring. */
class Gestures : AccessibilityService() {
    override fun onServiceConnected() { active = this }
    override fun onDestroy() { if (active === this) active = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    companion object {
        private var active: Gestures? = null
        @JvmStatic fun defaultUp(c: Context) = Custom.prefs(c).getString("ub_up", "App drawer") == "App drawer"
        @JvmStatic fun run(home: Launcher, key: String): Boolean {
            val value = Custom.prefs(home).getString(key, "None")!!
            if (value == "None") return false
            try {
                when (value) {
                    "Open search" -> {
                        home.stateManager.goToState(LauncherState.ALL_APPS, false)
                        home.appsView.openGestureSearch()
                    }
                    "App drawer" -> home.stateManager.goToState(LauncherState.ALL_APPS)
                    "Lock screen", "Notifications" -> {
                        val action = if (value == "Lock screen") GLOBAL_ACTION_LOCK_SCREEN else GLOBAL_ACTION_NOTIFICATIONS
                        if (active?.performGlobalAction(action) != true) {
                            Toast.makeText(home, "Enable Unbound gestures in Accessibility", Toast.LENGTH_LONG).show()
                            home.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    }
                    else -> home.startActivity(Intent.makeMainActivity(ComponentName.unflattenFromString(value) ?: return false))
                }
            } catch (_: RuntimeException) {
                Toast.makeText(home, R.string.activity_not_found, Toast.LENGTH_SHORT).show()
            }
            return true
        }
    }
}
