package com.android.launcher3.settings.ui

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import com.android.launcher3.Custom

/**
 * Generates a full harmonized Material 3 ColorScheme (including surface container tiers)
 * from an accent seed preset when wallpaper dynamic color is disabled.
 */
fun customColorScheme(preset: Custom.AccentPreset, dark: Boolean): ColorScheme {
    val seed = preset.seed
    fun mix(base: Int, tint: Int, ratio: Float): Color =
        Color(ColorUtils.blendARGB(base, tint, ratio))

    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed, hsl)
    val tertiaryHue = (hsl[0] + 60f) % 360f
    val tertiarySeed = ColorUtils.HSLToColor(floatArrayOf(tertiaryHue, (hsl[1] * 0.85f).coerceIn(0.25f, 0.75f), 0.45f))

    return if (dark) {
        val surface = mix(0xFF121116.toInt(), seed, 0.05f)
        darkColorScheme(
            primary = Color(preset.darkPrimary),
            onPrimary = mix(0xFF121116.toInt(), seed, 0.30f),
            primaryContainer = Color(preset.darkContainer),
            onPrimaryContainer = mix(0xFFFFFFFF.toInt(), seed, 0.14f),
            secondary = mix(0xFFCCC4DB.toInt(), seed, 0.22f),
            onSecondary = mix(0xFF1F1B2B.toInt(), seed, 0.25f),
            secondaryContainer = mix(0xFF332E41.toInt(), seed, 0.22f),
            onSecondaryContainer = mix(0xFFECE6F8.toInt(), seed, 0.15f),
            tertiary = mix(0xFFEFC0D8.toInt(), tertiarySeed, 0.35f),
            onTertiary = mix(0xFF2E1220.toInt(), tertiarySeed, 0.35f),
            tertiaryContainer = mix(0xFF4C283B.toInt(), tertiarySeed, 0.35f),
            onTertiaryContainer = mix(0xFFFFD8EC.toInt(), tertiarySeed, 0.20f),
            background = surface,
            onBackground = Color(0xFFE7E1EC),
            surface = surface,
            onSurface = Color(0xFFE7E1EC),
            surfaceVariant = mix(0xFF2A2733.toInt(), seed, 0.12f),
            onSurfaceVariant = Color(0xFFC9C3D1),
            surfaceContainerLowest = mix(0xFF0C0B10.toInt(), seed, 0.04f),
            surfaceContainerLow = mix(0xFF19181F.toInt(), seed, 0.06f),
            surfaceContainer = mix(0xFF1F1E26.toInt(), seed, 0.08f),
            surfaceContainerHigh = mix(0xFF282630.toInt(), seed, 0.10f),
            surfaceContainerHighest = mix(0xFF33303C.toInt(), seed, 0.12f),
            outline = Color(0xFF938D9C),
            outlineVariant = mix(0xFF474352.toInt(), seed, 0.12f),
        )
    } else {
        val surface = mix(0xFFFCF8FF.toInt(), seed, 0.03f)
        lightColorScheme(
            primary = Color(preset.lightPrimary),
            onPrimary = Color.White,
            primaryContainer = Color(preset.lightContainer),
            onPrimaryContainer = mix(0xFF1B1233.toInt(), seed, 0.38f),
            secondary = mix(0xFF5D576E.toInt(), seed, 0.22f),
            onSecondary = Color.White,
            secondaryContainer = mix(0xFFE8E0F4.toInt(), seed, 0.20f),
            onSecondaryContainer = mix(0xFF1E192B.toInt(), seed, 0.25f),
            tertiary = mix(0xFF7B4861.toInt(), tertiarySeed, 0.40f),
            onTertiary = Color.White,
            tertiaryContainer = mix(0xFFFFD8E9.toInt(), tertiarySeed, 0.25f),
            onTertiaryContainer = mix(0xFF310F22.toInt(), tertiarySeed, 0.40f),
            background = surface,
            onBackground = Color(0xFF1C1B20),
            surface = surface,
            onSurface = Color(0xFF1C1B20),
            surfaceVariant = mix(0xFFE7E1EE.toInt(), seed, 0.10f),
            onSurfaceVariant = Color(0xFF494552),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = mix(0xFFF6F2FA.toInt(), seed, 0.04f),
            surfaceContainer = mix(0xFFF0ECF6.toInt(), seed, 0.06f),
            surfaceContainerHigh = mix(0xFFEAE5F1.toInt(), seed, 0.08f),
            surfaceContainerHighest = mix(0xFFE4DFEC.toInt(), seed, 0.10f),
            outline = Color(0xFF7A7583),
            outlineVariant = mix(0xFFCAC4D3.toInt(), seed, 0.10f),
        )
    }
}

