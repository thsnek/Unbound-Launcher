package com.android.launcher3.settings

import android.app.Activity
import android.content.*
import android.content.pm.LauncherApps
import android.graphics.*
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Process
import android.view.*
import android.widget.*
import androidx.core.view.WindowCompat
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroupAdapter
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import androidx.recyclerview.widget.RecyclerView
import com.android.launcher3.*
import com.android.launcher3.model.DeviceGridState
import com.android.launcher3.util.Executors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import java.io.File

class SettingsUi(private val fragment: PreferenceFragmentCompat) {
    private val a get() = fragment.requireActivity()
    private val prefs get() = Custom.prefs(a)
    private val profile get() = InvariantDeviceProfile.INSTANCE.get(a)
    private fun dialog(title: CharSequence) = MaterialAlertDialogBuilder(a).setTitle(title)
    private fun message(text: String) = Toast.makeText(a,text,Toast.LENGTH_LONG).show()
    private fun changed() = Custom.changed(a)
    private fun save(key: String, value: String) {
        prefs.edit().putString(key,value).apply()
        when (key) {
            in gestures -> Unit
            "ub_pack", "ub_shape" -> Custom.iconsChanged(a)
            else -> changed()
        }
        fragment.findPreference<Preference>(key)?.let { summary(it) }
        if (key == "ub_mode") a.recreate()
    }

