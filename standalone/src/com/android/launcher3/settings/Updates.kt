package com.android.launcher3.settings

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import com.android.launcher3.Custom
import com.android.launcher3.settings.ui.ExpressiveBackButton
import com.android.launcher3.settings.ui.ExpressivePolygonBadge
import com.android.launcher3.settings.ui.ExpressiveSectionHeader
import com.android.launcher3.settings.ui.UnboundExpressiveTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors

internal enum class Stage { CHECK, CURRENT, EMPTY, AVAILABLE, DOWNLOAD, READY, ERROR, CANCELLED }
internal data class UpdateState(
    val stage: Stage,
    val release: Release? = null,
    val bytes: Long = 0,
    val problem: String = "",
)

internal class UpdateModel(private val app: Application) : AndroidViewModel(app) {
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs = app.getSharedPreferences("updates", Context.MODE_PRIVATE)
    val lastCheck get() = prefs.getLong("checked", 0)
    private val _state = MutableStateFlow(UpdateState(Stage.CHECK))
    val state: StateFlow<UpdateState> = _state
    var store = ReleaseStore(app)
        private set

    init {
        start()
    }

    fun start(release: Release? = null) {
        val task = ReleaseStore(app)
        store = task
        _state.value = UpdateState(if (release == null) Stage.CHECK else Stage.DOWNLOAD, release)
        worker.execute {
            fun post(value: UpdateState) {
                if (store === task) _state.value = value
            }
            try {
                if (release == null) {
                    val r = task.check()
                    prefs.edit().putLong("checked", System.currentTimeMillis()).apply()
                    val stage = when {
                        r == null -> Stage.EMPTY
                        r.code <= task.code -> Stage.CURRENT
                        task.apk.exists() && runCatching { task.verify(task.apk, r) }.isSuccess -> Stage.READY
                        else -> Stage.AVAILABLE
                    }
                    post(UpdateState(stage, r))
                } else {
                    task.download(release) { post(UpdateState(Stage.DOWNLOAD, release, it)) }
                    post(UpdateState(Stage.READY, release))
                }
            } catch (e: Exception) {
                val reason = when (e) {
                    is java.net.UnknownHostException, is java.net.ConnectException -> "Offline or GitHub unreachable"
                    is java.net.SocketTimeoutException -> "Connection timed out"
                    is javax.net.ssl.SSLException -> "Secure connection failed"
                    is java.io.IOException -> e.message?.takeUnless { it.contains("Exception:") } ?: "Download failed"
                    else -> "Could not read or verify this release"
                }
                post(UpdateState(Stage.ERROR, release, problem = reason))
            }
        }
    }

    fun cancel() {
        store.cancel()
        store = ReleaseStore(app)
        _state.value = UpdateState(Stage.CANCELLED, _state.value.release)
    }

    override fun onCleared() {
        store.cancel()
        worker.shutdownNow()
    }
}

