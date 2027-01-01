package com.android.launcher3.settings

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.*
import android.content.pm.LauncherApps
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.UserManager
import android.util.Base64
import android.widget.Toast
import androidx.preference.PreferenceFragmentCompat
import com.android.launcher3.*
import com.android.launcher3.model.DeviceGridState
import com.android.launcher3.model.ModelDbController
import com.android.launcher3.util.Executors
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/** Versioned, typed layout backup and lightweight customization presets. */
object Backup {
    private const val MAX = 16 * 1024 * 1024
    private val ints = Custom.INT_LIMITS + mapOf("ub_cols" to 2..12, "ub_rows" to 2..14, "ub_count" to 2..16)
    private val switches = Custom.BOOL_KEYS
    private val strings = Custom.STRING_KEYS
    private fun allowed(k: String) = k in ints || k in switches || k in strings ||
        k.startsWith("ub_label_") || k.startsWith("ub_image_")
    private fun allowedPreset(k: String) = (k in Custom.INT_LIMITS || k in switches || k in strings) &&
        k !in setOf("ub_cols", "ub_rows", "ub_count")
    private val columns = arrayOf("_id", "title", "intent", "container", "screen", "cellX", "cellY",
        "spanX", "spanY", "itemType", "appWidgetId", "appWidgetProvider", "profileId", "rank", "options")

    fun run(fragment: PreferenceFragmentCompat, uri: Uri, restore: Boolean) {
        val activity = fragment.activity
        run(fragment.requireContext(), uri, restore) { activity?.recreate() }
    }

