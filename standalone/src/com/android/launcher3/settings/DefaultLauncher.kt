package com.android.launcher3.settings

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.fragment.app.Fragment
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors

/** Helpers for checking, requesting, and opening Unbound Core as the default Home app. */
object DefaultLauncherHelper {
    const val REQ_DEFAULT_LAUNCHER = 44

    @JvmStatic
    fun isDefaultLauncher(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == context.packageName
    }

    @JvmStatic
    fun openHome(context: Context) {
        val intent = Intent(context, Launcher::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        context.startActivity(intent)
    }

    private fun buildRequestIntent(context: Context): Pair<Intent, Boolean> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME) to true
            }
        }
        return Intent(Settings.ACTION_HOME_SETTINGS) to false
    }

    /** Returns true if RoleManager flow was started, false if fallback settings were opened. */
    @Suppress("DEPRECATION")
    fun requestDefaultLauncher(activity: Activity, requestCode: Int = REQ_DEFAULT_LAUNCHER): Boolean {
        val (intent, isRole) = buildRequestIntent(activity)
        return try {
            activity.startActivityForResult(intent, requestCode)
            isRole
        } catch (_: RuntimeException) {
            openHomeSettingsFallback(activity)
            false
        }
    }

    @Suppress("DEPRECATION")
    @JvmStatic
    fun requestDefaultLauncher(fragment: Fragment, requestCode: Int = REQ_DEFAULT_LAUNCHER): Boolean {
        val context = fragment.requireContext()
        val (intent, isRole) = buildRequestIntent(context)
        return try {
            fragment.startActivityForResult(intent, requestCode)
            isRole
        } catch (_: RuntimeException) {
            openHomeSettingsFallback(context)
            false
        }
    }

    private fun openHomeSettingsFallback(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
        )
        for (candidate in candidates) {
            try {
                context.startActivity(candidate)
                return
            } catch (_: RuntimeException) {
                // Try next fallback
            }
        }
        Toast.makeText(context, R.string.core_default_settings_unavailable, Toast.LENGTH_SHORT).show()
    }
}

/**
 * Standard Android LAUNCHER entry point so PackageInstaller, App Info, and other launchers
 * can open Unbound Core directly. Opens Home immediately when already default, or shows a
 * clean Material default-launcher setup flow when another launcher is active.
 */
class LauncherEntryActivity : Activity() {
    private var awaitingFallbackReturn = false
    private var hintView: TextView? = null

    private fun dp(n: Int): Int = (n * resources.displayMetrics.density + 0.5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (DefaultLauncherHelper.isDefaultLauncher(this)) {
            DefaultLauncherHelper.openHome(this)
            finish()
            return
        }
        buildWelcomeUi()
    }

    override fun onResume() {
        super.onResume()
        if (awaitingFallbackReturn) {
            awaitingFallbackReturn = false
            if (DefaultLauncherHelper.isDefaultLauncher(this)) {
                DefaultLauncherHelper.openHome(this)
                finish()
                return
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == DefaultLauncherHelper.REQ_DEFAULT_LAUNCHER) {
            if (DefaultLauncherHelper.isDefaultLauncher(this)) {
                DefaultLauncherHelper.openHome(this)
                finish()
            } else {
                hintView?.apply {
                    setText(R.string.core_welcome_hint)
                    visibility = View.VISIBLE
                }
            }
        }
    }

    private fun buildWelcomeUi() {
        val surfaceColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface, 0)
        val onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, 0)
        val onSurfaceVariant = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant, 0)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(surfaceColor)
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(32), dp(28), dp(32))
        }

        content.addView(
            ImageView(this).apply {
                setImageResource(R.drawable.ic_unbound_core_logo)
                contentDescription = getString(R.string.derived_app_name)
            },
            LinearLayout.LayoutParams(dp(88), dp(88)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(20)
            }
        )

        content.addView(
            TextView(this).apply {
                text = getString(R.string.derived_app_name)
                textSize = 26f
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                setTextColor(onSurface)
                gravity = Gravity.CENTER
            },
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            }
        )

        content.addView(
            TextView(this).apply {
                setText(R.string.core_welcome_description)
                textSize = 15f
                setTextColor(onSurfaceVariant)
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1.3f)
            },
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(32)
            }
        )

        content.addView(
            MaterialButton(this).apply {
                setText(R.string.core_set_default_launcher_title)
                isAllCaps = false
                textSize = 15f
                minimumHeight = dp(52)
                setOnClickListener {
                    val usedRole = DefaultLauncherHelper.requestDefaultLauncher(this@LauncherEntryActivity)
                    awaitingFallbackReturn = !usedRole
                }
            },
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            }
        )

        content.addView(
            MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                setText(R.string.core_welcome_not_now)
                isAllCaps = false
                textSize = 15f
                minimumHeight = dp(48)
                setOnClickListener {
                    startActivity(Intent(this@LauncherEntryActivity, SettingsActivity::class.java))
                    finish()
                }
            },
            LinearLayout.LayoutParams(-1, -2)
        )

        val hint = TextView(this).apply {
            textSize = 13f
            setTextColor(onSurfaceVariant)
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(8), dp(16), dp(8), 0)
        }
        hintView = hint
        content.addView(hint, LinearLayout.LayoutParams(-1, -2))

        scroll.addView(content, LinearLayout.LayoutParams(-1, -1))
        setContentView(scroll)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        val lightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) !=
            Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, scroll).apply {
            isAppearanceLightStatusBars = lightMode
            isAppearanceLightNavigationBars = lightMode
        }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
    }
}
