package com.android.launcher3.settings.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.android.launcher3.settings.SettingsActivity

object SettingsComposeHost {
    @JvmStatic
    fun mount(activity: ComponentActivity, rootKey: String?) {
        val initial = when (rootKey) {
            "ub_appearance" -> SettingsRoute.APPEARANCE
            "ub_home" -> SettingsRoute.HOME
            "ub_dock" -> SettingsRoute.DOCK
            "ub_drawer" -> SettingsRoute.DRAWER
            "ub_icons" -> SettingsRoute.ICONS
            "ub_folders" -> SettingsRoute.FOLDERS
            "ub_gestures" -> SettingsRoute.GESTURES
            "ub_backup" -> SettingsRoute.BACKUP
            else -> SettingsRoute.ROOT
        }
        activity.setContent {
            UnboundExpressiveTheme {
                SettingsRootHost(
                    initialRoute = initial,
                    onFinish = { activity.finish() },
                )
            }
        }
    }
}
