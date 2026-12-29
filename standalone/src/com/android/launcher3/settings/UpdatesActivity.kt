package com.android.launcher3.settings

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModelProvider
import com.android.launcher3.R
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors

internal enum class UpdateStage { CHECK, CURRENT, EMPTY, AVAILABLE, DOWNLOAD, READY, ERROR, CANCELLED }

internal data class CoreUpdateState(
    val stage: UpdateStage,
    val release: CoreRelease? = null,
    val bytes: Long = 0,
    val problem: String = "",
)

internal class CoreUpdateViewModel(private val app: Application) : AndroidViewModel(app) {
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs = app.getSharedPreferences("core_updates", Context.MODE_PRIVATE)
    val lastCheck: Long get() = prefs.getLong("checked", 0L)
    val state = MutableLiveData<CoreUpdateState>()
    var store = CoreReleaseStore(app)
        private set

    init {
        start()
    }

    fun start(release: CoreRelease? = null) {
        val task = CoreReleaseStore(app)
        store = task
        state.value = CoreUpdateState(
            if (release == null) UpdateStage.CHECK else UpdateStage.DOWNLOAD,
            release
        )
        worker.execute {
            fun post(value: CoreUpdateState) {
                android.os.Handler(app.mainLooper).post {
                    if (store === task) state.value = value
                }
            }
            try {
                if (release == null) {
                    val r = task.check()
                    prefs.edit().putLong("checked", System.currentTimeMillis()).apply()
                    val stage = when {
                        r == null -> UpdateStage.EMPTY
                        r.code <= task.code -> UpdateStage.CURRENT
                        task.apk.exists() && runCatching { task.verify(task.apk, r) }.isSuccess ->
                            UpdateStage.READY
                        else -> UpdateStage.AVAILABLE
                    }
                    post(CoreUpdateState(stage, r))
                } else {
                    task.download(release) { post(CoreUpdateState(UpdateStage.DOWNLOAD, release, it)) }
                    post(CoreUpdateState(UpdateStage.READY, release))
                }
            } catch (e: Exception) {
                val reason = when (e) {
                    is java.net.UnknownHostException, is java.net.ConnectException ->
                        "Offline or GitHub unavailable"
                    is java.net.SocketTimeoutException -> "Connection timed out"
                    is javax.net.ssl.SSLException -> "Secure connection failed"
                    is java.io.IOException ->
                        e.message?.takeUnless { it.contains("Exception:") } ?: "Transfer failed"
                    else -> "Unable to read or verify this release"
                }
                post(CoreUpdateState(UpdateStage.ERROR, release, problem = reason))
            }
        }
    }

    fun cancel() {
        store.cancel()
        store = CoreReleaseStore(app)
        state.value = CoreUpdateState(UpdateStage.CANCELLED, state.value?.release)
    }

    override fun onCleared() {
        store.cancel()
        worker.shutdownNow()
    }
}