class Updates : ComponentActivity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Custom.themed(base))
    private val model by lazy { ViewModelProvider(this)[UpdateModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UnboundExpressiveTheme {
                val state by model.state.collectAsState()
                UpdatesExpressiveScreen(
                    state = state,
                    installedVersion = model.store.version.orEmpty(),
                    installedCode = model.store.code,
                    lastCheck = model.lastCheck,
                    onBack = { finish() },
                    onCheck = { model.start() },
                    onDownload = { model.start(it) },
                    onCancel = { model.cancel() },
                    onInstall = { install() },
                    onOpenChangelog = {
                        startActivity(Intent(this, About::class.java).putExtra("page", "Changelog"))
                    },
                )
            }
        }
    }

    private fun install() {
        try {
            if (!packageManager.canRequestPackageInstalls()) {
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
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
            Toast.makeText(this, "Android could not open the package installer", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
internal fun UpdatesExpressiveScreen(
    state: UpdateState,
    installedVersion: String,
    installedCode: Long,
    lastCheck: Long,
    onBack: () -> Unit,
    onCheck: () -> Unit,
    onDownload: (Release) -> Unit,
    onCancel: () -> Unit,
    onInstall: () -> Unit,
    onOpenChangelog: () -> Unit,
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val release = state.release
    val hasUpdate = release != null && release.code > installedCode

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text("Updates", style = MaterialTheme.typography.headlineLargeEmphasized)
                },
                navigationIcon = { ExpressiveBackButton(onBack) },
                actions = {
                    FilledTonalButton(
                        onClick = onOpenChangelog,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Text("Changelog")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 36.dp,
            ),
        ) {
            // Expressive hero status block
            item(key = "hero") {
                val heroBg = when (state.stage) {
                    Stage.AVAILABLE, Stage.READY -> MaterialTheme.colorScheme.primaryContainer
                    Stage.ERROR -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                }
                val heroFg = when (state.stage) {
                    Stage.AVAILABLE, Stage.READY -> MaterialTheme.colorScheme.onPrimaryContainer
                    Stage.ERROR -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }

                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = heroBg,
                    contentColor = heroFg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            val motionScheme = MaterialTheme.motionScheme
                            AnimatedContent(
                                targetState = state.stage,
                                transitionSpec = {
                                    fadeIn(motionScheme.fastEffectsSpec()) togetherWith
                                        fadeOut(motionScheme.fastEffectsSpec())
                                },
                                label = "statusBadge",
                            ) { stage ->
                                when (stage) {
                                    Stage.CHECK -> ContainedLoadingIndicator(
                                        modifier = Modifier.size(64.dp),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Stage.CURRENT -> ExpressivePolygonBadge(
                                        polygon = MaterialShapes.Cookie9Sided,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        size = 64.dp,
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(28.dp))
                                    }
                                    Stage.AVAILABLE, Stage.READY -> ExpressivePolygonBadge(
                                        polygon = MaterialShapes.SoftBurst,
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        size = 64.dp,
                                    ) {
                                        if (stage == Stage.READY) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(28.dp))
                                        } else {
                                            Icon(
                                                painter = androidx.compose.ui.res.painterResource(com.android.launcher3.R.drawable.ub_updates),
                                                contentDescription = null,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        }
                                    }
                                    Stage.DOWNLOAD -> ContainedLoadingIndicator(
                                        modifier = Modifier.size(64.dp),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Stage.ERROR, Stage.CANCELLED, Stage.EMPTY -> ExpressivePolygonBadge(
                                        polygon = MaterialShapes.Clover4Leaf,
                                        containerColor = if (stage == Stage.ERROR) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = if (stage == Stage.ERROR) MaterialTheme.colorScheme.onError
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        size = 64.dp,
                                    ) {
                                        Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(26.dp))
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                val headline = when (state.stage) {
                                    Stage.CHECK -> "Checking for updates"
                                    Stage.CURRENT -> "Unbound is up to date"
                                    Stage.EMPTY -> "No release found"
                                    Stage.AVAILABLE -> "Unbound ${release?.version} is ready"
                                    Stage.DOWNLOAD -> if (state.bytes == release?.bytes) "Verifying signature" else "Downloading update"
                                    Stage.CANCELLED -> "Download paused"
                                    Stage.READY -> "Ready to install"
                                    Stage.ERROR -> "Couldn't check for updates"
                                }
                                val detail = when (state.stage) {
                                    Stage.CHECK -> "Contacting GitHub Releases…"
                                    Stage.CURRENT -> "You're running the latest build ($installedVersion)"
                                    Stage.EMPTY -> "No compatible package is published for this Android version"
                                    Stage.AVAILABLE -> "Signed package · ${Formatter.formatFileSize(context, release?.bytes ?: 0)}"
                                    Stage.DOWNLOAD -> release?.let {
                                        val pct = ((state.bytes * 100.0) / it.bytes.coerceAtLeast(1)).toInt().coerceIn(0, 100)
                                        "${Formatter.formatFileSize(context, state.bytes)} of ${Formatter.formatFileSize(context, it.bytes)} · $pct%"
                                    }.orEmpty()
                                    Stage.CANCELLED -> "Tap retry whenever you're ready to resume"
                                    Stage.READY -> "Verified SHA-256 & signing key · Unbound ${release?.version}"
                                    Stage.ERROR -> state.problem
                                }
                                Text(
                                    text = headline,
                                    style = MaterialTheme.typography.headlineSmallEmphasized,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = heroFg.copy(alpha = 0.82f),
                                )
                            }
                        }

                        if (state.stage == Stage.DOWNLOAD && release != null) {
                            Spacer(Modifier.height(20.dp))
                            val fraction = (state.bytes.toFloat() / release.bytes.coerceAtLeast(1)).coerceIn(0f, 1f)
                            LinearWavyProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        if (state.stage != Stage.CHECK) {
                            Spacer(Modifier.height(20.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                when (state.stage) {
                                    Stage.DOWNLOAD -> OutlinedButton(
                                        onClick = onCancel,
                                        shapes = ButtonDefaults.shapes(),
                                    ) { Text("Cancel") }
                                    Stage.READY -> Button(
                                        onClick = onInstall,
                                        shapes = ButtonDefaults.shapes(),
                                    ) { Text("Install update") }
                                    Stage.AVAILABLE -> Button(
                                        onClick = { release?.let(onDownload) },
                                        shapes = ButtonDefaults.shapes(),
                                    ) { Text("Download update") }
                                    Stage.ERROR, Stage.CANCELLED -> Button(
                                        onClick = { if (release != null && hasUpdate) onDownload(release) else onCheck() },
                                        shapes = ButtonDefaults.shapes(),
                                    ) { Text("Try again") }
                                    else -> FilledTonalButton(
                                        onClick = onCheck,
                                        shapes = ButtonDefaults.shapes(),
                                    ) { Text("Check again") }
                                }
                            }
                        }
                    }
                }
            }

            // Compact build telemetry strip (clean segmented info)
            item(key = "meta_hdr") { ExpressiveSectionHeader("Build details") }
            item(key = "meta_installed") {
                val checkedLabel = if (lastCheck == 0L) "Not checked yet"
                else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(lastCheck))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SegmentedListItem(
                        onClick = {},
                        shapes = ListItemDefaults.segmentedShapes(0, if (release != null) 3 else 2),
                        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        trailingContent = {
                            Text(installedVersion, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary)
                        },
                    ) { Text("Installed version", style = MaterialTheme.typography.titleMedium) }

                    if (release != null) {
                        SegmentedListItem(
                            onClick = {},
                            shapes = ListItemDefaults.segmentedShapes(1, 3),
                            colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            trailingContent = {
                                Text(
                                    "${release.version} · ${Formatter.formatFileSize(context, release.bytes)}",
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        ) { Text("Latest published", style = MaterialTheme.typography.titleMedium) }
                    }

                    SegmentedListItem(
                        onClick = onCheck,
                        shapes = ListItemDefaults.segmentedShapes(if (release != null) 2 else 1, if (release != null) 3 else 2),
                        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        trailingContent = {
                            Text(checkedLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                    ) { Text("Last checked", style = MaterialTheme.typography.titleMedium) }
                }
            }

            // Release notes (shown whenever a release has notes, especially when an update is available)
            if (release != null && (hasUpdate || state.stage == Stage.CURRENT)) {
                val doc = ReleaseNotesParser.parse(release.notes)
                if (!doc.isEmpty) {
                    item(key = "notes_hdr") {
                        ExpressiveSectionHeader(if (hasUpdate) "What's new in ${release.version}" else "Release notes")
                    }
                    item(key = "notes_body") {
                        ReleaseNotesExpressiveBody(
                            doc = doc,
                            showHeadline = false,
                            onOpenUrl = { ReleaseNotesRenderer.openExternalUrl(context, it) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean Material 3 Expressive Compose renderer for parsed ReleaseNotesDoc.
 * Shared between Updates and the Changelog screen in About.
 */
@Composable
internal fun ReleaseNotesExpressiveBody(
    doc: ReleaseNotesDoc,
    showHeadline: Boolean,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showHeadline && doc.headline.isNotBlank()) {
            Text(
                text = doc.headline,
                style = MaterialTheme.typography.headlineMediumEmphasized,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (doc.intro.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    doc.intro.forEach { para ->
                        Text(
                            text = toAnnotatedReleaseText(para, MaterialTheme.colorScheme.primary),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        doc.sections.forEach { section ->
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    section.blocks.forEach { block ->
                        if (block.isBullet) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                                Text(
                                    text = toAnnotatedReleaseText(block.text, MaterialTheme.colorScheme.primary),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            Text(
                                text = toAnnotatedReleaseText(block.text, MaterialTheme.colorScheme.primary),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun toAnnotatedReleaseText(
    raw: String,
    accent: androidx.compose.ui.graphics.Color,
): AnnotatedString {
    val parsed = remember(raw) { ReleaseNotesParser.parseInline(raw) }
    return buildAnnotatedString {
        append(parsed.text)
        parsed.spans.forEach { span ->
            val style = when (span.style) {
                InlineStyle.BOLD -> SpanStyle(fontWeight = FontWeight.SemiBold)
                InlineStyle.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                InlineStyle.CODE -> SpanStyle(fontFamily = FontFamily.Monospace)
                InlineStyle.LINK -> SpanStyle(color = accent, textDecoration = TextDecoration.Underline)
            }
            addStyle(style, span.start, span.end)
        }
    }
}
