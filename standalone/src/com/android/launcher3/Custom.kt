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
    @JvmStatic fun iconRevision(c: Context) = prefs(c).getString("ub_icon_revision", "")

    /** Structural or theme change that requires recreating the Launcher activity. */
    fun changed(c: Context) {
        prefs(c).edit().putString("ub_revision", java.util.UUID.randomUUID().toString()).apply()
    }

    /** Global icon presentation change (icon pack or shape): evict custom icon cache and refresh in place. */
    fun iconsChanged(c: Context) {
        cache.evictAll()
        prefs(c).edit().putString("ub_icon_revision", java.util.UUID.randomUUID().toString()).apply()
    }

    /** Single-component label or icon override change: evict only matching entries and refresh in place. */
    fun itemChanged(c: Context, component: String) {
        val prefix = "$component/"
        val snapshot = cache.snapshot()
        for (k in snapshot.keys) {
            if (k.startsWith(prefix)) cache.remove(k)
        }
        prefs(c).edit().putString("ub_icon_revision", java.util.UUID.randomUUID().toString()).apply()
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
        val file = p.getString("ub_image_$component", null)
        return pack.isNotEmpty() || file != null || shape != "System"
    }

    @JvmStatic fun icon(view: BubbleTextView, info: ItemInfoWithIcon, original: FastBitmapDrawable): FastBitmapDrawable {
        if (info.bitmap.isLowRes) return original
        val component = key(info) ?: return original
        val c = view.context.applicationContext
        val p = prefs(c)
        val pack = p.getString("ub_pack", "") ?: ""
        val shape = p.getString("ub_shape", "System") ?: "System"
        val file = p.getString("ub_image_$component", null)
        if (pack.isEmpty() && file == null && shape == "System") return original
        val targetSize = InvariantDeviceProfile.INSTANCE.get(c).iconBitmapSize.coerceIn(96, 192)
        val id = "$component/$pack/$shape/${file.orEmpty()}/${info.bitmap.color}/${info.bitmap.flags}/$targetSize"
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
                renderIcon(c,component,pack,shape,image,fallback,targetSize)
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
    internal fun renderIcon(c: Context, component: String, pack: String, shape: String,
                            image: Bitmap?, fallback: Bitmap?, targetSize: Int): Bitmap {
        val icon = if (image == null) runCatching { packIcon(c, pack, component) }.getOrNull() else null
        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val box = RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat())
        if (shape != "System") {
            val radius = when (shape) {
                "Circle" -> targetSize / 2f
                "Rounded square" -> targetSize * 0.22f
                else -> 0f
            }
            canvas.clipPath(Path().apply { addRoundRect(box, radius, radius, Path.Direction.CW) })
            canvas.drawColor(Color.WHITE)
        }
        if (icon != null) {
            icon.setBounds(0, 0, targetSize, targetSize)
            icon.draw(canvas)
        } else {
            val src = image ?: fallback
            if (src != null && !src.isRecycled) {
                val drawableBitmap = if (src.config == Bitmap.Config.HARDWARE) {
                    src.copy(Bitmap.Config.ARGB_8888, false)
                } else src
                if (drawableBitmap != null) {
                    canvas.drawBitmap(drawableBitmap, null, box, Paint(Paint.FILTER_BITMAP_FLAG))
                    if (drawableBitmap !== src) drawableBitmap.recycle()
                }
            }
        }
        return out
    }
}