class UpdatesActivity : FragmentActivity() {
    private val model by lazy { ViewModelProvider(this)[CoreUpdateViewModel::class.java] }
    private fun dp(n: Int): Int = (n * resources.displayMetrics.density + 0.5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val surfaceColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface, 0)
        val onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, 0)
        val onSurfaceVariant = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant, 0)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(surfaceColor)
        }

        val toolbar = MaterialToolbar(this).apply {
            setTitle(R.string.core_updates_title)
            setTitleTextColor(onSurface)
            setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
            setNavigationIconTint(onSurface)
            setNavigationContentDescription(android.R.string.cancel)
            setNavigationOnClickListener { finish() }
        }
        root.addView(toolbar, LinearLayout.LayoutParams(-1, -2))

        val scroll = ScrollView(this).apply { isFillViewport = true }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(24), dp(24), dp(32))
        }

        body.addView(
            ImageView(this).apply {
                setImageResource(R.drawable.ic_unbound_core_logo)
                contentDescription = getString(R.string.derived_app_name)
            },
            LinearLayout.LayoutParams(dp(76), dp(76)).apply { bottomMargin = dp(16) }
        )

        val status = TextView(this).apply {
            textSize = 22f
            setTextColor(onSurface)
            gravity = Gravity.CENTER
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        body.addView(status, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })

        val versions = TextView(this).apply {
            textSize = 15f
            setTextColor(onSurface)
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.3f)
        }
        body.addView(versions, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) })

        val checked = TextView(this).apply {
            textSize = 13f
            setTextColor(onSurfaceVariant)
            gravity = Gravity.CENTER
        }
        body.addView(checked, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) })

        val progress = LinearProgressIndicator(this).apply {
            max = 1000
            trackCornerRadius = dp(4)
        }
        body.addView(progress, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val amount = TextView(this).apply {
            textSize = 13f
            setTextColor(onSurfaceVariant)
            gravity = Gravity.CENTER
        }
        body.addView(amount, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })

        val button = MaterialButton(this).apply { isAllCaps = false }
        body.addView(button, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(24) })

        val notesTitle = TextView(this).apply {
            textSize = 15f
            setTextColor(onSurface)
            visibility = View.GONE
        }
        body.addView(notesTitle, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })

        val notesBody = TextView(this).apply {
            textSize = 14f
            setTextColor(onSurfaceVariant)
            setLineSpacing(0f, 1.3f)
            visibility = View.GONE
        }
        body.addView(notesBody, LinearLayout.LayoutParams(-1, -2))

        scroll.addView(body, LinearLayout.LayoutParams(-1, -2))
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        val lightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) !=
            Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, root).apply {
            isAppearanceLightStatusBars = lightMode
            isAppearanceLightNavigationBars = lightMode
        }
        root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }

        fun formatSize(n: Long) = Formatter.formatFileSize(this, n)

        model.state.observe(this) { s ->
            val r = s.release
            val busy = s.stage == UpdateStage.DOWNLOAD
            val checking = s.stage == UpdateStage.CHECK
            val hasUpdate = r != null && r.code > model.store.code

            status.text = when (s.stage) {
                UpdateStage.CHECK -> getString(R.string.core_updates_checking)
                UpdateStage.CURRENT -> getString(R.string.core_updates_up_to_date)
                UpdateStage.EMPTY -> getString(R.string.core_updates_empty)
                UpdateStage.AVAILABLE -> getString(R.string.core_updates_available)
                UpdateStage.DOWNLOAD ->
                    if (s.bytes == r?.bytes) getString(R.string.core_updates_verifying)
                    else getString(R.string.core_updates_downloading)
                UpdateStage.CANCELLED -> getString(R.string.core_updates_cancelled)
                UpdateStage.READY -> getString(R.string.core_updates_ready)
                UpdateStage.ERROR -> s.problem
            }

            versions.text = "Installed · ${model.store.version} (build ${model.store.code})" +
                if (r == null) "" else "\nLatest · ${r.version} (build ${r.code}) · ${formatSize(r.bytes)}"

            checked.text = if (model.lastCheck == 0L) {
                getString(R.string.core_updates_no_checks_yet)
            } else {
                "Last checked · " + DateFormat.getDateTimeInstance(
                    DateFormat.MEDIUM, DateFormat.SHORT
                ).format(Date(model.lastCheck))
            }

            progress.visibility = if (busy || checking) View.VISIBLE else View.GONE
            if (checking && !progress.isIndeterminate) {
                progress.visibility = View.INVISIBLE
                progress.isIndeterminate = true
                progress.visibility = View.VISIBLE
            }
            amount.visibility = if (busy) View.VISIBLE else View.GONE
            if (busy && r != null) {
                val fraction = (s.bytes * 1000.0 / r.bytes).toInt()
                progress.setProgressCompat(fraction, true)
                amount.text = "${formatSize(s.bytes)} of ${formatSize(r.bytes)} · ${fraction / 10}%"
            }

            button.visibility = if (checking) View.GONE else View.VISIBLE
            button.setText(
                when (s.stage) {
                    UpdateStage.DOWNLOAD -> R.string.core_updates_cancel
                    UpdateStage.READY -> R.string.core_updates_install
                    UpdateStage.AVAILABLE -> R.string.core_updates_download
                    UpdateStage.ERROR, UpdateStage.CANCELLED -> R.string.core_updates_retry
                    else -> R.string.core_updates_check_again
                }
            )
            button.setOnClickListener {
                when (s.stage) {
                    UpdateStage.DOWNLOAD -> model.cancel()
                    UpdateStage.READY -> install()
                    UpdateStage.AVAILABLE, UpdateStage.CANCELLED, UpdateStage.ERROR -> model.start(r)
                    else -> model.start()
                }
            }

            if (hasUpdate && !r.notes.isBlank()) {
                notesTitle.visibility = View.VISIBLE
                notesBody.visibility = View.VISIBLE
                notesTitle.text = "What’s new in Unbound Core ${r.version}"
                notesBody.text = r.notes.trim()
            } else {
                notesTitle.visibility = View.GONE
                notesBody.visibility = View.GONE
            }
        }
    }

    private fun install() {
        try {
            if (!packageManager.canRequestPackageInstalls()) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:$packageName")
                    )
                )
                return
            }
            val file = model.store.apk
            if (!file.exists()) {
                model.start()
                return
            }
            val uri = FileProvider.getUriForFile(this, "$packageName.updates", file)
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        } catch (_: RuntimeException) {
            Toast.makeText(this, R.string.core_updates_installer_error, Toast.LENGTH_LONG).show()
        }
    }
}