    companion object {
        val gestures = setOf("ub_up","ub_down","ub_double")
        val limits = mapOf("ub_home_icon" to 65..115, "ub_drawer_icon" to 65..115,
            "ub_home_text" to 75..120, "ub_drawer_text" to 75..120,
            "ub_padding" to 0..28, "ub_visible_rows" to 4..10, "ub_columns" to 3..8, "ub_alpha" to 0..100)
        private val sections = mapOf(
            "ub_default_launcher" to R.drawable.ub_home,
            "ub_home" to R.drawable.ub_home,"ub_drawer" to R.drawable.ub_drawer,
            "ub_appearance" to R.drawable.ub_appearance,"ub_gestures" to R.drawable.ub_gestures,
            "ub_backup" to R.drawable.ub_backup,"ub_about" to R.drawable.ub_about)
        @JvmStatic fun insets(activity: Activity, root: View) {
            WindowCompat.setDecorFitsSystemWindows(activity.window,false)
            val light = activity.resources.configuration.uiMode and 48 == 16
            WindowCompat.getInsetsController(activity.window,root).apply {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
            root.setBackgroundColor(activity.getColor(R.color.ub_surface))
            root.setOnApplyWindowInsetsListener { v, w ->
                val i = w.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(i.left,i.top,i.right,i.bottom)
                WindowInsets.CONSUMED
            }
        }
        @JvmStatic fun decorate(list: RecyclerView) {
            val c = list.context
            list.setPadding(c.dp(14),c.dp(8),c.dp(14),c.dp(20))
            list.clipToPadding = false
            list.addItemDecoration(object: RecyclerView.ItemDecoration() {
                override fun getItemOffsets(out: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
                    val i = parent.getChildAdapterPosition(view)
                    out.bottom = c.dp(3)
                    val adapter = parent.adapter as? PreferenceGroupAdapter ?: return
                    fun heading(index: Int) = index !in 0 until adapter.itemCount ||
                        adapter.getItem(index) is PreferenceCategory
                    if (heading(i)) {
                        view.background = null
                        view.minimumHeight = c.dp(40)
                        return
                    }
                    val mask = c.group(heading(i-1),heading(i+1))
                    view.background = c.feedback(mask)
                    view.minimumHeight = c.dp(64)
                }
            })
        }
    }

    private fun initial(k: String) = when(k) {
        "ub_visible_rows" -> profile.getDeviceProfile(a).maxAllAppsRowCount.coerceIn(4,10)
        "ub_columns" -> profile.numAllAppsColumns
        "ub_padding" -> 0
        else -> 100
    }
    private fun display(k: String, n: Int) = when(k) {
        "ub_columns","ub_visible_rows" -> "$n"
        "ub_padding" -> "$n dp"
        else -> "$n%"
    }
    private fun summary(p: Preference) {
        val k = p.key
        p.summary = when(k) {
            in limits -> display(k,prefs.getInt(k,initial(k)))
            "ub_grid" -> "${profile.numColumns} × ${profile.numRows}"
            "ub_count" -> profile.numShownHotseatIcons.toString()
            "ub_mode","ub_shape" -> prefs.getString(k,"System")
            "ub_pack" -> runCatching { a.packageManager.getApplicationLabel(
                a.packageManager.getApplicationInfo(prefs.getString(k,"")!!,0)) }.getOrDefault("System")
            in gestures -> {
                val value = prefs.getString(k,if (k == "ub_up") "App drawer" else "None")!!
                ComponentName.unflattenFromString(value)?.let {
                    runCatching { a.packageManager.getActivityInfo(it,0).loadLabel(a.packageManager) }.getOrDefault("App unavailable")
                } ?: value
            }
            else -> return
        }
    }
    fun groupPreferences() {
        val screen = fragment.preferenceScreen
        val groups = mapOf("ub_mode" to "Display", "ub_pack" to "Icons", "ub_grid" to "Layout",
            "ub_dock" to "Dock", "pref_workspace_lock" to "Home behavior", "ub_columns" to "Grid",
            "ub_drawer_icon" to "Icons and labels", "ub_alpha" to "Drawer and search",
            "pref_trust_apps" to "Apps", "ub_up" to "On empty home space",
            "ub_export" to "Local backups")
        val items = List(screen.preferenceCount) { screen.getPreference(it) }
        if (items.any { it is PreferenceCategory }) return
        items.forEachIndexed { index, p ->
            p.order = index*2+1
            groups[p.key]?.let { label ->
                screen.addPreference(PreferenceCategory(a).apply {
                    title = label
                    order = index*2
                    isIconSpaceReserved = false
                })
            }
        }
    }

    fun bind(p: Preference) {
        p.isSingleLineTitle = false
        val k = p.key
        sections[k]?.let { p.setIcon(it) }
        when (k) {
            "ub_default_launcher" -> p.summary = "Make Unbound your Home app"
            "ub_appearance" -> p.summary = "Theme, icon packs, labels and notification dots"
            "ub_home" -> p.summary = "Grid, spacing, dock and layout lock"
            "ub_drawer" -> p.summary = "Rows, search, opacity and hidden apps"
            "ub_gestures" -> p.summary = "Swipe up, swipe down and double tap"
            "ub_backup" -> p.summary = "Save or restore your layout and settings"
            "ub_about" -> p.summary = "Version, updates and licenses"
        }
        if (p is SwitchPreferenceCompat) {
            if (k == "pref_drawer_open_keyboard") p.isEnabled = prefs.getBoolean("ub_search",true)
            p.setOnPreferenceChangeListener { _, value ->
                if (k == "ub_search") fragment.findPreference<Preference>("pref_drawer_open_keyboard")?.isEnabled = value == true
                if (k in setOf("ub_dock","themed_icons","pref_desktop_show_labels",
                    "pref_drawer_show_labels","pref_allapps_themed_icons")) changed()
                true
            }
            return
        }
        if (!k.startsWith("ub_")) return
        summary(p)
        p.setOnPreferenceClickListener {
            when(k) {
                "ub_default_launcher" -> DefaultLauncherHelper.requestDefaultLauncher(
                    fragment, DefaultLauncherHelper.REQ_DEFAULT_LAUNCHER
                )
                "ub_about" -> a.startActivity(Intent(a,About::class.java))
                "ub_mode" -> options(p, listOf("System","Light","Dark"))
                "ub_shape" -> options(p,listOf("System","Circle","Rounded square","Square"))
                "ub_edit" -> apps { component, label -> edit(component,label) }
                "ub_pack" -> packs(p)
                "ub_grid","ub_count" -> grid(p)
                in limits -> slider(p)
                in gestures -> options(p,listOf("None","App drawer","Open search","Notifications","Lock screen","Open app"))
                "ub_export" -> pick(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                    .putExtra(Intent.EXTRA_TITLE,"Unbound.json"), 42)
                "ub_import" -> pick(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"),43)
                else -> return@setOnPreferenceClickListener false
            }
            true
        }
    }

    fun onDefaultLauncherResult() {
        syncDefaultLauncherPreference()
        if (DefaultLauncherHelper.isDefaultLauncher(a)) {
            DefaultLauncherHelper.openHome(a)
            a.finish()
        }
    }

    fun syncDefaultLauncherPreference() {
        val pref = fragment.findPreference<Preference>("ub_default_launcher") ?: return
        pref.isVisible = !DefaultLauncherHelper.isDefaultLauncher(a)
    }
    private fun pick(intent: Intent, code: Int) {
        try { fragment.startActivityForResult(intent.addCategory(Intent.CATEGORY_OPENABLE),code) }
        catch (_: ActivityNotFoundException) { message("No file picker available") }
    }
    private fun options(p: Preference, values: List<String>) {
        val selected = prefs.getString(p.key,when(p.key) { "ub_up" -> "App drawer"; in gestures -> "None"; else -> "System" })
        dialog(p.title!!).setSingleChoiceItems(values.toTypedArray(),values.indexOf(if (selected?.contains("/") == true) "Open app" else selected)) { d,i ->
            d.dismiss()
            val value = values[i]
            if (value == "Open app") apps { component,_ -> save(p.key,component) }
            else if (value == "Lock screen" || value == "Notifications") {
                dialog(value).setMessage(R.string.ub_service_info).setPositiveButton("Use action") { _,_ -> save(p.key,value) }
                    .setNegativeButton(android.R.string.cancel,null).show()
            } else save(p.key,value)
        }.show()
    }
    private fun slider(p: Preference) {
        val k = p.key
        val range = limits.getValue(k)
        val current = prefs.getInt(k,initial(k)).coerceIn(range)
        val content = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(a.dp(24),a.dp(12),a.dp(24),0) }
        val value = TextView(a).apply { text = display(k,current); gravity = Gravity.CENTER }
        val slider = Slider(a).apply {
            valueFrom = range.first.toFloat()
            valueTo = range.last.toFloat()
            stepSize = 1f
            this.value = current.toFloat()
            contentDescription = p.title
            addOnChangeListener { _,n,_ -> value.text = display(k,n.toInt()) }
        }
        content.addView(value)
        content.addView(slider)
        dialog(p.title!!).setView(content).setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(android.R.string.ok) { _,_ ->
                prefs.edit().putInt(k,slider.value.toInt()).apply()
                if (k in setOf("ub_columns","ub_visible_rows","ub_padding")) profile.onConfigChanged(a.applicationContext)
                changed()
                summary(p)
            }.show()
    }

    // Only resize the current layout if every existing cell, folder and widget still fits.
    private fun grid(p: Preference) {
        val dock = p.key == "ub_count"
        val box = LinearLayout(a).apply { gravity = Gravity.CENTER }
        fun wheel(name: String, now: Int, low: Int, high: Int) = NumberPicker(a).apply {
            minValue = minOf(low,now)
            maxValue = maxOf(high,now)
            value = now
            contentDescription = name
            wrapSelectorWheel = false
            box.addView(this,a.dp(96),-2)
        }
        val cols = if (dock) wheel("Dock icons",profile.numDatabaseHotseatIcons,3,7) else wheel("Columns",profile.numColumns,3,7)
        val rows = if (dock) null else wheel("Rows",profile.numRows,4,9)
        dialog(if (dock) "Dock icons" else "Columns × rows").setView(box)
            .setNegativeButton(android.R.string.cancel,null).setPositiveButton("Apply") { _,_ ->
                val x = if (dock) profile.numColumns else cols.value
                val y = rows?.value ?: profile.numRows
                val n = if (dock) cols.value else profile.numDatabaseHotseatIcons
                val app = LauncherAppState.getInstance(a)
                Executors.MODEL_EXECUTOR.execute {
                    val fits = runCatching {
                        app.model.modelDbController.query("favorites",arrayOf("_id"),
                            "(container=-100 AND (cellX+spanX>? OR cellY+spanY>?)) OR (container=-101 AND screen>=?)",
                            arrayOf("$x","$y","$n"),null).use { !it.moveToFirst() }
                    }.getOrDefault(false)
                    Executors.MAIN_EXECUTOR.execute {
                        if (!fragment.isAdded) return@execute
                        if (!fits) message("Move items out of the removed cells first.")
                        else {
                            prefs.edit().putInt("ub_cols",x).putInt("ub_rows",y).putInt("ub_count",n).apply()
                            DeviceGridState(x,y,n,profile.deviceType,profile.dbFile).writeToPrefs(a.applicationContext)
                            profile.onConfigChanged(a.applicationContext)
                            changed()
                            summary(p)
                        }
                    }
                }
            }.show()
    }
    private fun apps(next: (String,String) -> Unit) {
        val c = a.applicationContext
        Executors.UI_HELPER_EXECUTOR.execute {
            val filter = com.android.launcher3.lineage.trust.HiddenAppsFilter(c)
            val items = c.getSystemService(LauncherApps::class.java).getActivityList(null,Process.myUserHandle())
                .filter { filter.shouldShowApp(it.componentName) }.map { it.componentName.flattenToString() to it.label.toString() }
                .sortedBy { it.second.lowercase() }
            Executors.MAIN_EXECUTOR.execute {
                if (fragment.isAdded) dialog("Choose an app").setItems(items.map { it.second }.toTypedArray()) { _,i ->
                    next(items[i].first,items[i].second)
                }.show()
            }
        }
    }
    private fun edit(component: String, label: String) {
        val k = "ub_label_$component"
        val image = "ub_image_$component"
        val input = EditText(a).apply {
            hint = label
            setSingleLine()
            setText(prefs.getString(k,""))
            filters = arrayOf(android.text.InputFilter.LengthFilter(80))
        }
        dialog(label).setView(input).setPositiveButton("Save label") { _,_ ->
            prefs.edit().putString(k,input.text.toString().trim().ifBlank { null }).apply()
            Custom.itemChanged(a, component)
        }.setNeutralButton("Choose image") { _,_ ->
            prefs.edit().putString("pending_icon",component).apply()
            pick(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*"),41)
        }.setNegativeButton("Reset") { _,_ ->
            prefs.edit().remove(k).remove(image).apply()
            Custom.itemChanged(a, component)
        }.show()
    }
    private fun packs(p: Preference) {
        val pm = a.packageManager
        val entries = listOf("org.adw.launcher.THEMES","com.novalauncher.THEME","com.anddoes.launcher.THEME",
            "com.teslacoilsw.launcher.THEME","com.teslacoilsw.launcher.THEME_ICONPACK")
            .flatMap { pm.queryIntentActivities(Intent(it),0) }.map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }.map { it.packageName to it.loadLabel(pm).toString() }
        val choices = listOf("" to "System") + entries
        dialog(p.title!!).setSingleChoiceItems(choices.map { it.second }.toTypedArray(), choices.indexOfFirst { it.first == prefs.getString(p.key,"") }) { d,i -> d.dismiss(); save(p.key,choices[i].first) }.show()
    }
    fun result(request: Int, uri: Uri) {
        val c = a.applicationContext
        if (request == 43) {
            dialog("Restore backup?").setMessage("This replaces the current layout and appearance. Use only a backup you trust. Missing apps will be skipped.")
                .setPositiveButton("Restore") { _,_ -> Backup.run(fragment,uri,true) }
                .setNegativeButton(android.R.string.cancel,null).show()
        } else if (request == 42) Backup.run(fragment,uri,false)
        else if (request == 41) {
            val component = prefs.getString("pending_icon",null) ?: return
            prefs.edit().remove("pending_icon").apply()
            Executors.UI_HELPER_EXECUTOR.execute {
                val ok = runCatching {
                    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver,uri)) { decoder,_,_ ->
                        decoder.setTargetSize(192,192)
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                    val name = "icon-${java.util.UUID.randomUUID()}.png"
                    File(c.filesDir,name).outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                    Custom.prefs(c).edit().putString("ub_image_$component",name).apply()
                    Custom.itemChanged(c, component)
                }.isSuccess
                Executors.MAIN_EXECUTOR.execute { if (fragment.isAdded) message(if (ok) "Icon saved" else "Could not read image") }
            }
        }
    }
}
