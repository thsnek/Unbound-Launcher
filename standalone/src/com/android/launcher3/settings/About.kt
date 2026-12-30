package com.android.launcher3.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import com.android.launcher3.Custom
import com.android.launcher3.R

internal fun Context.dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
internal fun Context.group(first: Boolean, last: Boolean) = GradientDrawable().apply {
    setColor(getColor(R.color.ub_group))
    val t = dp(if (first) 24 else 5).toFloat()
    val b = dp(if (last) 24 else 5).toFloat()
    cornerRadii = floatArrayOf(t,t,t,t,b,b,b,b)
}

class About : Activity() {
    private val source = "https://github.com/thsnek/Unbound-Launcher"
    private val issuesUrl = "$source/issues/new/choose"
    private val version by lazy { packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() }
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Custom.themed(base))
    private fun text(label: String, size: Int, color: Int = R.color.ub_text) = TextView(this).apply {
        text = label
        textSize = size.toFloat()
        setTextColor(getColor(color))
    }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun open(intent: Intent) {
        try { startActivity(intent) }
        catch (_: RuntimeException) { Toast.makeText(this, R.string.activity_not_found, Toast.LENGTH_SHORT).show() }
    }
    private fun page(title: String) = open(Intent(this, About::class.java).putExtra("page", title))
    private fun link(url: String) = ReleaseNotesRenderer.openExternalUrl(this, url)
    private fun license(id: Int) = resources.openRawResource(id).bufferedReader().use { it.readText() }

    private fun installedChangelog(): ReleaseNotesDoc = ReleaseNotesDoc(
        headline = "Unbound $version",
        intro = listOf("Upgraded to the LineageOS 24.0 Trebuchet base while keeping all Unbound customizations and in-place upgrade compatibility."),
        sections = listOf(
            ReleaseSection(
                title = "What's new",
                blocks = listOf(
                    ReleaseBlock(true, "Rebased on LineageOS 24.0 Launcher3 (09d68252) and SystemUI libraries (0e181d3d)."),
                    ReleaseBlock(true, "Preserved existing layouts, widgets, folders, gestures, icon packs, custom icons, and settings across updates."),
                    ReleaseBlock(true, "Updated OTA release checks for the Unbound-Launcher repository while keeping Unbound Core isolated.")
                )
            )
        )
    )

    private var countdown: Toast? = null
    private var activating = false
    private var versionTapCount = 0
    private var lastVersionTapAt = 0L

    override fun onResume() {
        super.onResume()
        activating = false
    }

    override fun onPause() {
        countdown?.cancel()
        countdown = null
        super.onPause()
        versionTapCount = 0
        lastVersionTapAt = 0L
    }

    private fun onVersionTapped() {
        if (activating) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastVersionTapAt > 3500L) {
            versionTapCount = 0
        }
        lastVersionTapAt = now
        versionTapCount++
        countdown?.cancel()
        val remaining = 7 - versionTapCount
        if (remaining > 0) {
            val message = if (remaining == 1) "1 tap remaining" else "$remaining taps remaining"
            countdown = Toast.makeText(applicationContext,message,Toast.LENGTH_SHORT).also { it.show() }
        } else {
            activating = true
            versionTapCount = 0
            lastVersionTapAt = 0L
            open(Intent(this, EasterEgg::class.java))
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val heading = intent.getStringExtra("page") ?: "About"
        title = heading
        val body = Chrome.page(this)
        if (heading == "Changelog") {
            ReleaseNotesRenderer.render(this, body, installedChangelog(), showHeadline = true) { link(it) }
            return
        }
        if (heading == "Licenses") {
            val value = "Brand marks via Simple Icons v13 (CC0). Trademarks belong to their owners.\n\n" +
                    "Trebuchet · AOSP · AndroidX · Material Components · Dagger · Kotlin\n\n" +
                    license(R.raw.apache) + "\nProtocol Buffers\n\n" + license(R.raw.protobuf)
            body.addView(text(value, 16).apply { setTextIsSelectable(true) })
            return
        }
        body.addView(ImageView(this).apply { setImageResource(R.mipmap.unbound) },
            LinearLayout.LayoutParams(dp(92),dp(92)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        body.addView(text(getString(R.string.derived_app_name), 25).apply {
            gravity = Gravity.CENTER
            setPadding(0,dp(12),0,0)
        })
        body.addView(text(version,16,R.color.ub_secondary).apply {
            id = R.id.ub_about_version
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(8), dp(20), dp(8))
            setOnClickListener { onVersionTapped() }
        })
        body.addView(text("LineageOS 24.0 · Android 17",14,R.color.ub_secondary).apply {
            gravity = Gravity.CENTER
            setPadding(0,dp(4),0,dp(2))
        })
        body.addView(text("Launcher3 09d68252 · SystemUI 0e181d3d",12,R.color.ub_secondary).apply {
            gravity = Gravity.CENTER
            setPadding(0,0,0,dp(12))
        })
        body.addView(com.google.android.material.button.MaterialButton(this).apply {
            text = "Check for updates"
            setOnClickListener { open(Intent(this@About,Updates::class.java)) }
        },LinearLayout.LayoutParams(-2,-2).apply { gravity = Gravity.CENTER_HORIZONTAL })
        val shortcuts = LinearLayout(this).apply { setPadding(0,dp(22),0,dp(24)) }
        body.addView(shortcuts)
        fun shortcut(name: String, icon: Int, action: () -> Unit) {
            shortcuts.addView(text(name,12).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                setCompoundDrawablesRelativeWithIntrinsicBounds(0,icon,0,0)
                compoundDrawablePadding = dp(8)
                setPadding(0,dp(10),0,dp(10))
                background = feedback(group(true,true).apply { setColor(0) })
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0,-2,1f))
        }
        shortcut("Changelog", R.drawable.ub_changes) { page("Changelog") }
        shortcut("GitHub", R.drawable.ub_github) { link(source) }
        shortcut("Report issue", R.drawable.ub_issue) { link(issuesUrl) }
        shortcut("Licenses", R.drawable.ub_licenses) { page("Licenses") }
        fun section(name: String) = body.addView(text(name,15,R.color.ub_accent).apply {
            setPadding(dp(12),dp(12),0,dp(10))
        })
        fun credit(name: String, detail: String, url: String, first: Boolean, last: Boolean, icon: Int) {
            val row = LinearLayout(this).apply {
                background = if (url.isEmpty()) group(first,last) else feedback(group(first,last))
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16),dp(14),dp(16),dp(14))
                if (url.isNotEmpty()) setOnClickListener { link(url) }
            }
            row.addView(ImageView(this).apply { setImageResource(icon) },dp(36),dp(36))
            row.addView(column().apply {
                setPadding(dp(14),0,0,0)
                addView(text(name,17))
                addView(text(detail,14,R.color.ub_secondary))
            })
            body.addView(row,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(3) })
        }
        section("Project")
        credit("Unbound developer","Creator and maintainer","",true,true,R.mipmap.unbound)
        section("Upstream")
        credit("LineageOS","LineageOS 24.0 platform","https://lineageos.org/",true,false,R.drawable.ub_lineageos)
        credit("Trebuchet (Launcher3)","lineage-24.0 · 09d68252","https://github.com/LineageOS/android_packages_apps_Launcher3",false,false,R.drawable.ub_home)
        credit("Android Open Source Project","Launcher3 and SystemUI · 0e181d3d","https://source.android.com/",false,true,R.drawable.ub_android)
    }
}
