package com.android.launcher3.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Process
import android.util.LruCache
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.launcher3.Custom
import com.android.launcher3.LauncherAppState
import com.android.launcher3.R
import com.android.launcher3.icons.BitmapInfo
import com.android.launcher3.icons.FastBitmapDrawable
import com.android.launcher3.lineage.trust.HiddenAppsFilter
import com.android.launcher3.util.Executors
import com.android.launcher3.util.Themes
import java.io.File
import java.text.Collator
import java.util.concurrent.atomic.AtomicInteger

internal data class AppRow(val entry: LauncherActivityInfo, val original: String, val label: String,
                           val image: String?) {
    val key = entry.componentName.flattenToString()
}

// Never wait for a cold full model load to finish. Read the in-memory cache first,
// then use the activity's own drawable on the worker if it has not been cached yet.
internal fun Context.preview(row: AppRow, draft: Bitmap? = null, reset: Boolean = false,
                             size: Int = 192): Drawable {
    val cached = LauncherAppState.getInstance(applicationContext).iconCache
        .peekInMemoryEntry(row.entry.componentName,Process.myUserHandle())?.bitmap
        ?.takeUnless { it.isLowRes }
    val prefs = Custom.prefs(this)
    val pack = prefs.getString("ub_pack","").orEmpty()
    val shape = prefs.getString("ub_shape","System").orEmpty()
    val image = draft ?: if (reset) null else row.image?.let { BitmapFactory.decodeFile(File(filesDir,it).path) }
    if (image == null && pack.isEmpty() && shape == "System") {
        val themed = prefs.getBoolean("pref_allapps_themed_icons",false) &&
            com.android.launcher3.graphics.ThemeManager.INSTANCE[this].isMonoThemeEnabled
        return cached?.newIcon(this,if (themed) BitmapInfo.FLAG_THEMED else 0)
            ?: row.entry.getIcon(0)
    }
    val fallback = cached?.icon ?: if (image == null) {
        val source = row.entry.getIcon(0)
        Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888).also {
            source.setBounds(0,0,size,size)
            source.draw(android.graphics.Canvas(it))
        }
    } else null
    return FastBitmapDrawable(Custom.renderIcon(this,row.key,pack,shape,image,fallback,size))
}

class IconPicker : Activity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Custom.themed(base))
    private val cache = LruCache<String,Drawable.ConstantState>(36)
    private val generation = AtomicInteger()
    private var rows = emptyList<AppRow>()
    private lateinit var search: EditText
    private lateinit var list: RecyclerView
    private lateinit var empty: TextView
    private val adapter = Apps()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "App icons and labels"
        search = EditText(this).apply {
            hint = "Search apps"
            setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ub_search,0,0,0)
            compoundDrawablePadding = dp(12)
            background = group(true,true)
            setPaddingRelative(dp(18),dp(12),dp(14),dp(12))
            setText(savedInstanceState?.getString("query").orEmpty())
            doAfterTextChanged { filter() }
        }
        list = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@IconPicker)
            adapter = this@IconPicker.adapter
            itemAnimator = null
        }
        empty = TextView(this).apply { gravity = Gravity.CENTER; text = "Loading apps…" }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14),dp(6),dp(14),0)
            isFocusableInTouchMode = true
            addView(search,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(14) })
            addView(empty,-1,-2)
            addView(list,LinearLayout.LayoutParams(-1,0,1f))
        }
        Chrome.install(this,body,null,0,null)
        body.requestFocus()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putString("query",search.text.toString())
    }

    override fun onResume() {
        super.onResume()
        val token = generation.incrementAndGet()
        val c = applicationContext
        Executors.UI_HELPER_EXECUTOR.execute {
            val filter = HiddenAppsFilter(c)
            val prefs = Custom.prefs(c)
            val collator = Collator.getInstance()
            val data = c.getSystemService(LauncherApps::class.java)
                .getActivityList(null,Process.myUserHandle()).mapNotNull { entry ->
                    if (!filter.shouldShowApp(entry.componentName)) return@mapNotNull null
                    val key = entry.componentName.flattenToString()
                    val original = runCatching { entry.label.toString() }.getOrNull() ?: return@mapNotNull null
                    AppRow(entry,original,prefs.getString("ub_label_$key",null) ?: original,
                        prefs.getString("ub_image_$key",null))
                }.sortedWith { a,b -> collator.compare(a.label,b.label) }
            runOnUiThread {
                if (!isDestroyed && token == generation.get()) {
                    rows = data
                    filter()
                }
            }
        }
    }

    private fun filter() {
        val term = search.text.toString().trim()
        adapter.items = rows.filter { it.original.contains(term,true) || it.label.contains(term,true) }
        adapter.notifyDataSetChanged()
        empty.text = "No matching apps"
        empty.visibility = if (adapter.items.isEmpty()) TextView.VISIBLE else TextView.GONE
    }

    private inner class Holder(val row: LinearLayout) : RecyclerView.ViewHolder(row) {
        val icon = ImageView(this@IconPicker)
        val name = TextView(this@IconPicker).apply { textSize = 16f; setTextColor(getColor(R.color.ub_text)) }
        val detail = TextView(this@IconPicker).apply { textSize = 13f; setTextColor(getColor(R.color.ub_accent)) }
        @Volatile var bound: AppRow? = null
        init {
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(16),dp(10),dp(16),dp(10))
            row.layoutParams = RecyclerView.LayoutParams(-1,-2).apply { bottomMargin = dp(3) }
            row.addView(icon,dp(42),dp(42))
            row.addView(LinearLayout(this@IconPicker).apply {
                orientation = LinearLayout.VERTICAL
                setPaddingRelative(dp(16),0,0,0)
                addView(name)
                addView(detail)
            },LinearLayout.LayoutParams(0,-2,1f))
            row.setOnClickListener {
                val item = bound ?: return@setOnClickListener
                startActivity(Intent(this@IconPicker,IconEditor::class.java).putExtra("component",item.key))
            }
        }
    }

    private inner class Apps : RecyclerView.Adapter<Holder>() {
        var items = emptyList<AppRow>()
        override fun getItemCount() = items.size
        override fun onCreateViewHolder(parent: ViewGroup,type: Int) = Holder(LinearLayout(this@IconPicker))
        override fun onViewRecycled(holder: Holder) { holder.bound = null }
        override fun onBindViewHolder(holder: Holder, index: Int) {
            val app = items[index]
            holder.bound = app
            holder.row.background = feedback(group(index == 0,index == items.lastIndex))
            holder.name.text = app.label
            holder.detail.text = when {
                app.original != app.label && app.image != null -> "Custom icon and label · ${app.original}"
                app.original != app.label -> "Custom label · ${app.original}"
                app.image != null -> "Custom icon"
                else -> ""
            }
            holder.detail.visibility = if (holder.detail.text.isEmpty()) TextView.GONE else TextView.VISIBLE
            val id = app.key + ":" + app.image
            val hit = cache.get(id)
            holder.icon.setImageDrawable(hit?.newDrawable(resources))
            if (hit != null) return
            Executors.UI_HELPER_EXECUTOR.execute {
                if (holder.bound !== app || isDestroyed) return@execute
                val drawable = runCatching { preview(app,size = dp(48).coerceIn(72,192)) }.getOrElse {
                    runCatching { app.entry.getIcon(0) }.getOrNull()
                }
                runOnUiThread {
                    drawable?.constantState?.let { cache.put(id,it) }
                    if (holder.bound === app) holder.icon.setImageDrawable(drawable)
                }
            }
        }
    }
}
