package com.android.launcher3

import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.Drawable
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

/** Standalone presentation overrides. Do not write modified labels or icons to Trebuchet's DB. */
object Custom {
    fun prefs(c: Context) = c.applicationContext.getSharedPreferences(LauncherFiles.SHARED_PREFERENCES_KEY, 0)
    @JvmStatic fun themed(c: Context): Context {
        val mode = when (c.getSharedPreferences(LauncherFiles.SHARED_PREFERENCES_KEY, 0).getString("ub_mode", "")) {
            "Light" -> Configuration.UI_MODE_NIGHT_NO
            "Dark" -> Configuration.UI_MODE_NIGHT_YES
            else -> return c
        }
        return c.createConfigurationContext(Configuration().apply { uiMode = mode })
    }
    @JvmStatic fun revision(c: Context) = prefs(c).getString("ub_revision", "")
    fun changed(c: Context) {
        cache.evictAll()
        prefs(c).edit().putString("ub_revision", java.util.UUID.randomUUID().toString()).apply()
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
    }
    @JvmStatic fun scrim(c: Context): Int {
        val color = Themes.getAttrColor(c, R.attr.allAppsScrimColor)
        val opacity = prefs(c).getInt("ub_alpha", -1)
        return if (opacity < 0) color else (color and 0xffffff) or ((opacity * 255 / 100) shl 24)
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

    private val cache = LruCache<String, Bitmap>(72)
    private val pending = mutableMapOf<String, MutableList<java.lang.ref.WeakReference<BubbleTextView>>>()
    private var packName = ""
    private val mappings = mutableMapOf<String, String>()

    // appfilter.xml is the common ADW/Nova icon pack format. Only read resources, never pack code.
    private fun packIcon(c: Context, pack: String, component: String): Drawable? {
        if (pack.isEmpty()) return null
        val res = c.packageManager.getResourcesForApplication(pack)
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
        val name = mappings[component] ?: return null
        return res.getDrawable(res.getIdentifier(name, "drawable", pack), null)
    }

    @JvmStatic fun icon(view: BubbleTextView, info: ItemInfoWithIcon, original: FastBitmapDrawable): FastBitmapDrawable {
        val component = key(info) ?: return original
        val c = view.context.applicationContext
        val p = prefs(c)
        val pack = p.getString("ub_pack", "")!!
        val shape = p.getString("ub_shape", "System")!!
        val file = p.getString("ub_image_$component", null)
        if (pack.isEmpty() && file == null && shape == "System") return original
        val id = "$component/$pack/$shape/$file/${info.bitmap.hashCode()}/${revision(c)}"
        cache.get(id)?.let { return FastBitmapDrawable(it).apply { setIsDisabled(info.isDisabled) } }
        if (pending.containsKey(id)) {
            pending[id]!!.add(java.lang.ref.WeakReference(view))
            return original
        }
        pending[id] = mutableListOf(java.lang.ref.WeakReference(view))
        val fallback = info.bitmap.icon
        Executors.UI_HELPER_EXECUTOR.execute {
            val result = runCatching {
                val image = file?.let { BitmapFactory.decodeFile(File(c.filesDir, it).path) }
                val icon = if (image == null) runCatching { packIcon(c, pack, component) }.getOrNull() else null
                val size = 192
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                val box = RectF(0f, 0f, size.toFloat(), size.toFloat())
                if (shape != "System") {
                    val radius = when (shape) { "Circle" -> 96f; "Rounded square" -> 42f; else -> 0f }
                    canvas.clipPath(Path().apply { addRoundRect(box, radius, radius, Path.Direction.CW) })
                    canvas.drawColor(Color.WHITE)
                }
                if (icon != null) {
                    icon.setBounds(0, 0, size, size)
                    icon.draw(canvas)
                } else canvas.drawBitmap(image ?: fallback, null, box, Paint(Paint.FILTER_BITMAP_FLAG))
                out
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
}
