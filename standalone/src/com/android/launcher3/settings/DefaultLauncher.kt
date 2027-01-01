package com.android.launcher3.settings

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import com.android.launcher3.Custom
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.settings.ui.UnboundExpressiveTheme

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
            }
        }
        Toast.makeText(context, "Unable to open default launcher settings.", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Standard Android LAUNCHER entry point. Opens Home immediately when already default,
 * or shows a clean Material 3 Expressive setup flow when another launcher is active.
 */
class LauncherEntryActivity : ComponentActivity() {
    private var awaitingFallbackReturn = false
    private var showHint by mutableStateOf(false)

    override fun attachBaseContext(base: Context) = super.attachBaseContext(Custom.themed(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (DefaultLauncherHelper.isDefaultLauncher(this)) {
            DefaultLauncherHelper.openHome(this)
            finish()
            return
        }
        setContent {
            UnboundExpressiveTheme {
                WelcomeExpressiveScreen(
                    appName = getString(R.string.derived_app_name),
                    showHint = showHint,
                    onSetDefault = {
                        val usedRole = DefaultLauncherHelper.requestDefaultLauncher(this)
                        awaitingFallbackReturn = !usedRole
                    },
                    onOpenSettings = {
                        startActivity(Intent(this, SettingsActivity::class.java))
                        finish()
                    },
                )
            }
        }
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
                showHint = true
            }
        }
    }
}

@Composable
private fun WelcomeExpressiveScreen(
    appName: String,
    showHint: Boolean,
    onSetDefault: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.unbound_mark),
                        contentDescription = appName,
                        modifier = Modifier.size(70.dp),
                    )
                }
                Spacer(Modifier.height(28.dp))
                Text(
                    text = appName,
                    style = MaterialTheme.typography.displaySmallEmphasized,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Set Unbound as your default home app to get started, or explore Home settings first.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 320.dp),
                )
                AnimatedVisibility(
                    visible = showHint,
                    enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                ) {
                    Text(
                        text = "You can switch your default launcher anytime from Home settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onSetDefault,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    Text("Set as default launcher", style = MaterialTheme.typography.titleSmallEmphasized)
                }
                FilledTonalButton(
                    onClick = onOpenSettings,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Text("Open Home settings", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}