/**
 * Observes Unbound's SharedPreferences so every Compose UI screen reacts immediately
 * when any preference changes (theme, dynamic color, custom accent, reduced motion, etc.).
 */
@Composable
fun rememberPrefsTick(context: Context = LocalContext.current): Int {
    val prefs = remember(context) { Custom.prefs(context) }
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> tick++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return tick
}

/**
 * Genuine Material 3 Expressive root theme for all Unbound Compose surfaces.
 * Uses MaterialExpressiveTheme + MotionScheme.expressive() (respecting Reduced Motion),
 * wallpaper dynamic color or curated M3 tonal accent schemes, and edge-to-edge system bars.
 */
@Composable
fun UnboundExpressiveTheme(
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val tick = rememberPrefsTick(context)
    val prefs = remember(context) { Custom.prefs(context) }
    val systemDark = isSystemInDarkTheme()

    val darkTheme = remember(tick, systemDark) {
        when (prefs.getString("ub_mode", "System")) {
            "Dark" -> true
            "Light" -> false
            else -> systemDark
        }
    }
    val useDynamic = remember(tick) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && prefs.getBoolean("ub_dynamic_color", true)
    }
    val accentPreset = remember(tick) { Custom.accentPreset(context) }
    val reducedMotion = remember(tick) { prefs.getBoolean("ub_reduced_motion", false) }

    val colorScheme = remember(darkTheme, useDynamic, accentPreset, context) {
        if (useDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            customColorScheme(accentPreset, darkTheme)
        }
    }

    val motionScheme = remember(reducedMotion) {
        if (reducedMotion) MotionScheme.standard() else MotionScheme.expressive()
    }

    val fontKey = remember(tick) {
        "${prefs.getString("ub_font", "System")}:${prefs.getString("ub_font_file", "")}"
    }
    val typography = remember(fontKey, context) {
        val tf = Custom.typeface(context)
        if (tf == null) {
            Typography()
        } else {
            val ff = androidx.compose.ui.text.font.FontFamily(tf)
            val base = Typography()
            Typography(
                displayLarge = base.displayLarge.copy(fontFamily = ff),
                displayMedium = base.displayMedium.copy(fontFamily = ff),
                displaySmall = base.displaySmall.copy(fontFamily = ff),
                headlineLarge = base.headlineLarge.copy(fontFamily = ff),
                headlineMedium = base.headlineMedium.copy(fontFamily = ff),
                headlineSmall = base.headlineSmall.copy(fontFamily = ff),
                titleLarge = base.titleLarge.copy(fontFamily = ff),
                titleMedium = base.titleMedium.copy(fontFamily = ff),
                titleSmall = base.titleSmall.copy(fontFamily = ff),
                bodyLarge = base.bodyLarge.copy(fontFamily = ff),
                bodyMedium = base.bodyMedium.copy(fontFamily = ff),
                bodySmall = base.bodySmall.copy(fontFamily = ff),
                labelLarge = base.labelLarge.copy(fontFamily = ff),
                labelMedium = base.labelMedium.copy(fontFamily = ff),
                labelSmall = base.labelSmall.copy(fontFamily = ff),
                displayLargeEmphasized = base.displayLargeEmphasized.copy(fontFamily = ff),
                displayMediumEmphasized = base.displayMediumEmphasized.copy(fontFamily = ff),
                displaySmallEmphasized = base.displaySmallEmphasized.copy(fontFamily = ff),
                headlineLargeEmphasized = base.headlineLargeEmphasized.copy(fontFamily = ff),
                headlineMediumEmphasized = base.headlineMediumEmphasized.copy(fontFamily = ff),
                headlineSmallEmphasized = base.headlineSmallEmphasized.copy(fontFamily = ff),
                titleLargeEmphasized = base.titleLargeEmphasized.copy(fontFamily = ff),
                titleMediumEmphasized = base.titleMediumEmphasized.copy(fontFamily = ff),
                titleSmallEmphasized = base.titleSmallEmphasized.copy(fontFamily = ff),
                bodyLargeEmphasized = base.bodyLargeEmphasized.copy(fontFamily = ff),
                bodyMediumEmphasized = base.bodyMediumEmphasized.copy(fontFamily = ff),
                bodySmallEmphasized = base.bodySmallEmphasized.copy(fontFamily = ff),
                labelLargeEmphasized = base.labelLargeEmphasized.copy(fontFamily = ff),
                labelMediumEmphasized = base.labelMediumEmphasized.copy(fontFamily = ff),
                labelSmallEmphasized = base.labelSmallEmphasized.copy(fontFamily = ff),
            )
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            window.statusBarColor = AndroidColor.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = AndroidColor.TRANSPARENT
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = motionScheme,
        typography = typography,
        content = content,
    )
}
