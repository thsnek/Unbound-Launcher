package com.android.launcher3.settings

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModelProvider
import com.android.launcher3.Custom
import com.android.launcher3.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors

internal enum class Stage { CHECK, CURRENT, EMPTY, AVAILABLE, DOWNLOAD, READY, ERROR, CANCELLED }
internal data class UpdateState(val stage: Stage, val release: Release? = null,
                                val bytes: Long = 0, val problem: String = "")

internal class UpdateModel(private val app: Application) : AndroidViewModel(app) {
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs = app.getSharedPreferences("updates",Context.MODE_PRIVATE)
    val lastCheck get() = prefs.getLong("checked",0)
    val state = MutableLiveData<UpdateState>()
    var store = ReleaseStore(app)
        private set
    init { start() }

    fun start(release: Release? = null) {
        val task = ReleaseStore(app)
        store = task
        state.value = UpdateState(if (release == null) Stage.CHECK else Stage.DOWNLOAD,release)
        worker.execute {
            fun post(value: UpdateState) {
                android.os.Handler(app.mainLooper).post { if (store === task) state.value = value }
            }
            try {
                if (release == null) {
                    val r = task.check()
                    prefs.edit().putLong("checked",System.currentTimeMillis()).apply()
                    val stage = when {
                        r == null -> Stage.EMPTY
                        r.code <= task.code -> Stage.CURRENT
                        task.apk.exists() && runCatching { task.verify(task.apk,r) }.isSuccess -> Stage.READY
                        else -> Stage.AVAILABLE
                    }
                    post(UpdateState(stage,r))
                } else {
                    task.download(release) { post(UpdateState(Stage.DOWNLOAD,release,it)) }
                    post(UpdateState(Stage.READY,release))
                }
            } catch (e: Exception) {
                val reason = when (e) {
                    is java.net.UnknownHostException, is java.net.ConnectException -> "Offline or GitHub unavailable"
                    is java.net.SocketTimeoutException -> "Connection timed out"
                    is javax.net.ssl.SSLException -> "Secure connection failed"
                    is java.io.IOException -> e.message?.takeUnless { it.contains("Exception:") } ?: "Transfer failed"
                    else -> "Unable to read or verify this release"
                }
                post(UpdateState(Stage.ERROR,release,problem = reason))
            }
        }
    }

    fun cancel() {
        store.cancel()
        store = ReleaseStore(app)
        state.value = UpdateState(Stage.CANCELLED,state.value?.release)
    }
    override fun onCleared() {
        store.cancel()
        worker.shutdownNow()
    }
}

class Updates : FragmentActivity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Custom.themed(base))
    private val model by lazy { ViewModelProvider(this)[UpdateModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Updates"
        val body = Chrome.page(this)
        fun label(size: Int) = TextView(this).apply {
            textSize = size.toFloat()
            setTextColor(getColor(R.color.ub_text))
            gravity = Gravity.CENTER
            setPadding(dp(10),dp(8),dp(10),dp(8))
            body.addView(this,-1,-2)
        }
        body.addView(ImageView(this).apply { setImageResource(R.mipmap.unbound) },
            LinearLayout.LayoutParams(dp(80),dp(80)).apply { gravity = Gravity.CENTER })
        val status = label(23).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        val versions = label(15).apply { background = group(true,false) }
        val checked = label(14).apply {
            background = group(false,true)
            setTextColor(getColor(R.color.ub_secondary))
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(3)
        }
        val progress = LinearProgressIndicator(this).apply {
            max = 1000
            trackCornerRadius = dp(4)
            setIndicatorColor(getColor(R.color.ub_accent))
            body.addView(this,LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(16) })
        }
        val amount = label(14)
        val button = MaterialButton(this)
        body.addView(button,LinearLayout.LayoutParams(-2,-2).apply { gravity = Gravity.CENTER })
        val notesTitle = label(15).apply {
            gravity = Gravity.START
            setTextColor(getColor(R.color.ub_accent))
            setPadding(dp(12), dp(20), dp(12), dp(4))
        }
        val notesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            body.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
        fun size(n: Long) = Formatter.formatFileSize(this,n)
        model.state.observe(this) { s ->
            val r = s.release
            val busy = s.stage == Stage.DOWNLOAD
            val checking = s.stage == Stage.CHECK
            val hasUpdate = r != null && r.code > model.store.code
            status.text = when(s.stage) {
                Stage.CHECK -> "Checking GitHub Releases…"
                Stage.CURRENT -> "You’re up to date"
                Stage.EMPTY -> "No compatible release published"
                Stage.AVAILABLE -> "Update available"
                Stage.DOWNLOAD -> if (s.bytes == r?.bytes) "Verifying update…" else "Downloading…"
                Stage.CANCELLED -> "Download cancelled"
                Stage.READY -> "Ready to install"
                Stage.ERROR -> s.problem
            }
            versions.text = "Installed  ·  ${model.store.version}" +
                if (r == null) "" else "\nLatest  ·  ${r.version}  ·  ${size(r.bytes)}"
            checked.text = if (model.lastCheck == 0L) "No successful checks yet"
                else "Last checked  ·  " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT)
                    .format(Date(model.lastCheck))
            progress.visibility = if (busy || checking) View.VISIBLE else View.GONE
            if (checking && !progress.isIndeterminate) {
                progress.visibility = View.INVISIBLE
                progress.isIndeterminate = true
                progress.visibility = View.VISIBLE
            }
            amount.visibility = if (busy) View.VISIBLE else View.GONE
            if (busy && r != null) {
                val fraction = (s.bytes * 1000.0 / r.bytes).toInt()
                progress.setProgressCompat(fraction,true)
                amount.text = "${size(s.bytes)} of ${size(r.bytes)}  ·  ${fraction/10}%"
            }
            button.visibility = if (checking) View.GONE else View.VISIBLE
            button.text = when(s.stage) {
                Stage.DOWNLOAD -> "Cancel"
                Stage.READY -> "Install update"
                Stage.AVAILABLE -> "Download update"
                Stage.ERROR,Stage.CANCELLED -> "Retry"
                else -> "Check again"
            }
            button.setOnClickListener {
                when(s.stage) {
                    Stage.DOWNLOAD -> model.cancel()
                    Stage.READY -> install()
                    Stage.AVAILABLE,Stage.CANCELLED,Stage.ERROR -> model.start(r)
                    else -> model.start()
                }
            }
            if (!busy || s.bytes == 0L) {
                if (hasUpdate) {
                    val doc = ReleaseNotesParser.parse(r?.notes)
                    notesTitle.visibility = View.VISIBLE
                    notesContainer.visibility = View.VISIBLE
                    notesTitle.text = "What’s new in Unbound ${r?.version}"
                    if (doc.isEmpty) {
                        ReleaseNotesRenderer.renderEmpty(
                            this,
                            notesContainer,
                            "Release notes are unavailable for this update."
                        )
                    } else {
                        ReleaseNotesRenderer.render(this, notesContainer, doc, showHeadline = false)
                    }
                } else {
                    notesTitle.visibility = View.GONE
                    notesContainer.visibility = View.GONE
                    notesContainer.removeAllViews()
                }
            }
        }
    }

    private fun install() {
        try {
            if (!packageManager.canRequestPackageInstalls()) {
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:$packageName")))
                return
            }
            val file = model.store.apk
            if (!file.exists()) {
                model.start()
                return
            }
            val uri = FileProvider.getUriForFile(this,"$packageName.updates",file)
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: RuntimeException) {
            Toast.makeText(this,"Android could not open the installer or installation settings",Toast.LENGTH_LONG).show()
        }
    }
}
