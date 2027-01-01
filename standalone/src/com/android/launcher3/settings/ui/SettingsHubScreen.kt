package com.android.launcher3.settings.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.launcher3.Custom
import com.android.launcher3.Gestures
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.LauncherAppState
import com.android.launcher3.R
import com.android.launcher3.lineage.trust.HiddenAppsFilter
import com.android.launcher3.lineage.trust.TrustAppsActivity
import com.android.launcher3.model.DeviceGridState
import com.android.launcher3.settings.About
import com.android.launcher3.settings.Backup
import com.android.launcher3.settings.DefaultLauncherHelper
import com.android.launcher3.settings.IconPicker
import com.android.launcher3.settings.Updates
import com.android.launcher3.settings.installedPacks
import com.android.launcher3.util.Executors

enum class SettingsRoute(val id: String, val title: String, val subtitle: String, val categoryKey: String? = null) {
    ROOT("root", "Home settings", "Unbound", null),
    APPEARANCE("appearance", "Appearance", "Theme, dynamic color, font, status bar and motion", "appearance"),
    HOME("home", "Home screen", "Grid, spacing, labels, padding, page indicator and lock", "home"),
    DOCK("dock", "Dock", "Visibility, icon count, background, radius and search bar", "dock"),
    DRAWER("drawer", "App drawer", "Grid, background, blur, sorting, hidden apps and animations", "drawer"),
    ICONS("icons", "Icons", "Icon packs, adaptive shapes, per-app editing and masking", "icons"),
    FOLDERS("folders", "Folders", "Shape, background, grid, preview styles and labels", "folders"),
    GESTURES("gestures", "Gestures", "Swipes, double tap, pinch and two-finger actions", "gestures"),
    BACKUP("backup", "Backup & presets", "Full layout backups and shareable customization presets", null),
}

private data class SearchEntry(
    val title: String,
    val keywords: String,
    val route: SettingsRoute,
    val action: (() -> Unit)? = null,
)

