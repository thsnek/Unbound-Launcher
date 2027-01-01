package com.android.launcher3.settings.ui

import android.graphics.Typeface
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.launcher3.Custom
import com.android.launcher3.Fonts
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FontsSettingsScreen(
    tick: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val activeId = remember(tick) { Custom.fontChoice(context) }
    val activeName = remember(tick) { Fonts.activeDisplayName(context) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var googleCatalog by remember { mutableStateOf<List<Fonts.FontEntry>>(emptyList()) }
    var deviceFonts by remember { mutableStateOf<List<Fonts.FontEntry>>(emptyList()) }
    var downloadedFonts by remember(tick) { mutableStateOf(Fonts.listDownloaded(context)) }
    var catalogLoading by remember { mutableStateOf(true) }
    var catalogError by remember { mutableStateOf(false) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }

    fun refreshCatalog(force: Boolean) {
        scope.launch {
            catalogLoading = true
            catalogError = false
            val (google, device) = withContext(Dispatchers.IO) {
                val g = Fonts.fetchGoogleCatalog(context, forceRefresh = force)
                val d = Fonts.loadDeviceFonts()
                g to d
            }
            googleCatalog = google
            deviceFonts = device
            downloadedFonts = withContext(Dispatchers.IO) { Fonts.listDownloaded(context) }
            catalogLoading = false
            catalogError = google.isEmpty()
        }
    }

    LaunchedEffect(Unit) {
        refreshCatalog(force = false)
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                val displayName = runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                }.getOrNull()
                Custom.importCustomFont(context, uri, displayName)
            }
            Toast.makeText(
                context,
                if (ok) "Custom font applied across Unbound" else "Couldn't load font — pick a valid .ttf or .otf file",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    // Merge and deduplicate: Default (Roboto Flex) -> Downloaded -> Bundled -> Online Google Fonts -> System -> Device fonts
    val allEntries = remember(googleCatalog, deviceFonts, downloadedFonts) {
        val seenNames = HashSet<String>()
        val result = ArrayList<Fonts.FontEntry>(googleCatalog.size + deviceFonts.size + 40)
        val defaultEntry = Fonts.BUNDLED.firstOrNull { it.id == Fonts.DEFAULT_FONT_ID }
        if (defaultEntry != null && seenNames.add(defaultEntry.name.lowercase())) {
            result.add(defaultEntry)
        }
        for (d in downloadedFonts) {
            if (seenNames.add(d.name.lowercase())) result.add(d)
        }
        for (b in Fonts.BUNDLED) {
            if (seenNames.add(b.name.lowercase())) result.add(b)
        }
        for (s in Fonts.SYSTEM_STYLES) {
            if (seenNames.add(s.name.lowercase())) result.add(s)
        }
        for (g in googleCatalog) {
            if (seenNames.add(g.name.lowercase())) result.add(g)
        }
        for (dev in deviceFonts) {
            result.add(dev)
        }
        result
    }

    val filteredEntries = remember(allEntries, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        allEntries.filter { entry ->
            val catMatch = when (selectedCategory) {
                "All" -> entry.source != Fonts.Source.DEVICE || q.isNotEmpty()
                "Installed" -> entry.source == Fonts.Source.SYSTEM ||
                    entry.source == Fonts.Source.BUNDLED ||
                    entry.source == Fonts.Source.DOWNLOADED ||
                    entry.source == Fonts.Source.CUSTOM
                "Device" -> entry.source == Fonts.Source.DEVICE
                else -> entry.category.equals(selectedCategory, ignoreCase = true)
            }
            catMatch && (q.isEmpty() || entry.name.lowercase().contains(q) || entry.category.lowercase().contains(q))
        }
    }

    val totalCount = allEntries.size

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = "Fonts",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = {
                    Text(
                        text = if (catalogLoading) "Loading Google Fonts & device library…"
                        else "$totalCount fonts available · Active: $activeName",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { ExpressiveBackButton(onBack) },
                actions = {
                    FilledTonalIconButton(
                        onClick = { refreshCatalog(force = true) },
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh font library")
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
            // Live active font preview + Import actions
            item(key = "font_preview") {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "ACTIVE FONT",
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Surface(
                                shape = RoundedCornerShape(100),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = activeName,
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Text(
                            text = "Unbound Launcher",
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "12:34 · Messages, Camera, Settings, Music — Pack my box with five dozen liquor jugs.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    filePicker.launch(
                                        arrayOf(
                                            "font/*",
                                            "application/x-font-ttf",
                                            "application/x-font-otf",
                                            "application/octet-stream",
                                            "*/*",
                                        )
                                    )
                                },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Import .ttf / .otf", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    urlInput = ""
                                    showUrlDialog = true
                                },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("From URL", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Search bar
            item(key = "font_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (totalCount > 50) "Search $totalCount fonts (Google Fonts, device…)"
                            else "Search fonts"
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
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
                        unfocusedBorderColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                )
            }

            // Category filter pills
            item(key = "font_categories") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    items(Fonts.CATEGORIES, key = { it }) { category ->
                        TonalToggleButton(
                            checked = selectedCategory == category,
                            onCheckedChange = { if (it) selectedCategory = category },
                            shapes = ToggleButtonDefaults.shapes(),
                        ) {
                            Text(category, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (catalogLoading) {
                item(key = "catalog_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ContainedLoadingIndicator(modifier = Modifier.size(28.dp))
                        Text(
                            text = "Fetching full Google Fonts library…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (catalogError) {
                item(key = "catalog_offline") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Offline — showing built-in & device fonts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { refreshCatalog(force = true) }) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            if (filteredEntries.isEmpty()) {
                item(key = "no_fonts") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "No matching fonts in list",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (searchQuery.trim().length >= 2) {
                            FilledTonalButton(
                                onClick = {
                                    val queryName = searchQuery.trim()
                                    downloadingId = "query:$queryName"
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            Fonts.downloadAndApplyGoogleFont(context, queryName)
                                        }
                                        downloadingId = null
                                        downloadedFonts = withContext(Dispatchers.IO) { Fonts.listDownloaded(context) }
                                        Toast.makeText(
                                            context,
                                            if (ok) "Applied $queryName" else "Couldn't find \"$queryName\" on Google Fonts",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text("Try downloading \"${searchQuery.trim()}\"")
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(filteredEntries, key = { _, e -> e.id }) { idx, entry ->
                    val isSelected = activeId == entry.id ||
                        (entry.source == Fonts.Source.GOOGLE_ONLINE && activeId == "downloaded:${Fonts.slug(entry.name)}")
                    val isBusy = downloadingId == entry.id

                    FontBrowserRow(
                        entry = entry,
                        selected = isSelected,
                        busy = isBusy,
                        index = idx,
                        count = filteredEntries.size,
                        onClick = {
                            if (downloadingId != null) return@FontBrowserRow
                            when (entry.source) {
                                Fonts.Source.SYSTEM,
                                Fonts.Source.BUNDLED,
                                Fonts.Source.DEVICE -> {
                                    Fonts.applyFont(context, entry.id, entry.name)
                                }
                                Fonts.Source.DOWNLOADED -> {
                                    val slugKey = entry.id.removePrefix("downloaded:")
                                    Fonts.applyFont(context, entry.id, entry.name, "downloaded_fonts/$slugKey.ttf")
                                }
                                Fonts.Source.CUSTOM -> {
                                    Fonts.applyFont(context, entry.id, entry.name)
                                }
                                Fonts.Source.GOOGLE_ONLINE -> {
                                    downloadingId = entry.id
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            Fonts.downloadAndApplyGoogleFont(context, entry.name, entry.category)
                                        }
                                        downloadingId = null
                                        if (ok) {
                                            downloadedFonts = withContext(Dispatchers.IO) { Fonts.listDownloaded(context) }
                                            Toast.makeText(context, "${entry.name} applied", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Couldn't download ${entry.name}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }
        }
    }

    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            title = { Text("Download font from URL", style = MaterialTheme.typography.headlineSmallEmphasized) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a direct HTTPS link to any .ttf or .otf font file.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text("https://example.com/MyFont.ttf") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val url = urlInput.trim()
                        showUrlDialog = false
                        if (url.startsWith("https://")) {
                            downloadingId = "url"
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    Fonts.downloadAndApplyDirectUrl(context, url)
                                }
                                downloadingId = null
                                downloadedFonts = withContext(Dispatchers.IO) { Fonts.listDownloaded(context) }
                                Toast.makeText(
                                    context,
                                    if (ok) "Font downloaded and applied" else "Couldn't load font from that URL",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        } else {
                            Toast.makeText(context, "URL must start with https://", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text("Download")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showUrlDialog = false },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun FontBrowserRow(
    entry: Fonts.FontEntry,
    selected: Boolean,
    busy: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var previewTf by remember(entry.id) { mutableStateOf<Typeface?>(null) }

    LaunchedEffect(entry.id) {
        previewTf = withContext(Dispatchers.IO) {
            Fonts.loadPreviewTypeface(context, entry)
        }
    }

    val previewFamily = remember(previewTf) { previewTf?.let { FontFamily(it) } }
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    val colors = ListItemDefaults.segmentedColors(
        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
    )

    val tagText = when (entry.source) {
        Fonts.Source.SYSTEM -> "System"
        Fonts.Source.BUNDLED -> "Built-in · ${entry.category}"
        Fonts.Source.DOWNLOADED -> "Downloaded · ${entry.category}"
        Fonts.Source.GOOGLE_ONLINE -> "Google Fonts · ${entry.category}"
        Fonts.Source.DEVICE -> "Device font"
        Fonts.Source.CUSTOM -> "Imported"
    }

    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        colors = colors,
        modifier = modifier.fillMaxWidth(),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = previewFamily ?: MaterialTheme.typography.titleMedium.fontFamily,
                        fontSize = 17.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (previewFamily != null) "AaBbCc 123 · $tagText" else tagText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = previewFamily ?: MaterialTheme.typography.bodySmall.fontFamily,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        trailingContent = {
            when {
                busy -> {
                    ContainedLoadingIndicator(modifier = Modifier.size(28.dp))
                }
                selected -> {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                entry.source == Fonts.Source.GOOGLE_ONLINE -> {
                    Icon(
                        painter = painterResource(R.drawable.ub_updates),
                        contentDescription = "Download font",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                else -> {}
            }
        },
    )
}
