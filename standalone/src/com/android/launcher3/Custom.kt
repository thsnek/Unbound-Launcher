package com.android.launcher3

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Process
import android.util.LruCache
import android.util.Xml
import com.android.launcher3.icons.FastBitmapDrawable
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.ItemInfoWithIcon
import com.android.launcher3.util.Executors
import com.android.launcher3.util.Themes
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.util.UUID

/** Standalone presentation overrides & customization engine. Never writes modified labels/icons to Trebuchet's DB. */
object Custom {
    fun prefs(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences(LauncherFiles.SHARED_PREFERENCES_KEY, 0)

    data class AccentPreset(
        val id: String,
        val label: String,
        val seed: Int,
        val lightPrimary: Int,
        val darkPrimary: Int,
        val lightContainer: Int,
        val darkContainer: Int,
    )

    val ACCENT_PRESETS = listOf(
        AccentPreset("Violet", "Unbound Violet", 0xFF6B53C8.toInt(), 0xFF5D46B8.toInt(), 0xFFCDBDFF.toInt(), 0xFFE9DDFF.toInt(), 0xFF452E9E.toInt()),
        AccentPreset("Blue", "Ocean Blue", 0xFF1A65B8.toInt(), 0xFF155CA8.toInt(), 0xFFA4C9FF.toInt(), 0xFFD4E3FF.toInt(), 0xFF004787.toInt()),
        AccentPreset("Emerald", "Emerald", 0xFF1F7A53.toInt(), 0xFF146C46.toInt(), 0xFF8BD9AE.toInt(), 0xFFB8F2D0.toInt(), 0xFF005232.toInt()),
        AccentPreset("Amber", "Warm Amber", 0xFF9C5E00.toInt(), 0xFF8A5200.toInt(), 0xFFFFBA60.toInt(), 0xFFFFDDB7.toInt(), 0xFF693D00.toInt()),
        AccentPreset("Rose", "Petal Rose", 0xFFA83768.toInt(), 0xFF982A5B.toInt(), 0xFFFFB0CD.toInt(), 0xFFFFD8E6.toInt(), 0xFF7A1444.toInt()),
        AccentPreset("Teal", "Deep Teal", 0xFF006A6A.toInt(), 0xFF006A6A.toInt(), 0xFF7ED8D8.toInt(), 0xFFB2F0F0.toInt(), 0xFF004F4F.toInt()),
        AccentPreset("Crimson", "Crimson", 0xFFB3322E.toInt(), 0xFFA52925.toInt(), 0xFFFFB4AB.toInt(), 0xFFFFDAD6.toInt(), 0xFF841715.toInt()),
        AccentPreset("Slate", "Graphite Slate", 0xFF535E70.toInt(), 0xFF495466.toInt(), 0xFFBAC7DC.toInt(), 0xFFD8E3F8.toInt(), 0xFF333D4E.toInt()),
    )

    val GESTURE_KEYS = setOf("ub_up", "ub_down", "ub_double", "ub_pinch_in", "ub_pinch_out", "ub_two_up", "ub_two_down")

    val GESTURE_ACTIONS = listOf(
        "None",
        "App drawer",
        "Open search",
        "Notifications",
        "Quick settings",
        "Lock screen",
        "Home settings",
        "Widgets",
        "Recents",
        "Open app"
    )

    val ICON_SHAPES = listOf("System", "Circle", "Squircle", "Rounded square", "Teardrop", "Pebble", "Clover", "Square")
    val FOLDER_SHAPES = listOf("Circle", "Squircle", "Rounded square", "Pill", "Square")
    val FOLDER_BGS = listOf("Dynamic", "Tinted", "Dark", "Light", "Transparent")
    val FOLDER_PREVIEWS = listOf("Grid", "Fan", "Stacked", "Compact")
    val FOLDER_ANIMS = listOf("Spring", "Scale", "Fade", "Instant")
    val PAGE_INDICATORS = listOf("Pill", "Dots", "Line", "Hidden")
    val LABEL_COLORS = listOf("Auto", "White", "Dark", "Accent")
    val DOCK_BGS = listOf("None", "Dynamic", "Dark", "Light", "Accent")
    val DRAWER_BGS = listOf("Dynamic", "Dark", "Light", "AMOLED", "Accent")
    val DRAWER_SORTS = listOf("Name (A–Z)", "Name (Z–A)", "Recently installed", "Most updated")
    val DRAWER_SEARCH_STYLES = listOf("Pill", "Rounded", "Minimal")
    val DRAWER_ANIMS = listOf("Spring", "Slide", "Fade", "Scale", "Instant")
    val FONT_OPTIONS = listOf("System", "Sans", "Medium", "Condensed", "Light", "Serif", "Monospace")

    val INT_LIMITS: Map<String, IntRange> = mapOf(
        "ub_home_icon" to 65..115,
        "ub_home_spacing" to 0..20,
        "ub_home_text" to 75..120,
        "ub_padding" to 0..28,
        "ub_home_top_padding" to 0..32,
        "ub_dock_alpha" to 0..100,
        "ub_dock_radius" to 0..36,
        "ub_dock_height" to 80..125,
        "ub_dock_padding" to 0..24,
        "ub_columns" to 3..8,
        "ub_visible_rows" to 4..10,
        "ub_drawer_icon" to 65..115,
        "ub_drawer_text" to 75..120,
        "ub_alpha" to 0..100,
        "ub_drawer_blur" to 0..100,
        "ub_folder_cols" to 3..5,
        "ub_folder_rows" to 3..5,
        "ub_folder_label_size" to 75..125,
        "ub_surface_alpha" to 50..100,
        "ub_anim_speed" to 50..150,
    )

    val BOOL_KEYS = setOf(
        "ub_dock", "ub_dock_search", "ub_search", "ub_wallpaper_scroll", "ub_icon_mask",
        "ub_folder_label_show", "ub_dynamic_color", "ub_status_bar", "ub_reduced_motion",
        "themed_icons", "pref_workspace_lock", "pref_add_icon_to_home", "pref_allowRotation",
        "pref_drawer_show_labels", "pref_desktop_show_labels", "pref_allapps_themed_icons",
        "pref_drawer_open_keyboard"
    )

    val STRING_KEYS = GESTURE_KEYS + setOf(
        "ub_mode", "ub_accent", "ub_font", "ub_pack", "ub_shape", "ub_home_label_color",
        "ub_page_indicator", "ub_dock_bg", "ub_drawer_bg", "ub_drawer_sort",
        "ub_drawer_search_style", "ub_drawer_anim", "ub_folder_shape",
        "ub_folder_bg", "ub_folder_preview", "ub_folder_anim"
    )

    @Volatile private var cachedFontKey: String? = null
    @Volatile private var cachedTypeface: Typeface? = null

    @JvmStatic fun fontChoice(c: Context): String = prefs(c).getString("ub_font", "System") ?: "System"
    @JvmStatic fun customFontName(c: Context): String? = prefs(c).getString("ub_font_name", null)
    @JvmStatic fun hasCustomFont(c: Context): Boolean {
        val file = prefs(c).getString("ub_font_file", null) ?: return false
        return File(c.applicationContext.filesDir, file).isFile
    }

    fun clearFontCache() {
        cachedFontKey = null
        cachedTypeface = null
    }

    @JvmStatic fun typeface(c: Context): Typeface? {
        val p = prefs(c)
        val choice = p.getString("ub_font", "System") ?: "System"
        if (choice == "System") return null
        val fileName = p.getString("ub_font_file", null).orEmpty()
        val cacheKey = "$choice:$fileName"
        if (cachedFontKey == cacheKey) return cachedTypeface
        val tf = when (choice) {
            "Sans" -> Typeface.SANS_SERIF
            "Medium" -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            "Condensed" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
            "Light" -> Typeface.create("sans-serif-light", Typeface.NORMAL)
            "Serif" -> Typeface.SERIF
            "Monospace" -> Typeface.MONOSPACE
            "Custom" -> {
                val f = if (fileName.isNotEmpty()) File(c.applicationContext.filesDir, fileName) else null
                if (f != null && f.isFile) runCatching { Typeface.createFromFile(f) }.getOrNull() else null
            }
            else -> null
        }
        cachedFontKey = cacheKey
        cachedTypeface = tf
        return tf
    }

    @JvmStatic fun applyTypeface(view: android.widget.TextView?) {
        if (view == null) return
        val tf = typeface(view.context) ?: return
        val style = view.typeface?.style ?: Typeface.NORMAL
        view.setTypeface(tf, style)
    }

    @JvmStatic fun applyTypefaceTree(root: android.view.View?) {
        if (root == null) return
        val tf = typeface(root.context) ?: return
        fun walk(v: android.view.View) {
            if (v is android.widget.TextView) {
                val style = v.typeface?.style ?: Typeface.NORMAL
                v.setTypeface(tf, style)
            } else if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
        }
        walk(root)
    }

    fun importCustomFont(c: Context, uri: android.net.Uri, displayName: String?): Boolean {
        val app = c.applicationContext
        val tmp = File(app.cacheDir, "font-import-${UUID.randomUUID()}.ttf")
        return try {
            val maxBytes = 10 * 1024 * 1024
            requireNotNull(app.contentResolver.openInputStream(uri)).use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        require(total <= maxBytes)
                        out.write(buf, 0, n)
                    }
                    require(total > 64)
                }
            }
            // Validate font parses cleanly
            val parsed = Typeface.createFromFile(tmp)
            require(parsed != null)
            val targetName = "custom-font-${UUID.randomUUID()}.ttf"
            val target = File(app.filesDir, targetName)
            tmp.copyTo(target, overwrite = true)
            // Remove previous custom font file if any
            prefs(app).getString("ub_font_file", null)?.let { old ->
                if (old != targetName) File(app.filesDir, old).delete()
            }
            val cleanLabel = displayName?.substringAfterLast('/')?.substringBeforeLast('.')?.take(40)
                ?.takeIf { it.isNotBlank() } ?: "Custom font"
            prefs(app).edit()
                .putString("ub_font", "Custom")
                .putString("ub_font_file", targetName)
                .putString("ub_font_name", cleanLabel)
                .apply()
            clearFontCache()
            changed(app)
            true
        } catch (_: Throwable) {
            false
        } finally {
            tmp.delete()
        }
    }

    @JvmStatic fun isDark(c: Context): Boolean {
        return when (prefs(c).getString("ub_mode", "System")) {
            "Dark" -> true
            "Light" -> false
            else -> (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }

    @JvmStatic fun useDynamicColor(c: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && prefs(c).getBoolean("ub_dynamic_color", true)

    @JvmStatic fun accentPreset(c: Context): AccentPreset {
        val id = prefs(c).getString("ub_accent", "Violet") ?: "Violet"
        return ACCENT_PRESETS.firstOrNull { it.id == id } ?: ACCENT_PRESETS.first()
    }

    @JvmStatic fun accentColor(c: Context): Int {
        val dark = isDark(c)
        if (useDynamicColor(c)) {
            return runCatching {
                c.getColor(if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
            }.getOrElse {
                val preset = accentPreset(c)
                if (dark) preset.darkPrimary else preset.lightPrimary
            }
        }
        val preset = accentPreset(c)
        return if (dark) preset.darkPrimary else preset.lightPrimary
    }

    @JvmStatic fun accentContainerColor(c: Context): Int {
        val dark = isDark(c)
        if (useDynamicColor(c)) {
            return runCatching {
                c.getColor(if (dark) android.R.color.system_accent1_700 else android.R.color.system_accent1_100)
            }.getOrElse {
                val preset = accentPreset(c)
                if (dark) preset.darkContainer else preset.lightContainer
            }
        }
        val preset = accentPreset(c)
        return if (dark) preset.darkContainer else preset.lightContainer
    }

    @JvmStatic fun themed(c: Context): Context {
        val mode = when (c.getSharedPreferences(LauncherFiles.SHARED_PREFERENCES_KEY, 0).getString("ub_mode", "")) {
            "Light" -> Configuration.UI_MODE_NIGHT_NO
            "Dark" -> Configuration.UI_MODE_NIGHT_YES
            else -> return c
        }
        return c.createConfigurationContext(Configuration().apply { uiMode = mode })
    }

    @JvmStatic fun revision(c: Context) = prefs(c).getString("ub_revision", "")
    @JvmStatic fun iconRevision(c: Context) = prefs(c).getString("ub_icon_revision", "")

    /** Structural or theme change that requires recreating the Launcher activity. */
    fun changed(c: Context) {
        prefs(c).edit().putString("ub_revision", UUID.randomUUID().toString()).apply()
    }

    /** Global icon presentation change (icon pack, shape, or masking): evict custom icon cache and refresh in place. */
    fun iconsChanged(c: Context) {
        cache.evictAll()
        prefs(c).edit().putString("ub_icon_revision", UUID.randomUUID().toString()).apply()
    }

    /** Single-component label or icon override change: evict only matching entries and refresh in place. */
    fun itemChanged(c: Context, component: String) {
        val prefix = "$component/"
        val snapshot = cache.snapshot()
        for (k in snapshot.keys) {
            if (k.startsWith(prefix)) cache.remove(k)
        }
        prefs(c).edit().putString("ub_icon_revision", UUID.randomUUID().toString()).apply()
    }

    /** Reset all preferences belonging to a specific customization category. */
    fun resetCategory(c: Context, category: String) {
        val edit = prefs(c).edit()
        when (category) {
            "appearance" -> {
                prefs(c).getString("ub_font_file", null)?.let { File(c.applicationContext.filesDir, it).delete() }
                listOf("ub_mode", "ub_dynamic_color", "ub_accent", "ub_font", "ub_font_file", "ub_font_name",
                    "ub_surface_alpha", "ub_status_bar", "ub_anim_speed", "ub_reduced_motion").forEach(edit::remove)
                clearFontCache()
            }
            "home" -> {
                listOf("ub_cols", "ub_rows", "ub_home_icon", "ub_home_spacing", "ub_home_text",
                    "ub_home_label_color", "pref_desktop_show_labels", "ub_padding",
                    "ub_home_top_padding", "ub_page_indicator", "pref_workspace_lock",
                    "ub_wallpaper_scroll", "pref_add_icon_to_home", "pref_allowRotation").forEach(edit::remove)
            }
            "dock" -> {
                listOf("ub_dock", "ub_count", "ub_dock_bg", "ub_dock_alpha",
                    "ub_dock_radius", "ub_dock_height", "ub_dock_padding", "ub_dock_search").forEach(edit::remove)
            }
            "drawer" -> {
                listOf("ub_columns", "ub_visible_rows", "ub_drawer_bg", "ub_alpha", "ub_drawer_blur",
                    "ub_drawer_sort", "ub_search", "ub_drawer_search_style", "pref_drawer_open_keyboard",
                    "ub_drawer_icon", "ub_drawer_text", "pref_drawer_show_labels", "ub_drawer_anim").forEach(edit::remove)
            }
            "icons" -> {
                listOf("ub_pack", "ub_shape", "themed_icons", "pref_allapps_themed_icons", "ub_icon_mask").forEach(edit::remove)
            }
            "folders" -> {
                listOf("ub_folder_shape", "ub_folder_bg", "ub_folder_cols", "ub_folder_rows",
                    "ub_folder_preview", "ub_folder_anim", "ub_folder_label_show", "ub_folder_label_size").forEach(edit::remove)
            }
            "gestures" -> {
                GESTURE_KEYS.forEach(edit::remove)
            }
        }
        edit.apply()
        if (category == "icons") iconsChanged(c)
        if (category in setOf("home", "dock", "drawer", "folders")) {
            InvariantDeviceProfile.INSTANCE.get(c).onConfigChanged()
        }
        changed(c)
    }

    @JvmStatic fun grid(c: Context, idp: InvariantDeviceProfile) {
        val p = prefs(c)
        idp.numColumns = p.getInt("ub_cols", idp.numColumns)
        idp.numRows = p.getInt("ub_rows", idp.numRows)
        if (p.contains("ub_count")) {
            idp.numShownHotseatIcons = p.getInt("ub_count", 4)
            idp.numDatabaseHotseatIcons = idp.numShownHotseatIcons
        }
        if (p.contains("ub_columns")) {
            idp.numAllAppsColumns = p.getInt("ub_columns", 4)
            idp.numDatabaseAllAppsColumns = idp.numAllAppsColumns
        }
        if (p.contains("ub_folder_cols") && idp.numFolderColumns != null) {
            val cols = p.getInt("ub_folder_cols", 4).coerceIn(3, 5)
            for (i in idp.numFolderColumns.indices) idp.numFolderColumns[i] = cols
        }
        if (p.contains("ub_folder_rows") && idp.numFolderRows != null) {
            val rows = p.getInt("ub_folder_rows", 4).coerceIn(3, 5)
            for (i in idp.numFolderRows.indices) idp.numFolderRows[i] = rows
        }
    }

    @JvmStatic fun animationDuration(c: Context, baseDurationMs: Int): Int {
        val p = prefs(c)
        if (p.getBoolean("ub_reduced_motion", false)) {
            return (baseDurationMs * 0.35f).toInt().coerceAtLeast(1)
        }
        val scale = p.getInt("ub_anim_speed", 100).coerceIn(50, 150) / 100f
        return (baseDurationMs * scale).toInt().coerceAtLeast(1)
    }

    @JvmStatic fun isReducedMotion(c: Context): Boolean = prefs(c).getBoolean("ub_reduced_motion", false)
    @JvmStatic fun showStatusBar(c: Context): Boolean = prefs(c).getBoolean("ub_status_bar", true)
    @JvmStatic fun wallpaperScrollEnabled(c: Context): Boolean = prefs(c).getBoolean("ub_wallpaper_scroll", true)
    @JvmStatic fun pageIndicatorStyle(c: Context): String = prefs(c).getString("ub_page_indicator", "Pill") ?: "Pill"
    @JvmStatic fun drawerSortMode(c: Context): String = prefs(c).getString("ub_drawer_sort", "Name (A–Z)") ?: "Name (A–Z)"
    @JvmStatic fun drawerAnimation(c: Context): String = prefs(c).getString("ub_drawer_anim", "Spring") ?: "Spring"
    @JvmStatic fun drawerSearchStyle(c: Context): String = prefs(c).getString("ub_drawer_search_style", "Pill") ?: "Pill"
    @JvmStatic fun drawerBlurRadius(c: Context): Int = prefs(c).getInt("ub_drawer_blur", 0).coerceIn(0, 100)
    @JvmStatic fun folderShape(c: Context): String = prefs(c).getString("ub_folder_shape", "Circle") ?: "Circle"
    @JvmStatic fun folderBgStyle(c: Context): String = prefs(c).getString("ub_folder_bg", "Dynamic") ?: "Dynamic"
    @JvmStatic fun folderPreviewStyle(c: Context): String = prefs(c).getString("ub_folder_preview", "Grid") ?: "Grid"
    @JvmStatic fun folderAnimation(c: Context): String = prefs(c).getString("ub_folder_anim", "Spring") ?: "Spring"
    @JvmStatic fun folderShowLabel(c: Context): Boolean = prefs(c).getBoolean("ub_folder_label_show", true)
    @JvmStatic fun folderLabelScale(c: Context): Float = prefs(c).getInt("ub_folder_label_size", 100).coerceIn(75, 125) / 100f
    @JvmStatic fun dockSearchEnabled(c: Context): Boolean = prefs(c).getBoolean("ub_dock_search", false)

    @JvmStatic fun homeLabelColor(c: Context, defaultColor: Int): Int {
        return when (prefs(c).getString("ub_home_label_color", "Auto")) {
            "White" -> Color.WHITE
            "Dark" -> 0xFF1A1B1F.toInt()
            "Accent" -> accentColor(c)
            else -> defaultColor
        }
    }

    @JvmStatic fun scrim(c: Context): Int {
        val p = prefs(c)
        val bgStyle = p.getString("ub_drawer_bg", "Dynamic") ?: "Dynamic"
        val baseColor = when (bgStyle) {
            "AMOLED" -> 0xFF000000.toInt()
            "Dark" -> 0xFF141318.toInt()
            "Light" -> 0xFFF7F5FC.toInt()
            "Accent" -> {
                val dark = isDark(c)
                val accent = accentColor(c)
                blendColor(if (dark) 0xFF141318.toInt() else 0xFFF7F5FC.toInt(), accent, if (dark) 0.20f else 0.14f)
            }
            else -> Themes.getAttrColor(c, R.attr.allAppsScrimColor)
        }
        val surfaceAlpha = p.getInt("ub_surface_alpha", 100).coerceIn(50, 100)
        val drawerOpacity = p.getInt("ub_alpha", -1)
        val effectiveAlpha = if (drawerOpacity >= 0) {
            (drawerOpacity * surfaceAlpha / 100).coerceIn(0, 100)
        } else if (surfaceAlpha < 100) {
            surfaceAlpha
        } else {
            return if (bgStyle == "Dynamic") baseColor else (baseColor and 0xFFFFFF) or (0xF2 shl 24)
        }
        return (baseColor and 0xFFFFFF) or ((effectiveAlpha * 255 / 100) shl 24)
    }

    @JvmStatic fun folderBackgroundColor(c: Context, defaultColor: Int): Int {
        val dark = isDark(c)
        val alpha = prefs(c).getInt("ub_surface_alpha", 100).coerceIn(50, 100) * 255 / 100
        val base = when (folderBgStyle(c)) {
            "Transparent" -> return Color.TRANSPARENT
            "Dark" -> 0xFF1C1B22.toInt()
            "Light" -> 0xFFF6F2FA.toInt()
            "Tinted" -> blendColor(if (dark) 0xFF1E1C26.toInt() else 0xFFF5F0FA.toInt(), accentColor(c), if (dark) 0.28f else 0.22f)
            else -> defaultColor
        }
        if (folderBgStyle(c) == "Dynamic" && alpha >= 255) return defaultColor
        return (base and 0xFFFFFF) or (alpha shl 24)
    }

    @JvmStatic fun dockBackgroundDrawable(c: Context): Drawable? {
        val p = prefs(c)
        val style = p.getString("ub_dock_bg", "None") ?: "None"
        if (style == "None") return null
        val dark = isDark(c)
        val density = c.resources.displayMetrics.density
        val baseColor = when (style) {
            "Dark" -> 0xFF1A1920.toInt()
            "Light" -> 0xFFF7F4FC.toInt()
            "Accent" -> accentContainerColor(c)
            else -> if (dark) {
                runCatching { c.getColor(android.R.color.system_neutral1_800) }.getOrDefault(0xFF1E1D24.toInt())
            } else {
                runCatching { c.getColor(android.R.color.system_neutral1_50) }.getOrDefault(0xFFF6F3FA.toInt())
            }
        }
        val opacity = (p.getInt("ub_dock_alpha", 80).coerceIn(0, 100) * p.getInt("ub_surface_alpha", 100).coerceIn(50, 100)) / 100
        val argb = (baseColor and 0xFFFFFF) or ((opacity * 255 / 100) shl 24)
        val radiusPx = p.getInt("ub_dock_radius", 28).coerceIn(0, 36) * density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(argb)
        }
    }

    @JvmStatic fun blendColor(bg: Int, fg: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(bg) * inv + Color.red(fg) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(bg) * inv + Color.green(fg) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(bg) * inv + Color.blue(fg) * ratio).toInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }

    /** Builds a clean normalized clip Path for both adaptive icons and folder shapes. */
    @JvmStatic fun buildShapePath(shapeName: String, left: Float, top: Float, size: Float): Path {
        val path = Path()
        val box = RectF(left, top, left + size, top + size)
        val cx = left + size / 2f
        val cy = top + size / 2f
        val r = size / 2f
        when (shapeName) {
            "Circle" -> path.addOval(box, Path.Direction.CW)
            "Pill" -> path.addRoundRect(box, r, r, Path.Direction.CW)
            "Square" -> path.addRoundRect(box, size * 0.08f, size * 0.08f, Path.Direction.CW)
            "Rounded square" -> path.addRoundRect(box, size * 0.24f, size * 0.24f, Path.Direction.CW)
            "Squircle" -> {
                // Smooth superellipse approximation (n ~ 4)
                val k = r * 0.92f
                path.moveTo(cx, top)
                path.cubicTo(cx + k, top, left + size, cy - k, left + size, cy)
                path.cubicTo(left + size, cy + k, cx + k, top + size, cx, top + size)
                path.cubicTo(cx - k, top + size, left, cy + k, left, cy)
                path.cubicTo(left, cy - k, cx - k, top, cx, top)
                path.close()
            }
            "Teardrop" -> {
                val radii = floatArrayOf(r, r, r, r, size * 0.14f, size * 0.14f, r, r)
                path.addRoundRect(box, radii, Path.Direction.CW)
            }
            "Pebble" -> {
                val radii = floatArrayOf(
                    size * 0.44f, size * 0.40f,
                    size * 0.30f, size * 0.44f,
                    size * 0.42f, size * 0.32f,
                    size * 0.36f, size * 0.42f
                )
                path.addRoundRect(box, radii, Path.Direction.CW)
            }
            "Clover" -> {
                // Expressive 4-leaf clover silhouette
                val lobeR = size * 0.305f
                val d = size * 0.195f
                path.addCircle(cx - d, cy - d, lobeR, Path.Direction.CW)
                path.addCircle(cx + d, cy - d, lobeR, Path.Direction.CW)
                path.addCircle(cx - d, cy + d, lobeR, Path.Direction.CW)
                path.addCircle(cx + d, cy + d, lobeR, Path.Direction.CW)
                path.addRect(cx - d, cy - d, cx + d, cy + d, Path.Direction.CW)
            }
            else -> path.addOval(box, Path.Direction.CW)
        }
        return path
    }

    private fun key(info: ItemInfo): String? {
        if (info.itemType != LauncherSettings.Favorites.ITEM_TYPE_APPLICATION ||
            info.user != Process.myUserHandle()) return null
        return info.targetComponent?.flattenToString()
    }

    @JvmStatic fun label(c: Context, info: ItemInfo): CharSequence {
        val name = key(info)?.let { prefs(c).getString("ub_label_$it", null) }
        return name ?: info.title ?: ""
    }

    private val cacheSizeKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 16L).toInt().coerceIn(4096, 12288)
    private val cache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.allocationByteCount / 1024).coerceAtLeast(1)
    }
    private val pending = mutableMapOf<String, MutableList<java.lang.ref.WeakReference<BubbleTextView>>>()
    private val packLock = Any()
    private var packName = ""
    private val mappings = mutableMapOf<String, String>()

    // appfilter.xml is the common ADW/Nova icon pack format. Only read resources, never pack code.
    internal fun packIcon(c: Context, pack: String, component: String): Drawable? {
        if (pack.isEmpty()) return null
        val res = c.packageManager.getResourcesForApplication(pack)
        val drawableName = synchronized(packLock) {
            if (pack != packName) {
                mappings.clear()
                fun parse(parser: XmlPullParser) {
                    while (parser.next() != XmlPullParser.END_DOCUMENT && mappings.size < 50000) {
                        if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
                        val name = parser.getAttributeValue(null, "component") ?: continue
                        val id = parser.getAttributeValue(null, "drawable") ?: continue
                        mappings[name.removePrefix("ComponentInfo{").removeSuffix("}")] = id
                    }
                }
                val xml = res.getIdentifier("appfilter", "xml", pack)
                if (xml != 0) res.getXml(xml).use { parse(it) }
                else res.assets.open("appfilter.xml").use { stream ->
                    parse(Xml.newPullParser().apply { setInput(stream, "UTF-8") })
                }
                packName = pack
            }
            mappings[component]
        } ?: return null
        val drawableId = res.getIdentifier(drawableName, "drawable", pack)
        return if (drawableId != 0) res.getDrawable(drawableId, null) else null
    }

    @JvmStatic fun hasIconOverride(c: Context, info: ItemInfoWithIcon): Boolean {
        val component = key(info) ?: return false
        val p = prefs(c)
        val pack = p.getString("ub_pack", "") ?: ""
        val shape = p.getString("ub_shape", "System") ?: "System"
        val mask = p.getBoolean("ub_icon_mask", false)
        val file = p.getString("ub_image_$component", null)
        return pack.isNotEmpty() || file != null || shape != "System" || mask
    }

    @JvmStatic fun icon(view: BubbleTextView, info: ItemInfoWithIcon, original: FastBitmapDrawable): FastBitmapDrawable {
        if (info.bitmap.isLowRes) return original
        val component = key(info) ?: return original
        val c = view.context.applicationContext
        val p = prefs(c)
        val pack = p.getString("ub_pack", "") ?: ""
        val shape = p.getString("ub_shape", "System") ?: "System"
        val mask = p.getBoolean("ub_icon_mask", false)
        val file = p.getString("ub_image_$component", null)
        if (pack.isEmpty() && file == null && shape == "System" && !mask) return original
        val targetSize = InvariantDeviceProfile.INSTANCE.get(c).iconBitmapSize.coerceIn(96, 192)
        val id = "$component/$pack/$shape/$mask/${file.orEmpty()}/${info.bitmap.color}/${info.bitmap.flags}/$targetSize"
        cache.get(id)?.let { return FastBitmapDrawable(it).apply { isDisabled = info.isDisabled } }
        if (pending.containsKey(id)) {
            pending[id]!!.add(java.lang.ref.WeakReference(view))
            return original
        }
        pending[id] = mutableListOf(java.lang.ref.WeakReference(view))
        val fallback = info.bitmap.icon
        Executors.UI_HELPER_EXECUTOR.execute {
            val result = runCatching {
                val image = file?.let { BitmapFactory.decodeFile(File(c.filesDir, it).path) }
                renderIcon(c, component, pack, shape, image, fallback, targetSize, mask, info.bitmap.color)
            }.getOrNull()
            Executors.MAIN_EXECUTOR.execute {
                val waiting = pending.remove(id)
                if (result != null) {
                    cache.put(id, result)
                    waiting?.forEach { ref ->
                        val target = ref.get()
                        val item = target?.tag as? ItemInfoWithIcon
                        if (item != null && key(item) == component) target.applyIconAndLabel(item)
                    }
                }
            }
        }
        return original
    }

    // Editor previews use the same compositor as workspace and drawer icons.
    internal fun renderIcon(
        c: Context,
        component: String,
        pack: String,
        shape: String,
        image: Bitmap?,
        fallback: Bitmap?,
        targetSize: Int,
        autoMask: Boolean = prefs(c).getBoolean("ub_icon_mask", false),
        accentHint: Int = Color.WHITE
    ): Bitmap {
        val icon = if (image == null) runCatching { packIcon(c, pack, component) }.getOrNull() else null
        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val box = RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat())
        val effectiveShape = if (shape != "System") shape else if (autoMask) "Squircle" else "System"
        if (effectiveShape != "System") {
            canvas.clipPath(buildShapePath(effectiveShape, 0f, 0f, targetSize.toFloat()))
            val plateColor = if (autoMask && accentHint != 0) {
                blendColor(if (isDark(c)) 0xFF23222B.toInt() else 0xFFF4F1FA.toInt(), accentHint, 0.22f)
            } else {
                Color.WHITE
            }
            canvas.drawColor(plateColor)
        }
        val inset = if (autoMask && icon == null && image == null) targetSize * 0.10f else 0f
        val drawRect = RectF(inset, inset, targetSize - inset, targetSize - inset)
        if (icon != null) {
            icon.setBounds(drawRect.left.toInt(), drawRect.top.toInt(), drawRect.right.toInt(), drawRect.bottom.toInt())
            icon.draw(canvas)
        } else {
            val src = image ?: fallback
            if (src != null && !src.isRecycled) {
                val drawableBitmap = if (src.config == Bitmap.Config.HARDWARE) {
                    src.copy(Bitmap.Config.ARGB_8888, false)
                } else src
                if (drawableBitmap != null) {
                    canvas.drawBitmap(drawableBitmap, null, drawRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
                    if (drawableBitmap !== src) drawableBitmap.recycle()
                }
            }
        }
        return out
    }
}
