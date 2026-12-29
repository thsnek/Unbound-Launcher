package com.android.launcher3.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.*
import android.os.Bundle
import android.os.Process
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.widget.doAfterTextChanged
import com.android.launcher3.Custom
import com.android.launcher3.R
import com.android.launcher3.util.Executors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import java.util.UUID

class IconEditor : Activity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Custom.themed(base))
    private val key by lazy { intent.getStringExtra("component").orEmpty() }
    private val prefs by lazy { Custom.prefs(this) }
    private val draft by lazy { lastNonConfigurationInstance as? Draft ?: Draft() }
    private class Draft(var label: String? = null,var bitmap: Bitmap? = null,var reset: Boolean = false)
    override fun onRetainNonConfigurationInstance(): Any = draft
    private lateinit var item: AppRow
    private lateinit var icon: ImageView
    private lateinit var save: Button
    private var requestId = 0

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        title = "Edit icon and label"
        val body = Chrome.page(this)
        val loading = ProgressBar(this)
        body.addView(loading,LinearLayout.LayoutParams(dp(40),dp(40)).apply { gravity = Gravity.CENTER })
        Executors.UI_HELPER_EXECUTOR.execute {
            val entry = getSystemService(LauncherApps::class.java)
                .getActivityList(key.substringBefore('/'),Process.myUserHandle())
                .find { it.componentName.flattenToString() == key }
            if (entry == null) { runOnUiThread { finish() }; return@execute }
            val name = entry.label.toString()
            val row = AppRow(entry,name,prefs.getString("ub_label_$key",null) ?: name,
                prefs.getString("ub_image_$key",null))
            val packs = installedPacks(this).mapNotNull { (pack,label) ->
                val draw = runCatching { Custom.packIcon(this,pack,key) }.getOrNull() ?: return@mapNotNull null
                label to draw
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                item = row
                body.removeView(loading)
                populate(body,packs)
            }
        }
    }

    private fun populate(body: LinearLayout,packs: List<Pair<String,android.graphics.drawable.Drawable>>) {
        icon = ImageView(this)
        body.addView(icon,LinearLayout.LayoutParams(dp(88),dp(88)).apply { gravity = Gravity.CENTER })
        val label = TextView(this).apply { gravity = Gravity.CENTER; textSize = 18f }
        body.addView(label,-1,-2)
        body.addView(TextView(this).apply {
            text = "Original · ${item.original}"
            gravity = Gravity.CENTER
            setTextColor(getColor(R.color.ub_secondary))
            setPadding(0,dp(4),0,dp(18))
        })
        val field = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = group(true,true)
            setPaddingRelative(dp(18),dp(10),dp(18),dp(6))
        }
        val caption = TextView(this).apply {
            text = "App label"
            setTextColor(getColor(R.color.ub_accent))
            textSize = 13f
        }
        field.addView(caption)
        val input = EditText(this).apply {
            id = View.generateViewId()
            caption.labelFor = id
            textSize = 17f
            setTextColor(getColor(R.color.ub_text))
            hint = item.original
            backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(R.color.ub_accent))
            setSingleLine()
            filters = arrayOf(InputFilter.LengthFilter(80))
            doAfterTextChanged {
                draft.label = it.toString()
                label.text = it.toString().trim().ifEmpty { item.original }
            }
            setText(draft.label ?: item.label)
        }
        field.addView(input,-1,-2)
        body.addView(field,-1,-2)
        fun action(text: String, first: Boolean = false, last: Boolean = false, run: () -> Unit) {
            val button = TextView(this).apply {
                this.text = text
                textSize = 16f
                setTextColor(getColor(R.color.ub_accent))
                background = feedback(group(first,last))
                setPaddingRelative(dp(18),dp(15),dp(18),dp(15))
                minimumHeight = dp(48)
                setOnClickListener { run() }
            }
            body.addView(button,LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(if (first) 16 else 3) })
        }
        action("Choose image",first = true) {
            val photo = Intent("android.provider.action.PICK_IMAGES").setType("image/*")
            val document = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
            try { startActivityForResult(if (photo.resolveActivity(packageManager) != null) photo else document,1) }
            catch (_: RuntimeException) { message("No image picker available") }
        }
        if (packs.isNotEmpty()) action("Choose from icon pack") {
            MaterialAlertDialogBuilder(this).setTitle("Icon pack")
                .setItems(packs.map { it.first }.toTypedArray()) { _,i ->
                    val draw = packs[i].second
                    val image = Bitmap.createBitmap(192,192,Bitmap.Config.ARGB_8888)
                    draw.setBounds(0,0,192,192)
                    draw.draw(Canvas(image))
                    draft.bitmap = image
                    draft.reset = false
                    render()
                }.show()
        }
        action("Reset icon") {
            draft.bitmap = null
            draft.reset = true
            render()
        }
        action("Reset label",last = true) { input.setText(item.original) }
        fun control(name: String, primary: Boolean) = Button(this).apply {
            text = name
            isAllCaps = false
            textSize = 16f
            setPaddingRelative(dp(22),0,dp(22),0)
            setTextColor(getColor(if (primary) R.color.ub_surface else R.color.ub_accent))
            background = feedback(group(true,true).apply {
                if (primary) setColor(getColor(R.color.ub_accent))
            })
            stateListAnimator = null
            minHeight = dp(48)
        }
        save = control("Save",true).apply { setOnClickListener { commit() } }
        body.addView(LinearLayout(this).apply {
            gravity = Gravity.END
            setPadding(0,dp(14),0,0)
            addView(control("Cancel",false).apply { setOnClickListener { finish() } })
            addView(save,LinearLayout.LayoutParams(-2,-2).apply { marginStart = dp(12) })
        },-1,-2)
        render()
    }

    private fun render() {
        val version = ++requestId
        val bitmap = draft.bitmap
        val reset = draft.reset
        save.isEnabled = false
        Executors.UI_HELPER_EXECUTOR.execute {
            val result = runCatching { preview(item,bitmap,reset) }.getOrNull()
            runOnUiThread {
                if (isDestroyed || version != requestId) return@runOnUiThread
                if (result == null) message("Could not load icon")
                else {
                    icon.setImageDrawable(result)
                    save.isEnabled = true
                }
            }
        }
    }

    override fun onActivityResult(request: Int,result: Int,data: Intent?) {
        super.onActivityResult(request,result,data)
        if (request != 1 || result != RESULT_OK) return
        val uri = data?.data ?: return
        val version = ++requestId
        if (::save.isInitialized) save.isEnabled = false
        Executors.UI_HELPER_EXECUTOR.execute {
            val image = runCatching {
                val src = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver,uri)) { decoder,info,_ ->
                    val factor = 192f/maxOf(info.size.width,info.size.height)
                    decoder.setTargetSize(maxOf(1,(factor*info.size.width).toInt()),maxOf(1,(factor*info.size.height).toInt()))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                Bitmap.createBitmap(192,192,Bitmap.Config.ARGB_8888).also {
                    Canvas(it).drawBitmap(src,(192-src.width)/2f,(192-src.height)/2f,null)
                }
            }.getOrNull()
            runOnUiThread {
                if (isDestroyed || version != requestId) return@runOnUiThread
                if (image == null) message("Could not read image")
                else { draft.bitmap = image; draft.reset = false }
                if (::save.isInitialized) render()
            }
        }
    }

    private fun commit() {
        val label = draft.label?.trim()?.takeIf { it.isNotEmpty() && it != item.original }
        val image = draft.bitmap
        val reset = draft.reset
        save.isEnabled = false
        Executors.UI_HELPER_EXECUTOR.execute {
            val file = image?.let { File(filesDir,"icon-${UUID.randomUUID()}.png") }
            try {
                if (image != null && file != null) file.outputStream().use {
                    check(image.compress(Bitmap.CompressFormat.PNG,100,it))
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed) { file?.delete(); return@runOnUiThread }
                    val edit = prefs.edit().putString("ub_label_$key",label)
                    if (file != null || reset) edit.putString("ub_image_$key",file?.name)
                    edit.apply()
                    Custom.itemChanged(this,key)
                    finish()
                }
            } catch (_: Exception) {
                file?.delete()
                runOnUiThread { save.isEnabled = true; message("Unable to save icon") }
            }
        }
    }

    private fun message(text: String) = Toast.makeText(this,text,Toast.LENGTH_SHORT).show()
}
