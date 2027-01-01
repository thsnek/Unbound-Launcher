package com.android.launcher3.settings

import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.android.launcher3.Custom
import com.android.launcher3.R
import com.android.launcher3.settings.ui.ExpressiveBackButton
import com.android.launcher3.settings.ui.ExpressiveSectionHeader
import com.android.launcher3.settings.ui.ExpressiveSettingsRow
import com.android.launcher3.settings.ui.UnboundExpressiveTheme

internal fun Context.dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
internal fun Context.group(first: Boolean, last: Boolean) = GradientDrawable().apply {
    setColor(getColor(R.color.ub_group))
    val t = dp(if (first) 24 else 5).toFloat()
    val b = dp(if (last) 24 else 5).toFloat()
    cornerRadii = floatArrayOf(t, t, t, t, b, b, b, b)
}

class About : ComponentActivity() {
    private val source = "https://github.com/thsnek/Unbound-Launcher"
    private val issuesUrl = "$source/issues/new/choose"
    private val version by lazy { packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() }
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Custom.themed(base))

    private fun open(intent: Intent) {
        try { startActivity(intent) }
        catch (_: RuntimeException) { Toast.makeText(this, R.string.activity_not_found, Toast.LENGTH_SHORT).show() }
    }

    private fun page(title: String) = open(Intent(this, About::class.java).putExtra("page", title))
    private fun link(url: String) = ReleaseNotesRenderer.openExternalUrl(this, url)
    private fun license(id: Int) = resources.openRawResource(id).bufferedReader().use { it.readText() }

    private fun installedChangelog(): ReleaseNotesDoc = ReleaseNotesDoc(
        headline = "Unbound $version",
        intro = listOf(
            "Unbound now runs on the LineageOS 24.0 Trebuchet base with a full Material 3 Expressive redesign and a much deeper set of home screen, dock, folder, drawer, and gesture customizations."
        ),
        sections = listOf(
            ReleaseSection(
                title = "LineageOS 24.0 Trebuchet port",
                blocks = listOf(
                    ReleaseBlock(true, "Ported to LineageOS 24.0 Launcher3 (09d68252) and SystemUI libraries (0e181d3d) while keeping full standalone compatibility down to Android 12."),
                    ReleaseBlock(true, "Adopted the new Material 3 Compose widget picker with Featured, Browse, and instant widget search."),
                    ReleaseBlock(true, "Kept seamless in-place upgrades from earlier Unbound releases so your layout, widgets, folders, custom icons, and settings carry right over."),
                )
            ),
            ReleaseSection(
                title = "Material 3 Expressive redesign",
                blocks = listOf(
                    ReleaseBlock(true, "Rebuilt Home settings, Icon editor, Welcome setup, About, Changelog, and Updates with Material 3 Expressive theming, spring physics, shape morphing, emphasized typography, and segmented lists."),
                    ReleaseBlock(true, "Added live interactive previews across Appearance, Home screen, Dock, Icons, Folders, and App drawer settings."),
                )
            ),
            ReleaseSection(
                title = "Expanded customization",
                blocks = listOf(
                    ReleaseBlock(true, "Added a launcher-wide Fonts browser with 1,900+ live Google Fonts, device fonts, 26 offline fonts, and custom .ttf/.otf file or URL import across every screen."),
                    ReleaseBlock(true, "Added dock styling (background, opacity, corner radius, height, padding, and optional dock search pill), custom folder shapes, preview layouts, and folder grids."),
                    ReleaseBlock(true, "Added app drawer sorting (A–Z, Z–A, recently installed, most updated), background themes, backdrop blur, search bar styles, and opening animations."),
                    ReleaseBlock(true, "Added custom accent palettes, page indicator styles, icon spacing, automatic icon masking, pinch and two-finger gestures, reduced motion, per-category resets, and shareable customization presets."),
                )
            ),
        ),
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
        val now = SystemClock.uptimeMillis()
        if (now - lastVersionTapAt > 3500L) {
            versionTapCount = 0
        }
        lastVersionTapAt = now
        versionTapCount++
        countdown?.cancel()
        val remaining = 7 - versionTapCount
        if (remaining > 0) {
            val message = if (remaining == 1) "1 tap remaining" else "$remaining taps remaining"
            countdown = Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).also { it.show() }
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
        setContent {
            UnboundExpressiveTheme {
                when (heading) {
                    "Changelog" -> ChangelogScreen(
                        doc = installedChangelog(),
                        onBack = { finish() },
                        onOpenUrl = { link(it) },
                    )
                    "Licenses" -> LicensesScreen(
                        text = remember {
                            "Brand marks via Simple Icons v13 (CC0). Trademarks belong to their owners.\n\n" +
                                "Trebuchet · AOSP · AndroidX · Material Components · Dagger · Kotlin\n\n" +
                                license(R.raw.apache) + "\nProtocol Buffers\n\n" + license(R.raw.protobuf)
                        },
                        onBack = { finish() },
                    )
                    else -> AboutMainScreen(
                        appName = getString(R.string.derived_app_name),
                        version = version,
                        onBack = { finish() },
                        onVersionTap = { onVersionTapped() },
                        onCheckUpdates = { open(Intent(this, Updates::class.java)) },
                        onChangelog = { page("Changelog") },
                        onGitHub = { link(source) },
                        onIssue = { link(issuesUrl) },
                        onLicenses = { page("Licenses") },
                        onOpenUrl = { link(it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChangelogScreen(
    doc: ReleaseNotesDoc,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Changelog", style = MaterialTheme.typography.headlineLargeEmphasized) },
                subtitle = { Text("LineageOS 24.0 · Material 3 Expressive", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                navigationIcon = { ExpressiveBackButton(onBack) },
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
            item {
                ReleaseNotesExpressiveBody(
                    doc = doc,
                    showHeadline = true,
                    onOpenUrl = onOpenUrl,
                )
            }
        }
    }
}

@Composable
private fun LicensesScreen(
    text: String,
    onBack: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("Licenses", style = MaterialTheme.typography.headlineMediumEmphasized) },
                navigationIcon = { ExpressiveBackButton(onBack) },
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
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SelectionContainer {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutMainScreen(
    appName: String,
    version: String,
    onBack: () -> Unit,
    onVersionTap: () -> Unit,
    onCheckUpdates: () -> Unit,
    onChangelog: () -> Unit,
    onGitHub: () -> Unit,
    onIssue: () -> Unit,
    onLicenses: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("About", style = MaterialTheme.typography.headlineMediumEmphasized) },
                navigationIcon = { ExpressiveBackButton(onBack) },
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
            // Hero Identity Block
            item(key = "hero") {
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(MaterialShapes.Cookie9Sided.toShape())
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.unbound_mark),
                                contentDescription = appName,
                                modifier = Modifier.size(56.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = appName,
                            style = MaterialTheme.typography.headlineMediumEmphasized,
                        )
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(100),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(100))
                                .clickable { onVersionTap() },
                        ) {
                            Text(
                                text = "Version $version",
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "LineageOS 24.0 · Android 17",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Launcher3 09d68252 · SystemUI 0e181d3d",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        )
                        Spacer(Modifier.height(20.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = onCheckUpdates,
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Icon(painterResource(R.drawable.ub_updates), contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Check for updates")
                            }
                            FilledTonalButton(
                                onClick = onChangelog,
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text("Changelog")
                            }
                        }
                    }
                }
            }

            item(key = "hdr_links") { ExpressiveSectionHeader("Links") }
            item(key = "links_group") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSettingsRow(
                        title = "GitHub repository",
                        subtitle = "Source code and releases",
                        index = 0,
                        count = 3,
                        showChevron = true,
                        leadingContent = {
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(painterResource(R.drawable.ub_github), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                            }
                        },
                        onClick = onGitHub,
                    )
                    ExpressiveSettingsRow(
                        title = "Report an issue",
                        subtitle = "Share bugs or feature ideas",
                        index = 1,
                        count = 3,
                        showChevron = true,
                        leadingContent = {
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(painterResource(R.drawable.ub_issue), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                            }
                        },
                        onClick = onIssue,
                    )
                    ExpressiveSettingsRow(
                        title = "Open-source licenses",
                        subtitle = "Apache 2.0, AOSP, LineageOS & third-party notices",
                        index = 2,
                        count = 3,
                        showChevron = true,
                        leadingContent = {
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(painterResource(R.drawable.ub_licenses), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                            }
                        },
                        onClick = onLicenses,
                    )
                }
            }

            item(key = "hdr_upstream") { ExpressiveSectionHeader("Upstream base") }
            item(key = "upstream_group") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSettingsRow(
                        title = "LineageOS",
                        subtitle = "LineageOS 24.0 platform",
                        index = 0,
                        count = 3,
                        showChevron = true,
                        leadingContent = {
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(painterResource(R.drawable.ub_lineageos), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                            }
                        },
                        onClick = { onOpenUrl("https://lineageos.org/") },
                    )
                    ExpressiveSettingsRow(
                        title = "Trebuchet (Launcher3)",
                        subtitle = "lineage-24.0 · 09d68252",
                        index = 1,
                        count = 3,
                        showChevron = true,
                        leadingContent = {
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(painterResource(R.drawable.ub_home), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                            }
                        },
                        onClick = { onOpenUrl("https://github.com/LineageOS/android_packages_apps_Launcher3") },
                    )
                    ExpressiveSettingsRow(
                        title = "Android Open Source Project",
                        subtitle = "Launcher3 & SystemUI · 0e181d3d",
                        index = 2,
                        count = 3,
                        showChevron = true,
                        leadingContent = {
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(painterResource(R.drawable.ub_android), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
                            }
                        },
                        onClick = { onOpenUrl("https://source.android.com/") },
                    )
                }
            }
        }
    }
}