    fun run(context: Context, uri: Uri, restore: Boolean, onRestored: (() -> Unit)? = null) {
        val c = context.applicationContext
        val app = LauncherAppState.getInstance(c)
        val profile = InvariantDeviceProfile.INSTANCE.get(c)
        Executors.MODEL_EXECUTOR.execute {
            val result = runCatching {
                val db = app.model.modelDbController
                if (restore) restore(c, db, uri)
                else {
                    export(c, db, uri, profile)
                    "Backup saved"
                }
            }
            Executors.MAIN_EXECUTOR.execute {
                if (restore && result.isSuccess) {
                    Custom.changed(c)
                    Custom.grid(c, profile)
                    DeviceGridState(profile).writeToPrefs(c)
                    profile.onConfigChanged()
                    app.model.forceReload("Backup")
                    onRestored?.invoke()
                }
                Toast.makeText(
                    c,
                    result.getOrElse { "Backup failed. Check the file and available storage." },
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    /** Export or import a lightweight customization preset (settings only, keeps user's workspace layout intact). */
    fun runPreset(context: Context, uri: Uri, importPreset: Boolean, onImported: (() -> Unit)? = null) {
        val c = context.applicationContext
        val profile = InvariantDeviceProfile.INSTANCE.get(c)
        Executors.UI_HELPER_EXECUTOR.execute {
            val result = runCatching {
                if (importPreset) importPreset(c, uri)
                else {
                    exportPreset(c, uri)
                    "Customization preset exported"
                }
            }
            Executors.MAIN_EXECUTOR.execute {
                if (importPreset && result.isSuccess) {
                    Custom.iconsChanged(c)
                    Custom.changed(c)
                    profile.onConfigChanged()
                    onImported?.invoke()
                }
                Toast.makeText(
                    c,
                    result.getOrElse { "Preset transfer failed. Check the file format." },
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun exportPreset(c: Context, uri: Uri) {
        val settings = JSONObject()
        Custom.prefs(c).all.filterKeys(::allowedPreset).forEach { (k, v) ->
            settings.put(k, v)
        }
        val payload = JSONObject()
            .put("unbound_preset", 1)
            .put("settings", settings)
            .toString(2)
            .toByteArray()
        require(payload.size <= MAX)
        requireNotNull(c.contentResolver.openOutputStream(uri, "wt")).use { it.write(payload) }
    }

    private fun importPreset(c: Context, uri: Uri): String {
        val raw = readBytes(c, uri)
        val root = JSONObject(raw.toString(Charsets.UTF_8))
        val isPreset = root.optInt("unbound_preset", 0) == 1
        val isBackup = root.optInt("unbound", 0) == 1
        require(isPreset || isBackup)
        val settings = root.getJSONObject("settings")
        val prefs = Custom.prefs(c)
        val edit = prefs.edit()
        var applied = 0
        for (k in settings.keys()) {
            if (!allowedPreset(k)) continue
            when {
                k in Custom.INT_LIMITS -> {
                    val value = settings.getInt(k)
                    if (value in Custom.INT_LIMITS.getValue(k)) {
                        edit.putInt(k, value)
                        applied++
                    }
                }
                k in switches -> {
                    edit.putBoolean(k, settings.getBoolean(k))
                    applied++
                }
                k in strings -> {
                    val value = settings.getString(k)
                    if (value.length <= 512) {
                        edit.putString(k, value)
                        applied++
                    }
                }
            }
        }
        check(edit.commit())
        return "Applied preset ($applied settings updated)"
    }

    private fun readBytes(c: Context, uri: Uri): ByteArray {
        val bytes = ByteArrayOutputStream()
        requireNotNull(c.contentResolver.openInputStream(uri)).use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                require(bytes.size() + n <= MAX)
                bytes.write(buf, 0, n)
            }
        }
        return bytes.toByteArray()
    }

    private fun export(c: Context, db: ModelDbController, uri: Uri, profile: InvariantDeviceProfile) {
        val settings = JSONObject()
        var bytes = 0
        Custom.prefs(c).all.filterKeys(::allowed).forEach { (k, v) ->
            if (k.startsWith("ub_image_")) {
                val f = File(c.filesDir, v.toString())
                if (f.isFile) {
                    bytes += f.length().toInt()
                    require(bytes < MAX / 2)
                    settings.put(k, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
                }
            } else settings.put(k, v)
        }
        settings.put("ub_cols", profile.numColumns).put("ub_rows", profile.numRows)
            .put("ub_count", profile.numDatabaseHotseatIcons)
        val records = JSONArray()
        db.query(columns, null, null, null).use { cursor ->
            while (cursor.moveToNext()) {
                val row = JSONObject()
                columns.forEachIndexed { i, k -> if (!cursor.isNull(i)) row.put(k, cursor.getString(i)) }
                records.put(row)
            }
        }
        val payload = JSONObject().put("unbound", 1).put("settings", settings).put("favorites", records)
            .toString().toByteArray()
        require(payload.size <= MAX)
        requireNotNull(c.contentResolver.openOutputStream(uri, "wt")).use { it.write(payload) }
    }

    private fun restore(c: Context, db: ModelDbController, uri: Uri): String {
        val root = JSONObject(readBytes(c, uri).toString(Charsets.UTF_8))
        require(root.getInt("unbound") == 1)
        val settings = root.getJSONObject("settings")
        val prefs = Custom.prefs(c)
        val edit = prefs.edit()
        prefs.all.keys.filter(::allowed).forEach { edit.remove(it) }
        for (k in settings.keys()) {
            if (!allowed(k)) continue
            when {
                k in ints -> edit.putInt(k, settings.getInt(k).also { require(it in ints.getValue(k)) })
                k in switches -> edit.putBoolean(k, settings.getBoolean(k))
                k.startsWith("ub_image_") -> {
                    val raw = Base64.decode(settings.getString(k), Base64.DEFAULT)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
                    require(bounds.outWidth == 192 && bounds.outHeight == 192 && bounds.outMimeType == "image/png")
                    val name = "icon-${UUID.randomUUID()}.png"
                    File(c.filesDir, name).writeBytes(raw)
                    edit.putString(k, name)
                }
                else -> edit.putString(k, settings.getString(k).also { require(it.length <= 512) })
            }
        }
        val x = settings.getInt("ub_cols")
        val y = settings.getInt("ub_rows")
        val dock = settings.getInt("ub_count")
        val records = root.getJSONArray("favorites")
        require(records.length() <= 5000)
        val users = c.getSystemService(UserManager::class.java)
        val launcher = c.getSystemService(LauncherApps::class.java)
        val widgets = AppWidgetManager.getInstance(c)
        val valid = mutableListOf<ContentValues>()
        for (i in 0 until records.length()) {
            val r = records.getJSONObject(i)
            val user = users.getUserForSerialNumber(r.getLong("profileId")) ?: continue
            val v = ContentValues()
            require(r.getInt("_id") in 1..100000000 && r.getInt("screen") in 0..1000000)
            for (k in columns) if (r.has(k) && !r.isNull(k)) v.put(k, r.getString(k))
            when (r.getInt("container")) {
                -100 -> require(r.getInt("cellX") in 0 until x && r.getInt("cellY") in 0 until y &&
                    r.getInt("spanX") in 1..(x - r.getInt("cellX")) && r.getInt("spanY") in 1..(y - r.getInt("cellY")))
                -101 -> require(r.getInt("screen") < dock)
                else -> require(r.getInt("container") > 0)
            }
            when (r.getInt("itemType")) {
                0 -> {
                    val component = Intent.parseUri(r.getString("intent"), 0).component ?: continue
                    if (!launcher.isActivityEnabled(component, user)) continue
                    v.put("intent", Intent.makeMainActivity(component).toUri(0))
                }
                2 -> v.remove("intent")
                4 -> {
                    val provider = ComponentName.unflattenFromString(r.getString("appWidgetProvider")) ?: continue
                    val widgetId = r.getInt("appWidgetId")
                    if (runCatching { widgets.getAppWidgetInfo(widgetId)?.provider }.getOrNull() != provider) {
                        if (runCatching { c.packageManager.getReceiverInfo(provider, 0) }.isFailure) continue
                        v.put("appWidgetId", -1)
                        v.put("restored", 1)
                    }
                    v.remove("intent")
                }
                6 -> {
                    val intent = Intent.parseUri(r.getString("intent"), 0)
                    val pkg = intent.`package` ?: continue
                    if (!launcher.isPackageEnabled(pkg, user) || intent.action != Intent.ACTION_MAIN) continue
                }
                else -> continue
            }
            valid.add(v)
        }
        require(valid.isNotEmpty() || records.length() == 0)
        db.newTransaction().use { tx ->
            tx.db.delete("favorites", null, null)
            for (values in valid) check(db.insert(values) >= 0)
            check(edit.commit())
            tx.commit()
        }
        return "Layout restored. Skipped ${records.length() - valid.size} unavailable items."
    }
}
