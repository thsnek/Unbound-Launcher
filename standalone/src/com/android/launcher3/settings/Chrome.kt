package com.android.launcher3.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.widget.NestedScrollView
import androidx.core.widget.doAfterTextChanged
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.launcher3.R
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.dialog.MaterialAlertDialogBuilder

internal fun Context.feedback(shape: GradientDrawable = group(true,true)): RippleDrawable {
    val accent = getColor(R.color.ub_accent)
    shape.setStroke(dp(2), ColorStateList(arrayOf(intArrayOf(android.R.attr.state_focused),
        intArrayOf()), intArrayOf(accent,0)))
    return RippleDrawable(ColorStateList.valueOf((accent and 0xffffff) or 0x38000000),shape,null)
}

object Chrome {
    @JvmStatic fun updateTitle(a: Activity) { a.findViewById<TextView>(R.id.ub_heading).text = a.title }
    @JvmStatic fun install(a: Activity, content: View, action: String?, icon: Int, click: Runnable?) = with(a) {
        val root = CoordinatorLayout(a)
        val bar = AppBarLayout(a).apply {
            setBackgroundColor(getColor(R.color.ub_surface))
            stateListAnimator = null
        }
        val panel = FrameLayout(a).apply { minimumHeight = dp(64) }
        val heading = TextView(a).apply {
            text = a.title
            id = R.id.ub_heading
            textSize = 27f
            isAccessibilityHeading = true
            setTextColor(getColor(R.color.ub_text))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
        }
        panel.addView(heading,FrameLayout.LayoutParams(-1,dp(54),Gravity.BOTTOM))
        fun button(label: String, image: Int, side: Int, run: Runnable) =
            ImageButton(a).apply {
                contentDescription = label
                setImageResource(image)
                imageTintList = ColorStateList.valueOf(getColor(R.color.ub_accent))
                background = feedback()
                setOnClickListener { run.run() }
                panel.addView(this, FrameLayout.LayoutParams(dp(48),dp(48),side).apply {
                    setMargins(dp(12),dp(8),dp(12),0)
                })
            }
        val back = button("Back",R.drawable.ub_back,Gravity.START) { finish() }
        val end = if (action != null && click != null) button(action,icon,Gravity.END,click) else null
        bar.addView(panel,AppBarLayout.LayoutParams(-1,dp(116)).apply {
            scrollFlags = AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL or
                AppBarLayout.LayoutParams.SCROLL_FLAG_EXIT_UNTIL_COLLAPSED
        })
        bar.addOnOffsetChangedListener(AppBarLayout.OnOffsetChangedListener { _, y ->
            val t = (-y.toFloat()/dp(52)).coerceIn(0f,1f)
            back.translationY = -y.toFloat()
            end?.translationY = -y.toFloat()
            heading.setPaddingRelative(dp(20)+(dp(48)*t).toInt(),0,dp(if (end == null) 16 else 68),0)
            heading.translationY = -dp(5)*t
            heading.textSize = 27f - 7*t
        })
        root.addView(bar,CoordinatorLayout.LayoutParams(-1,-2))
        root.addView(content,CoordinatorLayout.LayoutParams(-1,-1).apply {
            behavior = AppBarLayout.ScrollingViewBehavior()
        })
        setContentView(root)
        SettingsUi.insets(a,root)
    }

    fun page(a: Activity): LinearLayout = with(a) {
        val body = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16),dp(12),dp(16),dp(28))
        }
        install(a,NestedScrollView(a).apply { addView(body) },null,0,null)
        body
    }

    @JvmStatic fun search(f: SettingsActivity.LauncherSettingsFragment) {
        val a = f.requireActivity()
        val input = EditText(a).apply { hint = "Search settings"; setSingleLine() }
        val list = ListView(a)
        val column = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(a.dp(20),0,a.dp(20),0)
            addView(input)
            addView(list,-1,a.dp(300))
        }
        val dialog = MaterialAlertDialogBuilder(a).setView(column)
            .setNegativeButton(android.R.string.cancel,null).create()
        val entries = mutableListOf<Pair<PreferenceScreen,Preference>>()
        val root = f.preferenceScreen
        for (i in 0 until root.preferenceCount) {
            val section = root.getPreference(i) as? PreferenceScreen ?: continue
            for (j in 0 until section.preferenceCount) {
                val p = section.getPreference(j)
                if (f.initPreference(p)) entries.add(section to p)
            }
        }
        fun filter(q: String) {
            val results = entries.filter { (s,p) ->
                q.trim().split(" ").all { "${s.title} ${p.title} ${p.summary?.toString().orEmpty()}".contains(it,true) }
            }
            list.adapter = ArrayAdapter(a,android.R.layout.simple_list_item_1,
                results.map { (s,p) -> "${s.title}  ·  ${p.title}" }.ifEmpty { listOf("No matching settings") })
            list.setOnItemClickListener { _,_,i,_ ->
                val (section,p) = results.getOrNull(i) ?: return@setOnItemClickListener
                dialog.dismiss()
                a.startActivity(Intent(a,SettingsActivity::class.java)
                    .putExtra(SettingsActivity.EXTRA_FRAGMENT_ROOT_KEY,section.key)
                    .putExtra(SettingsActivity.EXTRA_FRAGMENT_HIGHLIGHT_KEY,p.key))
            }
        }
        input.doAfterTextChanged { filter(it.toString()) }
        filter("")
        dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialog.show()
        input.requestFocus()
    }
}
