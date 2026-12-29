package com.android.launcher3.settings

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.android.launcher3.Custom
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.google.android.material.button.MaterialButton

/** Helpers for checking, requesting, and opening Unbound as the default Home app. */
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
        Toast.makeText(context, "Unable to open default launcher settings.", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Standard Android LAUNCHER entry point so PackageInstaller, App Info, and other launchers
 * can open Unbound directly. Opens Home immediately when already default, or shows the
 * Material 3 Expressive welcome setup screen when another launcher is active.
 */
class LauncherEntryActivity : Activity() {
    private var awaitingFallbackReturn = false
    private var hintView: TextView? = null

    override fun attachBaseContext(base: Context) = super.attachBaseContext(Custom.themed(base))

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
                    text = "You can set Unbound as your default launcher anytime in Home settings."
                    visibility = View.VISIBLE
                }
            }
        }
    }

    private fun buildWelcomeUi() {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
        }
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = group(true, true)
            setPadding(dp(28), dp(36), dp(28), dp(28))
        }

        card.addView(
            ImageView(this).apply {
                setImageResource(R.mipmap.unbound)
                contentDescription = getString(R.string.derived_app_name)
            },
            LinearLayout.LayoutParams(dp(96), dp(96)).apply {
                bottomMargin = dp(20)
            }
        )

        card.addView(
            TextView(this).apply {
                text = getString(R.string.derived_app_name)
                textSize = 28f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(getColor(R.color.ub_text))
                gravity = Gravity.CENTER
            },
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            }
        )

        card.addView(
            TextView(this).apply {
                text = "A fast, open-source home screen built on Trebuchet — lightweight, customizable, and free of ads or tracking."
                textSize = 15f
                setTextColor(getColor(R.color.ub_secondary))
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1.3f)
            },
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(28)
            }
        )

        card.addView(
            MaterialButton(this).apply {
                text = "Set as default launcher"
                isAllCaps = false
                textSize = 15f
                minimumHeight = dp(52)
                cornerRadius = dp(26)
                setOnClickListener {
                    val usedRole = DefaultLauncherHelper.requestDefaultLauncher(this@LauncherEntryActivity)
                    awaitingFallbackReturn = !usedRole
                }
            },
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            }
        )

        card.addView(
            MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = "Not now"
                isAllCaps = false
                textSize = 15f
                minimumHeight = dp(48)
                cornerRadius = dp(24)
                setTextColor(getColor(R.color.ub_accent))
                setOnClickListener {
                    startActivity(Intent(this@LauncherEntryActivity, SettingsActivity::class.java))
                    finish()
                }
            },
            LinearLayout.LayoutParams(-1, -2)
        )

        val hint = TextView(this).apply {
            textSize = 13f
            setTextColor(getColor(R.color.ub_secondary))
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(8), dp(16), dp(8), 0)
        }
        hintView = hint
        card.addView(hint, LinearLayout.LayoutParams(-1, -2))

        outer.addView(card, LinearLayout.LayoutParams(-1, -2))
        scroll.addView(outer, LinearLayout.LayoutParams(-1, -1))
        setContentView(scroll)
        SettingsUi.insets(this, scroll)
    }
}