@Composable
fun SettingsRootHost(
    initialRoute: SettingsRoute = SettingsRoute.ROOT,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    var route by remember { mutableStateOf(initialRoute) }
    var searchQuery by remember { mutableStateOf("") }
    var resetTarget by remember { mutableStateOf<SettingsRoute?>(null) }
    val tick = rememberPrefsTick(context)

    BackHandler(enabled = route != SettingsRoute.ROOT || searchQuery.isNotEmpty()) {
        if (searchQuery.isNotEmpty()) {
            searchQuery = ""
        } else if (route != SettingsRoute.ROOT) {
            route = SettingsRoute.ROOT
        }
    }

    val motionScheme = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = route,
        transitionSpec = {
            if (targetState == SettingsRoute.ROOT) {
                (slideInHorizontally(motionScheme.defaultSpatialSpec()) { -it / 5 } + fadeIn(motionScheme.fastEffectsSpec())) togetherWith
                    (slideOutHorizontally(motionScheme.defaultSpatialSpec()) { it / 5 } + fadeOut(motionScheme.fastEffectsSpec()))
            } else {
                (slideInHorizontally(motionScheme.defaultSpatialSpec()) { it / 5 } + fadeIn(motionScheme.fastEffectsSpec())) togetherWith
                    (slideOutHorizontally(motionScheme.defaultSpatialSpec()) { -it / 5 } + fadeOut(motionScheme.fastEffectsSpec()))
            }
        },
        label = "settingsNav",
    ) { current ->
        when (current) {
            SettingsRoute.ROOT -> SettingsHubScreen(
                tick = tick,
                searchQuery = searchQuery,
                onSearchChange = { searchQuery = it },
                onNavigate = { route = it },
                onBack = onFinish,
            )
            SettingsRoute.APPEARANCE -> AppearanceSettingsScreen(
                tick = tick,
                onBack = { route = SettingsRoute.ROOT },
                onRequestReset = { resetTarget = SettingsRoute.APPEARANCE },
            )
            SettingsRoute.HOME -> HomeSettingsScreen(
                tick = tick,
                onBack = { route = SettingsRoute.ROOT },
                onRequestReset = { resetTarget = SettingsRoute.HOME },
            )
            SettingsRoute.DOCK -> DockSettingsScreen(
                tick = tick,
                onBack = { route = SettingsRoute.ROOT },
                onRequestReset = { resetTarget = SettingsRoute.DOCK },
            )
            SettingsRoute.DRAWER -> DrawerSettingsScreen(
                tick = tick,
                onBack = { route = SettingsRoute.ROOT },
                onRequestReset = { resetTarget = SettingsRoute.DRAWER },
            )
            SettingsRoute.ICONS -> IconsSettingsScreen(
                tick = tick,
                onBack = { route = SettingsRoute.ROOT },
                onRequestReset = { resetTarget = SettingsRoute.ICONS },
            )
            SettingsRoute.FOLDERS -> FoldersSettingsScreen(
                tick = tick,
                onBack = { route = SettingsRoute.ROOT },
                onRequestReset = { resetTarget = SettingsRoute.FOLDERS },
            )
            SettingsRoute.GESTURES -> GesturesSettingsScreen(
                tick = tick,
                onBack = { route = SettingsRoute.ROOT },
                onRequestReset = { resetTarget = SettingsRoute.GESTURES },
            )
            SettingsRoute.BACKUP -> BackupPresetsScreen(
                onBack = { route = SettingsRoute.ROOT },
            )
        }
    }

    resetTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { resetTarget = null },
            title = { Text("Reset ${target.title}?", style = MaterialTheme.typography.headlineSmallEmphasized) },
            text = {
                Text(
                    "All settings in ${target.title} will return to Unbound defaults. Your other categories and app layout stay untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        target.categoryKey?.let { Custom.resetCategory(context, it) }
                        resetTarget = null
                        Toast.makeText(context, "${target.title} reset to defaults", Toast.LENGTH_SHORT).show()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { resetTarget = null },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun CategoryScaffold(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    onReset: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = subtitle?.let { sub ->
                    {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = { ExpressiveBackButton(onBack) },
                actions = {
                    if (onReset != null) {
                        FilledTonalIconButton(
                            onClick = onReset,
                            modifier = Modifier.padding(end = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reset category")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        content = content,
    )
}

@Composable
private fun SettingsHubScreen(
    tick: Int,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onNavigate: (SettingsRoute) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var isDefault by remember(tick) { mutableStateOf(DefaultLauncherHelper.isDefaultLauncher(context)) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val searchIndex = remember(context) {
        listOf(
            SearchEntry("Theme mode", "dark light system appearance", SettingsRoute.APPEARANCE),
            SearchEntry("Wallpaper dynamic colors", "monet material you color", SettingsRoute.APPEARANCE),
            SearchEntry("Custom accent color", "palette violet blue emerald rose", SettingsRoute.APPEARANCE),
            SearchEntry("Font & typography", "typeface ttf otf serif monospace sans condensed custom font", SettingsRoute.APPEARANCE),
            SearchEntry("Background transparency", "surface alpha scrim opacity", SettingsRoute.APPEARANCE),
            SearchEntry("Status bar visibility", "hide show top bar clock", SettingsRoute.APPEARANCE),
            SearchEntry("Animation speed", "fast slow duration scale", SettingsRoute.APPEARANCE),
            SearchEntry("Reduced motion", "disable bounce spring accessibility", SettingsRoute.APPEARANCE),
            SearchEntry("Home grid", "columns rows layout desktop", SettingsRoute.HOME),
            SearchEntry("Home icon size & spacing", "gap scale desktop icons", SettingsRoute.HOME),
            SearchEntry("Home app labels", "size color visibility hide", SettingsRoute.HOME),
            SearchEntry("Home screen padding", "side top inset margin", SettingsRoute.HOME),
            SearchEntry("Page indicators", "pill dots line hidden", SettingsRoute.HOME),
            SearchEntry("Lock home layout", "prevent edits lock workspace", SettingsRoute.HOME),
            SearchEntry("Wallpaper scrolling", "parallax lock wallpaper", SettingsRoute.HOME),
            SearchEntry("Dock visibility & icon count", "hotseat bottom bar", SettingsRoute.DOCK),
            SearchEntry("Dock background, radius & opacity", "floating pill dock color", SettingsRoute.DOCK),
            SearchEntry("Dock height, padding & search bar", "qsb search pill", SettingsRoute.DOCK),
            SearchEntry("App drawer grid", "columns rows all apps", SettingsRoute.DRAWER),
            SearchEntry("Drawer background, opacity & blur", "amoled scrim frosted blur", SettingsRoute.DRAWER),
            SearchEntry("App drawer sorting", "alphabetical recent installed updated", SettingsRoute.DRAWER),
            SearchEntry("Hidden apps", "hide protect trust apps", SettingsRoute.DRAWER) {
                context.startActivity(Intent(context, TrustAppsActivity::class.java))
            },
            SearchEntry("Drawer search bar & keyboard", "pill rounded minimal auto keyboard", SettingsRoute.DRAWER),
            SearchEntry("Drawer opening animation", "spring slide fade scale instant", SettingsRoute.DRAWER),
            SearchEntry("Icon pack", "third party themes adw nova", SettingsRoute.ICONS),
            SearchEntry("Adaptive icon shape", "circle squircle teardrop pebble clover", SettingsRoute.ICONS),
            SearchEntry("App icons and labels editor", "rename custom icon image", SettingsRoute.ICONS) {
                context.startActivity(Intent(context, IconPicker::class.java))
            },
            SearchEntry("Themed & monochrome icons", "material you icons", SettingsRoute.ICONS),
            SearchEntry("Automatic icon masking", "uniform legacy icons", SettingsRoute.ICONS),
            SearchEntry("Folder shape & background", "circle squircle pill tinted", SettingsRoute.FOLDERS),
            SearchEntry("Folder grid", "rows columns inside folder", SettingsRoute.FOLDERS),
            SearchEntry("Folder preview style", "grid fan stacked compact", SettingsRoute.FOLDERS),
            SearchEntry("Folder animation & labels", "spring scale fade label size", SettingsRoute.FOLDERS),
            SearchEntry("Swipe up / down / double tap", "gestures notifications lock search", SettingsRoute.GESTURES),
            SearchEntry("Pinch in / out & two-finger gestures", "multi touch gestures", SettingsRoute.GESTURES),
            SearchEntry("Backup & restore", "export import json layout", SettingsRoute.BACKUP),
            SearchEntry("Customization presets", "share export import style preset", SettingsRoute.BACKUP),
            SearchEntry("Check for updates", "ota download release version", SettingsRoute.ROOT) {
                context.startActivity(Intent(context, Updates::class.java))
            },
            SearchEntry("About Unbound & changelog", "version lineageos licenses", SettingsRoute.ROOT) {
                context.startActivity(Intent(context, About::class.java))
            },
        )
    }

    val filtered = remember(searchQuery, searchIndex) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else searchIndex.filter { it.title.lowercase().contains(q) || it.keywords.contains(q) }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = "Home settings",
                        style = MaterialTheme.typography.headlineLargeEmphasized,
                    )
                },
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
                bottom = innerPadding.calculateBottomPadding() + 32.dp,
            ),
        ) {
            // Clean M3 Expressive search bar
            item(key = "search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search settings") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(100),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                )
            }

            if (searchQuery.isNotBlank()) {
                if (filtered.isEmpty()) {
                    item(key = "no_results") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No matching settings",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    itemsIndexed(filtered, key = { _, e -> e.title }) { idx, entry ->
                        ExpressiveSettingsRow(
                            title = entry.title,
                            subtitle = entry.route.title,
                            index = idx,
                            count = filtered.size,
                            showChevron = true,
                            onClick = {
                                if (entry.action != null) entry.action.invoke()
                                else onNavigate(entry.route)
                            },
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }
                return@LazyColumn
            }

            // Default launcher prompt if not currently active
            if (!isDefault) {
                item(key = "default_banner") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ExpressivePolygonBadge(
                                polygon = MaterialShapes.Cookie9Sided,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                size = 48.dp,
                            ) {
                                Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Set Unbound as default",
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "Use Unbound as your Home app",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                            Button(
                                onClick = {
                                    activity?.let {
                                        DefaultLauncherHelper.requestDefaultLauncher(it)
                                        isDefault = DefaultLauncherHelper.isDefaultLauncher(it)
                                    }
                                },
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text("Set")
                            }
                        }
                    }
                }
            }

            // Group 1: Look & Feel
            item(key = "hdr_style") { ExpressiveSectionHeader("Look & feel") }
            val lookRoutes = listOf(
                Pair(SettingsRoute.APPEARANCE, R.drawable.ub_appearance),
                Pair(SettingsRoute.ICONS, R.drawable.ub_icons),
                Pair(SettingsRoute.FOLDERS, R.drawable.ub_folders),
            )
            itemsIndexed(lookRoutes, key = { _, item -> item.first.id }) { idx, (r, iconRes) ->
                ExpressiveSettingsRow(
                    title = r.title,
                    subtitle = r.subtitle,
                    index = idx,
                    count = lookRoutes.size,
                    showChevron = true,
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    onClick = { onNavigate(r) },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }

            // Group 2: Layout & Navigation
            item(key = "hdr_layout") { ExpressiveSectionHeader("Layout & navigation") }
            val layoutRoutes = listOf(
                Pair(SettingsRoute.HOME, R.drawable.ub_home),
                Pair(SettingsRoute.DOCK, R.drawable.ub_dock),
                Pair(SettingsRoute.DRAWER, R.drawable.ub_drawer),
                Pair(SettingsRoute.GESTURES, R.drawable.ub_gestures),
            )
            itemsIndexed(layoutRoutes, key = { _, item -> item.first.id }) { idx, (r, iconRes) ->
                ExpressiveSettingsRow(
                    title = r.title,
                    subtitle = r.subtitle,
                    index = idx,
                    count = layoutRoutes.size,
                    showChevron = true,
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    onClick = { onNavigate(r) },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }

            // Group 3: Data & Unbound
            item(key = "hdr_system") { ExpressiveSectionHeader("Data & Unbound") }
            item(key = "row_backup") {
                ExpressiveSettingsRow(
                    title = SettingsRoute.BACKUP.title,
                    subtitle = SettingsRoute.BACKUP.subtitle,
                    index = 0,
                    count = 3,
                    showChevron = true,
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ub_backup),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    onClick = { onNavigate(SettingsRoute.BACKUP) },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item(key = "row_updates") {
                ExpressiveSettingsRow(
                    title = "Updates",
                    subtitle = "Check for new Unbound releases",
                    index = 1,
                    count = 3,
                    showChevron = true,
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ub_updates),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    onClick = { context.startActivity(Intent(context, Updates::class.java)) },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item(key = "row_about") {
                val versionName = remember(context) {
                    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }.getOrDefault("")
                }
                ExpressiveSettingsRow(
                    title = "About Unbound",
                    subtitle = "Version $versionName · LineageOS 24.0 · Changelog & licenses",
                    index = 2,
                    count = 3,
                    showChevron = true,
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ub_about),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    onClick = { context.startActivity(Intent(context, About::class.java)) },
                )
            }
        }
    }
}

/* =========================== 1. APPEARANCE =========================== */
@Composable
private fun AppearanceSettingsScreen(
    tick: Int,
    onBack: () -> Unit,
    onRequestReset: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { Custom.prefs(context) }

    var themeMode by remember(tick) { mutableStateOf(prefs.getString("ub_mode", "System") ?: "System") }
    var dynamicColor by remember(tick) { mutableStateOf(prefs.getBoolean("ub_dynamic_color", true)) }
    var accent by remember(tick) { mutableStateOf(prefs.getString("ub_accent", "Violet") ?: "Violet") }
    var fontChoice by remember(tick) { mutableStateOf(Custom.fontChoice(context)) }
    val hasCustomFont = remember(tick) { Custom.hasCustomFont(context) }
    val customFontName = remember(tick) { Custom.customFontName(context) }
    var surfaceAlpha by remember(tick) { mutableIntStateOf(prefs.getInt("ub_surface_alpha", 100)) }
    var showStatusBar by remember(tick) { mutableStateOf(prefs.getBoolean("ub_status_bar", true)) }
    var animSpeed by remember(tick) { mutableIntStateOf(prefs.getInt("ub_anim_speed", 100)) }
    var reducedMotion by remember(tick) { mutableStateOf(prefs.getBoolean("ub_reduced_motion", false)) }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        Executors.UI_HELPER_EXECUTOR.execute {
            val displayName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()
            val ok = Custom.importCustomFont(context, uri, displayName)
            Executors.MAIN_EXECUTOR.execute {
                Toast.makeText(
                    context,
                    if (ok) "Custom font applied across Unbound" else "Couldn't load font — pick a valid .ttf or .otf file",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    CategoryScaffold("Appearance", onBack = onBack, onReset = onRequestReset) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 36.dp,
            ),
        ) {
            item {
                AppearanceLivePreview(
                    showStatusBar = showStatusBar,
                    surfaceAlpha = surfaceAlpha,
                    reducedMotion = reducedMotion,
                )
            }

            item { ExpressiveSectionHeader("Theme") }
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Mode", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        ExpressiveOptionChips(
                            options = listOf("System", "Light", "Dark"),
                            selected = themeMode,
                            onSelect = { mode ->
                                themeMode = mode
                                prefs.edit().putString("ub_mode", mode).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }

            item { ExpressiveSectionHeader("Color") }
            item {
                ExpressiveSwitchRow(
                    title = "Wallpaper dynamic colors",
                    subtitle = "Generate Material 3 palette from your wallpaper",
                    checked = dynamicColor,
                    onCheckedChange = {
                        dynamicColor = it
                        prefs.edit().putBoolean("ub_dynamic_color", it).apply()
                        Custom.changed(context)
                    },
                    index = 0,
                    count = 2,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                val shapes = ListItemDefaults.segmentedShapes(1, 2)
                Surface(
                    shape = shapes.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Custom accent color",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (!dynamicColor) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        )
                        Text(
                            text = if (dynamicColor) "Turn off wallpaper dynamic colors to pick a custom accent"
                            else Custom.accentPreset(context).label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        AccentSwatchRow(
                            selectedId = accent,
                            enabled = !dynamicColor,
                            onSelect = {
                                accent = it
                                prefs.edit().putString("ub_accent", it).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }

            item { ExpressiveSectionHeader("Typography") }
            item {
                val fontShapes = ListItemDefaults.segmentedShapes(0, 2)
                val fontChoices = if (hasCustomFont) Custom.FONT_OPTIONS + "Custom" else Custom.FONT_OPTIONS
                Surface(
                    shape = fontShapes.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Launcher font", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (fontChoice == "Custom" && !customFontName.isNullOrBlank()) {
                                "Active across home screen, app drawer, folders, popups, widgets and settings ($customFontName)"
                            } else {
                                "Applies to home screen, app drawer, folders, popups, widgets and settings"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        ExpressiveOptionChips(
                            options = fontChoices,
                            selected = fontChoice,
                            onSelect = { picked ->
                                fontChoice = picked
                                prefs.edit().putString("ub_font", picked).apply()
                                Custom.clearFontCache()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }
            item {
                ExpressiveSettingsRow(
                    title = "Import custom font",
                    subtitle = if (hasCustomFont) {
                        "Loaded: ${customFontName ?: "Custom font"} · Tap to replace (.ttf / .otf)"
                    } else {
                        "Choose any .ttf or .otf font file from your device"
                    },
                    index = 1,
                    count = 2,
                    showChevron = true,
                    onClick = {
                        fontPicker.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream", "*/*"))
                    },
                )
            }

            item { ExpressiveSectionHeader("Surfaces & display") }
            item {
                ExpressiveSliderRow(
                    title = "Background transparency",
                    subtitle = "Scales drawer, dock, and folder surface opacity",
                    value = surfaceAlpha,
                    range = 50..100,
                    valueLabel = { "$it%" },
                    onValueChange = { surfaceAlpha = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_surface_alpha", surfaceAlpha).apply()
                        Custom.changed(context)
                    },
                    index = 0,
                    count = 2,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSwitchRow(
                    title = "Show status bar",
                    subtitle = "Display clock and system icons at the top of the home screen",
                    checked = showStatusBar,
                    onCheckedChange = {
                        showStatusBar = it
                        prefs.edit().putBoolean("ub_status_bar", it).apply()
                        Custom.changed(context)
                    },
                    index = 1,
                    count = 2,
                )
            }

            item { ExpressiveSectionHeader("Motion") }
            item {
                ExpressiveSliderRow(
                    title = "Animation speed",
                    subtitle = when {
                        animSpeed <= 65 -> "Snappy"
                        animSpeed <= 85 -> "Fast"
                        animSpeed <= 115 -> "Balanced"
                        else -> "Relaxed"
                    },
                    value = animSpeed,
                    range = 50..150,
                    step = 25,
                    valueLabel = { String.format("%.2f×", it / 100f) },
                    onValueChange = { animSpeed = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_anim_speed", animSpeed).apply()
                        Custom.changed(context)
                    },
                    enabled = !reducedMotion,
                    index = 0,
                    count = 2,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSwitchRow(
                    title = "Reduced motion",
                    subtitle = "Switch from expressive springs to gentle minimal transitions",
                    checked = reducedMotion,
                    onCheckedChange = {
                        reducedMotion = it
                        prefs.edit().putBoolean("ub_reduced_motion", it).apply()
                        Custom.changed(context)
                    },
                    index = 1,
                    count = 2,
                )
            }
        }
    }
}

/* =========================== 2. HOME SCREEN =========================== */
@Composable
private fun HomeSettingsScreen(
    tick: Int,
    onBack: () -> Unit,
    onRequestReset: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { Custom.prefs(context) }
    val profile = remember(context) { InvariantDeviceProfile.INSTANCE.get(context) }

    var cols by remember(tick) { mutableIntStateOf(profile.numColumns) }
    var rows by remember(tick) { mutableIntStateOf(profile.numRows) }
    var iconScale by remember(tick) { mutableIntStateOf(prefs.getInt("ub_home_icon", 100)) }
    var spacing by remember(tick) { mutableIntStateOf(prefs.getInt("ub_home_spacing", 0)) }
    var labelScale by remember(tick) { mutableIntStateOf(prefs.getInt("ub_home_text", 100)) }
    var showLabels by remember(tick) { mutableStateOf(prefs.getBoolean("pref_desktop_show_labels", true)) }
    var labelColor by remember(tick) { mutableStateOf(prefs.getString("ub_home_label_color", "Auto") ?: "Auto") }
    var sidePad by remember(tick) { mutableIntStateOf(prefs.getInt("ub_padding", 0)) }
    var topPad by remember(tick) { mutableIntStateOf(prefs.getInt("ub_home_top_padding", 0)) }
    var pageInd by remember(tick) { mutableStateOf(prefs.getString("ub_page_indicator", "Pill") ?: "Pill") }
    var lockLayout by remember(tick) { mutableStateOf(prefs.getBoolean("pref_workspace_lock", false)) }
    var wallScroll by remember(tick) { mutableStateOf(prefs.getBoolean("ub_wallpaper_scroll", true)) }
    var autoAdd by remember(tick) { mutableStateOf(prefs.getBoolean("pref_add_icon_to_home", true)) }
    var allowRotate by remember(tick) { mutableStateOf(prefs.getBoolean("pref_allowRotation", false)) }

    var showGridSheet by remember { mutableStateOf(false) }

    CategoryScaffold("Home screen", onBack = onBack, onReset = onRequestReset) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 36.dp,
            ),
        ) {
            item {
                HomeLivePreview(
                    cols = cols,
                    iconScale = iconScale,
                    labelScale = labelScale,
                    showLabels = showLabels,
                    labelColorMode = labelColor,
                    paddingDp = sidePad,
                    pageIndicator = pageInd,
                )
            }

            item { ExpressiveSectionHeader("Grid & spacing") }
            item {
                ExpressiveSettingsRow(
                    title = "Home grid",
                    subtitle = "Columns × rows on your desktop pages",
                    trailingText = "$cols × $rows",
                    index = 0,
                    count = 5,
                    showChevron = true,
                    onClick = { showGridSheet = true },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Icon size",
                    value = iconScale,
                    range = 65..115,
                    valueLabel = { "$it%" },
                    onValueChange = { iconScale = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_home_icon", iconScale).apply()
                        Custom.changed(context)
                    },
                    index = 1,
                    count = 5,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Icon spacing",
                    subtitle = "Extra breathing room around desktop icons",
                    value = spacing,
                    range = 0..20,
                    valueLabel = { "$it dp" },
                    onValueChange = { spacing = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_home_spacing", spacing).apply()
                        profile.onConfigChanged()
                        Custom.changed(context)
                    },
                    index = 2,
                    count = 5,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Horizontal padding",
                    value = sidePad,
                    range = 0..28,
                    valueLabel = { "$it dp" },
                    onValueChange = { sidePad = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_padding", sidePad).apply()
                        profile.onConfigChanged()
                        Custom.changed(context)
                    },
                    index = 3,
                    count = 5,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Top padding",
                    value = topPad,
                    range = 0..32,
                    valueLabel = { "$it dp" },
                    onValueChange = { topPad = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_home_top_padding", topPad).apply()
                        profile.onConfigChanged()
                        Custom.changed(context)
                    },
                    index = 4,
                    count = 5,
                )
            }

            item { ExpressiveSectionHeader("App labels") }
            item {
                ExpressiveSwitchRow(
                    title = "Show app labels",
                    checked = showLabels,
                    onCheckedChange = {
                        showLabels = it
                        prefs.edit().putBoolean("pref_desktop_show_labels", it).apply()
                        Custom.changed(context)
                    },
                    index = 0,
                    count = 3,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Label size",
                    value = labelScale,
                    range = 75..120,
                    valueLabel = { "$it%" },
                    onValueChange = { labelScale = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_home_text", labelScale).apply()
                        Custom.changed(context)
                    },
                    enabled = showLabels,
                    index = 1,
                    count = 3,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                val shapes = ListItemDefaults.segmentedShapes(2, 3)
                Surface(
                    shape = shapes.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Label color", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        ExpressiveOptionChips(
                            options = Custom.LABEL_COLORS,
                            selected = labelColor,
                            onSelect = {
                                labelColor = it
                                prefs.edit().putString("ub_home_label_color", it).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }

            item { ExpressiveSectionHeader("Page indicator") }
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        ExpressiveOptionChips(
                            options = Custom.PAGE_INDICATORS,
                            selected = pageInd,
                            onSelect = {
                                pageInd = it
                                prefs.edit().putString("ub_page_indicator", it).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }

            item { ExpressiveSectionHeader("Behavior") }
            item {
                ExpressiveSwitchRow(
                    title = "Lock home screen layout",
                    subtitle = "Prevent accidental drags, resizes, or removals",
                    checked = lockLayout,
                    onCheckedChange = {
                        lockLayout = it
                        prefs.edit().putBoolean("pref_workspace_lock", it).apply()
                    },
                    index = 0,
                    count = 4,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSwitchRow(
                    title = "Wallpaper scrolling",
                    subtitle = "Shift wallpaper horizontally as you swipe between pages",
                    checked = wallScroll,
                    onCheckedChange = {
                        wallScroll = it
                        prefs.edit().putBoolean("ub_wallpaper_scroll", it).apply()
                        Custom.changed(context)
                    },
                    index = 1,
                    count = 4,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSwitchRow(
                    title = "Add new app icons to Home",
                    checked = autoAdd,
                    onCheckedChange = {
                        autoAdd = it
                        prefs.edit().putBoolean("pref_add_icon_to_home", it).apply()
                    },
                    index = 2,
                    count = 4,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSwitchRow(
                    title = "Allow Home screen rotation",
                    checked = allowRotate,
                    onCheckedChange = {
                        allowRotate = it
                        prefs.edit().putBoolean("pref_allowRotation", it).apply()
                    },
                    index = 3,
                    count = 4,
                )
            }
        }
    }

    if (showGridSheet) {
        ExpressiveGridSheet(
            title = "Home grid",
            colsLabel = "Columns",
            initialCols = cols,
            colsRange = 3..7,
            rowsLabel = "Rows",
            initialRows = rows,
            rowsRange = 4..9,
            onDismiss = { showGridSheet = false },
            onApply = { newCols, newRows ->
                showGridSheet = false
                applyGridSafely(context, newCols, newRows, profile.numDatabaseHotseatIcons) {
                    cols = newCols
                    rows = newRows
                }
            },
        )
    }
}

/* =========================== 3. DOCK =========================== */
@Composable
private fun DockSettingsScreen(
    tick: Int,
    onBack: () -> Unit,
    onRequestReset: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { Custom.prefs(context) }
    val profile = remember(context) { InvariantDeviceProfile.INSTANCE.get(context) }

    var dockEnabled by remember(tick) { mutableStateOf(prefs.getBoolean("ub_dock", true)) }
    var dockCount by remember(tick) { mutableIntStateOf(profile.numShownHotseatIcons) }
    var dockBg by remember(tick) { mutableStateOf(prefs.getString("ub_dock_bg", "None") ?: "None") }
    var dockAlpha by remember(tick) { mutableIntStateOf(prefs.getInt("ub_dock_alpha", 80)) }
    var dockRadius by remember(tick) { mutableIntStateOf(prefs.getInt("ub_dock_radius", 28)) }
    var dockHeight by remember(tick) { mutableIntStateOf(prefs.getInt("ub_dock_height", 100)) }
    var dockPadding by remember(tick) { mutableIntStateOf(prefs.getInt("ub_dock_padding", 12)) }
    var dockSearch by remember(tick) { mutableStateOf(prefs.getBoolean("ub_dock_search", false)) }

    var showCountSheet by remember { mutableStateOf(false) }

    CategoryScaffold("Dock", onBack = onBack, onReset = onRequestReset) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 36.dp,
            ),
        ) {
            item {
                DockLivePreview(
                    enabled = dockEnabled,
                    count = dockCount,
                    bgStyle = dockBg,
                    alpha = dockAlpha,
                    radiusDp = dockRadius,
                    heightScale = dockHeight,
                    paddingDp = dockPadding,
                    dockSearch = dockSearch,
                )
            }

            item { ExpressiveSectionHeader("General") }
            item {
                ExpressiveSwitchRow(
                    title = "Show dock",
                    subtitle = "Keep pinned apps anchored at the bottom of every home page",
                    checked = dockEnabled,
                    onCheckedChange = {
                        dockEnabled = it
                        prefs.edit().putBoolean("ub_dock", it).apply()
                        Custom.changed(context)
                    },
                    index = 0,
                    count = 3,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSettingsRow(
                    title = "Dock icon count",
                    trailingText = "$dockCount",
                    showChevron = true,
                    enabled = dockEnabled,
                    index = 1,
                    count = 3,
                    onClick = { showCountSheet = true },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSwitchRow(
                    title = "Dock search bar",
                    subtitle = "Show a quick search pill inside the dock",
                    checked = dockSearch,
                    enabled = dockEnabled,
                    onCheckedChange = {
                        dockSearch = it
                        prefs.edit().putBoolean("ub_dock_search", it).apply()
                        Custom.changed(context)
                    },
                    index = 2,
                    count = 3,
                )
            }

            item { ExpressiveSectionHeader("Background & dimensions") }
            item {
                val shapes = ListItemDefaults.segmentedShapes(0, 5)
                Surface(
                    shape = shapes.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Dock background", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        ExpressiveOptionChips(
                            options = Custom.DOCK_BGS,
                            selected = dockBg,
                            onSelect = {
                                dockBg = it
                                prefs.edit().putString("ub_dock_bg", it).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }
            item {
                ExpressiveSliderRow(
                    title = "Background opacity",
                    value = dockAlpha,
                    range = 0..100,
                    valueLabel = { "$it%" },
                    enabled = dockEnabled && dockBg != "None",
                    onValueChange = { dockAlpha = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_dock_alpha", dockAlpha).apply()
                        Custom.changed(context)
                    },
                    index = 1,
                    count = 5,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Corner radius",
                    value = dockRadius,
                    range = 0..36,
                    valueLabel = { "$it dp" },
                    enabled = dockEnabled && dockBg != "None",
                    onValueChange = { dockRadius = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_dock_radius", dockRadius).apply()
                        Custom.changed(context)
                    },
                    index = 2,
                    count = 5,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Dock height",
                    value = dockHeight,
                    range = 80..125,
                    valueLabel = { "$it%" },
                    enabled = dockEnabled,
                    onValueChange = { dockHeight = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_dock_height", dockHeight).apply()
                        Custom.changed(context)
                    },
                    index = 3,
                    count = 5,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Dock padding",
                    value = dockPadding,
                    range = 0..24,
                    valueLabel = { "$it dp" },
                    enabled = dockEnabled,
                    onValueChange = { dockPadding = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_dock_padding", dockPadding).apply()
                        Custom.changed(context)
                    },
                    index = 4,
                    count = 5,
                )
            }
        }
    }

    if (showCountSheet) {
        ExpressiveGridSheet(
            title = "Dock icons",
            colsLabel = "Icons",
            initialCols = dockCount,
            colsRange = 3..7,
            onDismiss = { showCountSheet = false },
            onApply = { newCount, _ ->
                showCountSheet = false
                applyGridSafely(context, profile.numColumns, profile.numRows, newCount) {
                    dockCount = newCount
                }
            },
        )
    }
}

/* =========================== 4. APP DRAWER =========================== */
@Composable
private fun DrawerSettingsScreen(
    tick: Int,
    onBack: () -> Unit,
    onRequestReset: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { Custom.prefs(context) }
    val profile = remember(context) { InvariantDeviceProfile.INSTANCE.get(context) }

    var columns by remember(tick) { mutableIntStateOf(prefs.getInt("ub_columns", profile.numAllAppsColumns)) }
    var visibleRows by remember(tick) {
        mutableIntStateOf(prefs.getInt("ub_visible_rows", profile.getDeviceProfile(context).maxAllAppsRowCount.coerceIn(4, 10)))
    }
    var drawerBg by remember(tick) { mutableStateOf(prefs.getString("ub_drawer_bg", "Dynamic") ?: "Dynamic") }
    var drawerAlpha by remember(tick) { mutableIntStateOf(prefs.getInt("ub_alpha", 96)) }
    var drawerBlur by remember(tick) { mutableIntStateOf(prefs.getInt("ub_drawer_blur", 0)) }
    var sortMode by remember(tick) { mutableStateOf(prefs.getString("ub_drawer_sort", "Name (A–Z)") ?: "Name (A–Z)") }
    var showSearch by remember(tick) { mutableStateOf(prefs.getBoolean("ub_search", true)) }
    var searchStyle by remember(tick) { mutableStateOf(prefs.getString("ub_drawer_search_style", "Pill") ?: "Pill") }
    var openKeyboard by remember(tick) { mutableStateOf(prefs.getBoolean("pref_drawer_open_keyboard", false)) }
    var iconScale by remember(tick) { mutableIntStateOf(prefs.getInt("ub_drawer_icon", 100)) }
    var labelScale by remember(tick) { mutableIntStateOf(prefs.getInt("ub_drawer_text", 100)) }
    var showLabels by remember(tick) { mutableStateOf(prefs.getBoolean("pref_drawer_show_labels", true)) }
    var openAnim by remember(tick) { mutableStateOf(prefs.getString("ub_drawer_anim", "Spring") ?: "Spring") }

    var showSortSheet by remember { mutableStateOf(false) }

    CategoryScaffold("App drawer", onBack = onBack, onReset = onRequestReset) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 36.dp,
            ),
        ) {
            item {
                DrawerLivePreview(
                    columns = columns,
                    bgStyle = drawerBg,
                    opacity = drawerAlpha,
                    showSearch = showSearch,
                    searchStyle = searchStyle,
                )
            }

            item { ExpressiveSectionHeader("Grid") }
            item {
                ExpressiveSliderRow(
                    title = "Columns",
                    value = columns,
                    range = 3..8,
                    valueLabel = { "$it" },
                    onValueChange = { columns = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_columns", columns).apply()
                        profile.onConfigChanged()
                        Custom.changed(context)
                    },
                    index = 0,
                    count = 2,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Visible rows",
                    value = visibleRows,
                    range = 4..10,
                    valueLabel = { "$it" },
                    onValueChange = { visibleRows = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_visible_rows", visibleRows).apply()
                        profile.onConfigChanged()
                        Custom.changed(context)
                    },
                    index = 1,
                    count = 2,
                )
            }

            item { ExpressiveSectionHeader("Background & blur") }
            item {
                val shapes = ListItemDefaults.segmentedShapes(0, 3)
                Surface(
                    shape = shapes.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Background color", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        ExpressiveOptionChips(
                            options = Custom.DRAWER_BGS,
                            selected = drawerBg,
                            onSelect = {
                                drawerBg = it
                                prefs.edit().putString("ub_drawer_bg", it).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }
            item {
                ExpressiveSliderRow(
                    title = "Background opacity",
                    value = drawerAlpha,
                    range = 0..100,
                    valueLabel = { "$it%" },
                    onValueChange = { drawerAlpha = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_alpha", drawerAlpha).apply()
                        Custom.changed(context)
                    },
                    index = 1,
                    count = 3,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Backdrop blur",
                    subtitle = "Frosted wallpaper blur behind the drawer (Android 12+)",
                    value = drawerBlur,
                    range = 0..100,
                    valueLabel = { if (it == 0) "Off" else "$it%" },
                    onValueChange = { drawerBlur = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_drawer_blur", drawerBlur).apply()
                        Custom.changed(context)
                    },
                    index = 2,
                    count = 3,
                )
            }

            item { ExpressiveSectionHeader("Sorting & visibility") }
            item {
                ExpressiveSettingsRow(
                    title = "Sort apps by",
                    trailingText = sortMode,
                    showChevron = true,
                    index = 0,
                    count = 2,
                    onClick = { showSortSheet = true },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSettingsRow(
                    title = "Hidden & protected apps",
                    subtitle = "Hide apps from the drawer or lock them with biometrics",
                    showChevron = true,
                    index = 1,
                    count = 2,
                    onClick = { context.startActivity(Intent(context, TrustAppsActivity::class.java)) },
                )
            }

            item { ExpressiveSectionHeader("Search bar") }
            item {
                ExpressiveSwitchRow(
                    title = "Show search bar",
                    checked = showSearch,
                    onCheckedChange = {
                        showSearch = it
                        prefs.edit().putBoolean("ub_search", it).apply()
                        Custom.changed(context)
                    },
                    index = 0,
                    count = 3,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                val shapes = ListItemDefaults.segmentedShapes(1, 3)
                Surface(
                    shape = shapes.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Search bar style", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        ExpressiveOptionChips(
                            options = Custom.DRAWER_SEARCH_STYLES,
                            selected = searchStyle,
                            onSelect = {
                                searchStyle = it
                                prefs.edit().putString("ub_drawer_search_style", it).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }
            item {
                ExpressiveSwitchRow(
                    title = "Auto-open keyboard",
                    subtitle = "Focus the search bar immediately when opening the app drawer",
                    checked = openKeyboard,
                    enabled = showSearch,
                    onCheckedChange = {
                        openKeyboard = it
                        prefs.edit().putBoolean("pref_drawer_open_keyboard", it).apply()
                    },
                    index = 2,
                    count = 3,
                )
            }

            item { ExpressiveSectionHeader("Icons, labels & motion") }
            item {
                ExpressiveSliderRow(
                    title = "Icon size",
                    value = iconScale,
                    range = 65..115,
                    valueLabel = { "$it%" },
                    onValueChange = { iconScale = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_drawer_icon", iconScale).apply()
                        Custom.changed(context)
                    },
                    index = 0,
                    count = 4,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Label size",
                    value = labelScale,
                    range = 75..120,
                    valueLabel = { "$it%" },
                    enabled = showLabels,
                    onValueChange = { labelScale = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_drawer_text", labelScale).apply()
                        Custom.changed(context)
                    },
                    index = 1,
                    count = 4,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSwitchRow(
                    title = "Show app labels",
                    checked = showLabels,
                    onCheckedChange = {
                        showLabels = it
                        prefs.edit().putBoolean("pref_drawer_show_labels", it).apply()
                        Custom.changed(context)
                    },
                    index = 2,
                    count = 4,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                val shapes = ListItemDefaults.segmentedShapes(3, 4)
                Surface(
                    shape = shapes.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Opening animation", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        ExpressiveOptionChips(
                            options = Custom.DRAWER_ANIMS,
                            selected = openAnim,
                            onSelect = {
                                openAnim = it
                                prefs.edit().putString("ub_drawer_anim", it).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        ExpressiveChoiceSheet(
            title = "Sort apps by",
            options = Custom.DRAWER_SORTS.map { it to it },
            selectedKey = sortMode,
            onDismiss = { showSortSheet = false },
            onSelect = { chosen ->
                showSortSheet = false
                sortMode = chosen
                prefs.edit().putString("ub_drawer_sort", chosen).apply()
                Custom.changed(context)
            },
        )
    }
}

/* =========================== 5. ICONS =========================== */
@Composable
private fun IconsSettingsScreen(
    tick: Int,
    onBack: () -> Unit,
    onRequestReset: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { Custom.prefs(context) }

    var pack by remember(tick) { mutableStateOf(prefs.getString("ub_pack", "") ?: "") }
    var shape by remember(tick) { mutableStateOf(prefs.getString("ub_shape", "System") ?: "System") }
    var themedHome by remember(tick) { mutableStateOf(prefs.getBoolean("themed_icons", false)) }
    var themedDrawer by remember(tick) { mutableStateOf(prefs.getBoolean("pref_allapps_themed_icons", false)) }
    var autoMask by remember(tick) { mutableStateOf(prefs.getBoolean("ub_icon_mask", false)) }

    var showPackSheet by remember { mutableStateOf(false) }
    val packs = remember(showPackSheet) { listOf("" to "System default") + installedPacks(context) }
    val packLabel = remember(pack, packs) {
        packs.firstOrNull { it.first == pack }?.second ?: "System default"
    }

    CategoryScaffold("Icons", onBack = onBack, onReset = onRequestReset) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 36.dp,
            ),
        ) {
            item {
                IconsLivePreview(
                    shapeName = shape,
                    themedIcons = themedHome,
                    autoMask = autoMask,
                )
            }

            item { ExpressiveSectionHeader("Icon packs & per-app editing") }
            item {
                ExpressiveSettingsRow(
                    title = "Icon pack",
                    subtitle = "Apply installed ADW / Nova compatible icon packs",
                    trailingText = packLabel,
                    showChevron = true,
                    index = 0,
                    count = 2,
                    onClick = { showPackSheet = true },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSettingsRow(
                    title = "App icons and labels",
                    subtitle = "Override individual app icons or rename apps",
                    showChevron = true,
                    index = 1,
                    count = 2,
                    onClick = { context.startActivity(Intent(context, IconPicker::class.java)) },
                )
            }

            item { ExpressiveSectionHeader("Adaptive shape") }
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        ExpressiveOptionChips(
                            options = Custom.ICON_SHAPES,
                            selected = shape,
                            onSelect = {
                                shape = it
                                prefs.edit().putString("ub_shape", it).apply()
                                Custom.iconsChanged(context)
                            },
                        )
                    }
                }
            }

            item { ExpressiveSectionHeader("Theming & masking") }
            item {
                ExpressiveSwitchRow(
                    title = "Themed icons on Home",
                    subtitle = "Tint monochrome adaptive icons with your active palette",
                    checked = themedHome,
                    onCheckedChange = {
                        themedHome = it
                        prefs.edit().putBoolean("themed_icons", it).apply()
                        Custom.changed(context)
                    },
                    index = 0,
                    count = 4,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSwitchRow(
                    title = "Themed icons in App drawer",
                    checked = themedDrawer,
                    onCheckedChange = {
                        themedDrawer = it
                        prefs.edit().putBoolean("pref_allapps_themed_icons", it).apply()
                        Custom.changed(context)
                    },
                    index = 1,
                    count = 4,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSwitchRow(
                    title = "Automatic icon masking",
                    subtitle = "Wrap legacy or irregular icons onto a uniform adaptive plate",
                    checked = autoMask,
                    onCheckedChange = {
                        autoMask = it
                        prefs.edit().putBoolean("ub_icon_mask", it).apply()
                        Custom.iconsChanged(context)
                    },
                    index = 2,
                    count = 4,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSettingsRow(
                    title = "Notification dots",
                    subtitle = "Manage system notification access for icon badges",
                    showChevron = true,
                    index = 3,
                    count = 4,
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    },
                )
            }
        }
    }

    if (showPackSheet) {
        ExpressiveChoiceSheet(
            title = "Icon pack",
            subtitle = if (packs.size == 1) "Install an icon pack from your app store to see it here" else null,
            options = packs,
            selectedKey = pack,
            onDismiss = { showPackSheet = false },
            onSelect = { chosen ->
                showPackSheet = false
                pack = chosen
                prefs.edit().putString("ub_pack", chosen).apply()
                Custom.iconsChanged(context)
            },
        )
    }
}

/* =========================== 6. FOLDERS =========================== */
@Composable
private fun FoldersSettingsScreen(
    tick: Int,
    onBack: () -> Unit,
    onRequestReset: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { Custom.prefs(context) }
    val profile = remember(context) { InvariantDeviceProfile.INSTANCE.get(context) }

    var shape by remember(tick) { mutableStateOf(prefs.getString("ub_folder_shape", "Circle") ?: "Circle") }
    var bgStyle by remember(tick) { mutableStateOf(prefs.getString("ub_folder_bg", "Dynamic") ?: "Dynamic") }
    var fCols by remember(tick) { mutableIntStateOf(prefs.getInt("ub_folder_cols", 4)) }
    var fRows by remember(tick) { mutableIntStateOf(prefs.getInt("ub_folder_rows", 4)) }
    var preview by remember(tick) { mutableStateOf(prefs.getString("ub_folder_preview", "Grid") ?: "Grid") }
    var anim by remember(tick) { mutableStateOf(prefs.getString("ub_folder_anim", "Spring") ?: "Spring") }
    var showLabel by remember(tick) { mutableStateOf(prefs.getBoolean("ub_folder_label_show", true)) }
    var labelSize by remember(tick) { mutableIntStateOf(prefs.getInt("ub_folder_label_size", 100)) }

    var showGridSheet by remember { mutableStateOf(false) }

    CategoryScaffold("Folders", onBack = onBack, onReset = onRequestReset) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 36.dp,
            ),
        ) {
            item {
                FolderLivePreview(
                    shapeName = shape,
                    bgStyle = bgStyle,
                    previewStyle = preview,
                    showLabel = showLabel,
                    labelScale = labelSize,
                )
            }

            item { ExpressiveSectionHeader("Shape & background") }
            item {
                val s0 = ListItemDefaults.segmentedShapes(0, 2)
                Surface(
                    shape = s0.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Folder shape", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        ExpressiveOptionChips(
                            options = Custom.FOLDER_SHAPES,
                            selected = shape,
                            onSelect = {
                                shape = it
                                prefs.edit().putString("ub_folder_shape", it).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }
            item {
                val s1 = ListItemDefaults.segmentedShapes(1, 2)
                Surface(
                    shape = s1.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Folder background", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        ExpressiveOptionChips(
                            options = Custom.FOLDER_BGS,
                            selected = bgStyle,
                            onSelect = {
                                bgStyle = it
                                prefs.edit().putString("ub_folder_bg", it).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }

            item { ExpressiveSectionHeader("Preview & grid") }
            item {
                ExpressiveSettingsRow(
                    title = "Folder grid",
                    subtitle = "Columns × rows inside opened folders",
                    trailingText = "$fCols × $fRows",
                    showChevron = true,
                    index = 0,
                    count = 3,
                    onClick = { showGridSheet = true },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                val s1 = ListItemDefaults.segmentedShapes(1, 3)
                Surface(
                    shape = s1.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Preview style", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        ExpressiveOptionChips(
                            options = Custom.FOLDER_PREVIEWS,
                            selected = preview,
                            onSelect = {
                                preview = it
                                prefs.edit().putString("ub_folder_preview", it).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }
            item {
                val s2 = ListItemDefaults.segmentedShapes(2, 3)
                Surface(
                    shape = s2.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Opening animation", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        ExpressiveOptionChips(
                            options = Custom.FOLDER_ANIMS,
                            selected = anim,
                            onSelect = {
                                anim = it
                                prefs.edit().putString("ub_folder_anim", it).apply()
                                Custom.changed(context)
                            },
                        )
                    }
                }
            }

            item { ExpressiveSectionHeader("Labels") }
            item {
                ExpressiveSwitchRow(
                    title = "Show folder labels",
                    checked = showLabel,
                    onCheckedChange = {
                        showLabel = it
                        prefs.edit().putBoolean("ub_folder_label_show", it).apply()
                        Custom.changed(context)
                    },
                    index = 0,
                    count = 2,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSliderRow(
                    title = "Folder label size",
                    value = labelSize,
                    range = 75..125,
                    valueLabel = { "$it%" },
                    enabled = showLabel,
                    onValueChange = { labelSize = it },
                    onValueChangeFinished = {
                        prefs.edit().putInt("ub_folder_label_size", labelSize).apply()
                        Custom.changed(context)
                    },
                    index = 1,
                    count = 2,
                )
            }
        }
    }

    if (showGridSheet) {
        ExpressiveGridSheet(
            title = "Folder grid",
            colsLabel = "Columns",
            initialCols = fCols,
            colsRange = 3..5,
            rowsLabel = "Rows",
            initialRows = fRows,
            rowsRange = 3..5,
            onDismiss = { showGridSheet = false },
            onApply = { c, r ->
                showGridSheet = false
                fCols = c
                fRows = r
                prefs.edit().putInt("ub_folder_cols", c).putInt("ub_folder_rows", r).apply()
                profile.onConfigChanged()
                Custom.changed(context)
            },
        )
    }
}

/* =========================== 7. GESTURES =========================== */
@Composable
private fun GesturesSettingsScreen(
    tick: Int,
    onBack: () -> Unit,
    onRequestReset: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { Custom.prefs(context) }

    val singleFinger = listOf(
        Triple("ub_up", "Swipe up", "App drawer"),
        Triple("ub_down", "Swipe down", "None"),
        Triple("ub_double", "Double tap", "None"),
    )
    val multiFinger = listOf(
        Triple("ub_pinch_in", "Pinch in", "None"),
        Triple("ub_pinch_out", "Pinch out", "None"),
        Triple("ub_two_up", "Two-finger swipe up", "None"),
        Triple("ub_two_down", "Two-finger swipe down", "None"),
    )

    var editingKey by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pickingAppForKey by remember { mutableStateOf<String?>(null) }
    var accessibilityConfirm by remember { mutableStateOf<Pair<String, String>?>(null) }
    var appList by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    fun displayAction(key: String, def: String): String {
        val raw = prefs.getString(key, def) ?: def
        val cn = ComponentName.unflattenFromString(raw) ?: return raw
        return runCatching { context.packageManager.getActivityInfo(cn, 0).loadLabel(context.packageManager).toString() }
            .getOrDefault("App unavailable")
    }

    LaunchedEffect(pickingAppForKey) {
        if (pickingAppForKey != null && appList.isEmpty()) {
            Executors.UI_HELPER_EXECUTOR.execute {
                val filter = HiddenAppsFilter(context)
                val items = context.getSystemService(LauncherApps::class.java)
                    .getActivityList(null, Process.myUserHandle())
                    .filter { filter.shouldShowApp(it.componentName) }
                    .map { it.componentName.flattenToString() to it.label.toString() }
                    .sortedBy { it.second.lowercase() }
                Executors.MAIN_EXECUTOR.execute { appList = items }
            }
        }
    }

    CategoryScaffold("Gestures", subtitle = "On empty home screen space", onBack = onBack, onReset = onRequestReset) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 36.dp,
            ),
        ) {
            item { ExpressiveSectionHeader("Single finger") }
            itemsIndexed(singleFinger, key = { _, g -> g.first }) { idx, (key, title, def) ->
                val summary = remember(tick, key) { displayAction(key, def) }
                ExpressiveSettingsRow(
                    title = title,
                    trailingText = summary,
                    showChevron = true,
                    index = idx,
                    count = singleFinger.size,
                    onClick = { editingKey = key to title },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }

            item { ExpressiveSectionHeader("Pinch & two-finger") }
            itemsIndexed(multiFinger, key = { _, g -> g.first }) { idx, (key, title, def) ->
                val summary = remember(tick, key) { displayAction(key, def) }
                ExpressiveSettingsRow(
                    title = title,
                    trailingText = summary,
                    showChevron = true,
                    index = idx,
                    count = multiFinger.size,
                    onClick = { editingKey = key to title },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }
    }

    editingKey?.let { (key, title) ->
        val raw = prefs.getString(key, if (key == "ub_up") "App drawer" else "None") ?: "None"
        val selected = if (raw.contains("/")) "Open app" else raw
        ExpressiveChoiceSheet(
            title = title,
            options = Custom.GESTURE_ACTIONS.map { it to it },
            selectedKey = selected,
            onDismiss = { editingKey = null },
            onSelect = { chosen ->
                editingKey = null
                when {
                    chosen == "Open app" -> pickingAppForKey = key
                    Gestures.requiresAccessibility(chosen) -> accessibilityConfirm = key to chosen
                    else -> prefs.edit().putString(key, chosen).apply()
                }
            },
        )
    }

    pickingAppForKey?.let { key ->
        ExpressiveChoiceSheet(
            title = "Choose an app",
            options = appList,
            selectedKey = prefs.getString(key, "") ?: "",
            onDismiss = { pickingAppForKey = null },
            onSelect = { comp ->
                pickingAppForKey = null
                prefs.edit().putString(key, comp).apply()
            },
        )
    }

    accessibilityConfirm?.let { (key, action) ->
        AlertDialog(
            onDismissRequest = { accessibilityConfirm = null },
            title = { Text(action, style = MaterialTheme.typography.headlineSmallEmphasized) },
            text = { Text(context.getString(R.string.ub_service_info), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = {
                        prefs.edit().putString(key, action).apply()
                        accessibilityConfirm = null
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Use action") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { accessibilityConfirm = null },
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Cancel") }
            },
        )
    }
}

/* =========================== 8. BACKUP & PRESETS =========================== */
@Composable
private fun BackupPresetsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) Backup.run(context, uri, restore = false)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingRestoreUri = uri
    }
    val exportPresetLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) Backup.runPreset(context, uri, importPreset = false)
    }
    val importPresetLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) Backup.runPreset(context, uri, importPreset = true)
    }

    CategoryScaffold("Backup & presets", onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 36.dp,
            ),
        ) {
            item { ExpressiveSectionHeader("Full layout backups") }
            item {
                ExpressiveSettingsRow(
                    title = "Export backup",
                    subtitle = "Save home screen layout, folders, custom icons, and all settings",
                    showChevron = true,
                    index = 0,
                    count = 2,
                    onClick = { exportBackupLauncher.launch("Unbound.json") },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSettingsRow(
                    title = "Restore backup",
                    subtitle = "Replace your current layout and settings from an Unbound backup",
                    showChevron = true,
                    index = 1,
                    count = 2,
                    onClick = { importBackupLauncher.launch(arrayOf("*/*")) },
                )
            }

            item { ExpressiveSectionHeader("Customization presets") }
            item {
                ExpressiveSettingsRow(
                    title = "Export customization preset",
                    subtitle = "Share your theme, dock, folder, drawer, and gesture setup without app icons",
                    showChevron = true,
                    index = 0,
                    count = 2,
                    onClick = { exportPresetLauncher.launch("Unbound-Preset.json") },
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            item {
                ExpressiveSettingsRow(
                    title = "Import customization preset",
                    subtitle = "Apply visual and behavior settings while keeping your home layout untouched",
                    showChevron = true,
                    index = 1,
                    count = 2,
                    onClick = { importPresetLauncher.launch(arrayOf("*/*")) },
                )
            }
        }
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("Restore backup?", style = MaterialTheme.typography.headlineSmallEmphasized) },
            text = {
                Text(
                    "This replaces your current layout and appearance. Use only a backup you trust. Missing apps will be skipped.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreUri = null
                        Backup.run(context, uri, restore = true)
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Restore") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { pendingRestoreUri = null },
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Cancel") }
            },
        )
    }
}

private fun applyGridSafely(
    context: Context,
    cols: Int,
    rows: Int,
    dockIcons: Int,
    onApplied: () -> Unit,
) {
    val app = LauncherAppState.getInstance(context)
    val profile = InvariantDeviceProfile.INSTANCE.get(context)
    val prefs = Custom.prefs(context)
    Executors.MODEL_EXECUTOR.execute {
        val fits = runCatching {
            app.model.modelDbController.query(
                arrayOf("_id"),
                "(container=-100 AND (cellX+spanX>? OR cellY+spanY>?)) OR (container=-101 AND screen>=?)",
                arrayOf("$cols", "$rows", "$dockIcons"),
                null,
            ).use { !it.moveToFirst() }
        }.getOrDefault(false)
        Executors.MAIN_EXECUTOR.execute {
            if (!fits) {
                Toast.makeText(context, "Move items out of the removed cells first.", Toast.LENGTH_LONG).show()
            } else {
                prefs.edit()
                    .putInt("ub_cols", cols)
                    .putInt("ub_rows", rows)
                    .putInt("ub_count", dockIcons)
                    .apply()
                DeviceGridState(cols, rows, dockIcons, profile.deviceType, profile.dbFile, profile.gridType)
                    .writeToPrefs(context.applicationContext)
                profile.onConfigChanged()
                Custom.changed(context)
                onApplied()
            }
        }
    }
}
