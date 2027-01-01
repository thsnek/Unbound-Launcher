package com.android.launcher3.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.FragmentActivity
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceViewHolder
import com.android.launcher3.R

private const val SOURCE_URL = "https://github.com/thsnek/Unbound-Launcher/tree/core"
private const val ISSUES_URL = "https://github.com/thsnek/Unbound-Launcher/issues/new/choose"

internal fun Context.openExternalLink(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: RuntimeException) {
        Toast.makeText(this, R.string.core_no_browser, Toast.LENGTH_SHORT).show()
    }
}

/**
 * Native Material-style About page visually consistent with Trebuchet launcher settings.
 */
class AboutActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.settings_activity)
        setActionBar(findViewById(R.id.action_bar))
        WindowCompat.setDecorFitsSystemWindows(window, false)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        setTitle(R.string.core_about_title)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.content_frame, AboutFragment())
                .commit()
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    class AboutFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.core_about_preferences, rootKey)

            val context = requireContext()
            val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
            val versionName = pkg.versionName.orEmpty()
            val versionCode = pkg.longVersionCode
            val versionText = getString(R.string.core_about_version_format, versionName, versionCode)

            findPreference<Preference>("core_about_header")?.let { oldHeader ->
                val screen = preferenceScreen
                val order = oldHeader.order
                screen.removePreference(oldHeader)
                screen.addPreference(AboutHeaderPreference(context, versionText).apply {
                    key = "core_about_header"
                    this.order = order
                })
            }

            findPreference<Preference>("core_about_updates")?.setOnPreferenceClickListener {
                startActivity(Intent(context, UpdatesActivity::class.java))
                true
            }
            findPreference<Preference>("core_about_source")?.setOnPreferenceClickListener {
                context.openExternalLink(SOURCE_URL)
                true
            }
            findPreference<Preference>("core_about_issue")?.setOnPreferenceClickListener {
                context.openExternalLink(ISSUES_URL)
                true
            }
            findPreference<Preference>("core_about_licenses")?.setOnPreferenceClickListener {
                startActivity(Intent(context, LicensesActivity::class.java))
                true
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            val listView = listView
            val bottomPadding = listView.paddingBottom
            listView.setOnApplyWindowInsetsListener { v, insets ->
                @Suppress("DEPRECATION")
                v.setPadding(
                    v.paddingLeft,
                    v.paddingTop,
                    v.paddingRight,
                    bottomPadding + insets.systemWindowInsetBottom
                )
                @Suppress("DEPRECATION")
                insets.consumeSystemWindowInsets()
            }
            view.textDirection = View.TEXT_DIRECTION_LOCALE
        }
    }

    private class AboutHeaderPreference(
        context: Context,
        private val versionText: String
    ) : Preference(context) {
        init {
            layoutResource = R.layout.core_about_header
            isSelectable = false
            isPersistent = false
        }

        override fun onBindViewHolder(holder: PreferenceViewHolder) {
            super.onBindViewHolder(holder)
            holder.isDividerAllowedAbove = false
            holder.isDividerAllowedBelow = true
            (holder.findViewById(R.id.about_version) as? TextView)?.text = versionText
        }
    }
}

/**
 * Displays upstream credits and open-source license texts using the native settings chrome.
 */
class LicensesActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.settings_activity)
        setActionBar(findViewById(R.id.action_bar))
        WindowCompat.setDecorFitsSystemWindows(window, false)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        setTitle(R.string.core_about_licenses_title)

        val dp = { n: Int -> (n * resources.displayMetrics.density + 0.5f).toInt() }
        val container = findViewById<android.widget.FrameLayout>(R.id.content_frame)
        val scroll = NestedScrollView(this).apply {
            isFillViewport = true
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(32))
        }

        val apacheText = resources.openRawResource(R.raw.apache).bufferedReader().use { it.readText() }
        val protobufText = resources.openRawResource(R.raw.protobuf).bufferedReader().use { it.readText() }

        val creditsAndLicenses = buildString {
            appendLine("Upstream Credits")
            appendLine()
            appendLine("• LineageOS — Trebuchet launcher (lineage-24.0)")
            appendLine("  https://lineageos.org/")
            appendLine("  https://github.com/LineageOS/android_packages_apps_Launcher3/tree/lineage-24.0")
            appendLine()
            appendLine("• Android Open Source Project — Launcher3, IconLoaderLib & SystemUI")
            appendLine("  https://source.android.com/")
            appendLine()
            appendLine("• Open-source libraries — AndroidX, Material Components for Android, Dagger, Kotlin, Protocol Buffers")
            appendLine()
            appendLine("────────────────────────────────")
            appendLine()
            appendLine(apacheText.trim())
            appendLine()
            appendLine("────────────────────────────────")
            appendLine()
            appendLine("Protocol Buffers")
            appendLine()
            append(protobufText.trim())
        }

        val textView = TextView(this).apply {
            text = creditsAndLicenses
            textSize = 14f
            setLineSpacing(0f, 1.3f)
            setTextIsSelectable(true)
        }
        body.addView(textView, LinearLayout.LayoutParams(-1, -2))
        scroll.addView(body, LinearLayout.LayoutParams(-1, -2))

        val baseBottom = body.paddingBottom
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            @Suppress("DEPRECATION")
            body.setPadding(
                body.paddingLeft,
                body.paddingTop,
                body.paddingRight,
                baseBottom + insets.systemWindowInsetBottom
            )
            @Suppress("DEPRECATION")
            insets.consumeSystemWindowInsets()
        }
        container.addView(scroll, android.widget.FrameLayout.LayoutParams(-1, -1))
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
