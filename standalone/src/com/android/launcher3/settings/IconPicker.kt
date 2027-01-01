package com.android.launcher3.settings

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.launcher3.Custom
import com.android.launcher3.LauncherAppState
import com.android.launcher3.icons.BitmapInfo
import com.android.launcher3.icons.FastBitmapDrawable
import com.android.launcher3.lineage.trust.HiddenAppsFilter
import com.android.launcher3.settings.ui.ExpressiveBackButton
import com.android.launcher3.settings.ui.ExpressiveSettingsRow
import com.android.launcher3.settings.ui.UnboundExpressiveTheme
import com.android.launcher3.util.Executors
import java.io.File
import java.text.Collator

internal data class AppRow(
    val entry: LauncherActivityInfo,
    val original: String,
    val label: String,
    val image: String?,
) {
    val key = entry.componentName.flattenToString()
}

internal fun Context.preview(
    row: AppRow,
    draft: Bitmap? = null,
    reset: Boolean = false,
    size: Int = 192,
): Drawable {
    val cached = LauncherAppState.getInstance(applicationContext).iconCache
        .peekInMemoryEntry(row.entry.componentName, Process.myUserHandle())?.bitmap
        ?.takeUnless { it.isLowRes }
    val prefs = Custom.prefs(this)
    val pack = prefs.getString("ub_pack", "").orEmpty()
    val shape = prefs.getString("ub_shape", "System").orEmpty()
    val mask = prefs.getBoolean("ub_icon_mask", false)
    val image = draft ?: if (reset) null else row.image?.let { BitmapFactory.decodeFile(File(filesDir, it).path) }
    if (image == null && pack.isEmpty() && shape == "System" && !mask) {
        val themed = prefs.getBoolean("pref_allapps_themed_icons", false) &&
            com.android.launcher3.graphics.ThemeManager.INSTANCE[this].isMonoThemeEnabled
        return cached?.newIcon(this, if (themed) BitmapInfo.FLAG_THEMED else 0)
            ?: row.entry.getIcon(0)
    }
    val fallback = cached?.icon ?: if (image == null) {
        val source = row.entry.getIcon(0)
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            source.setBounds(0, 0, size, size)
            source.draw(Canvas(it))
        }
    } else null
    return FastBitmapDrawable(Custom.renderIcon(this, row.key, pack, shape, image, fallback, size, mask))
}

internal fun Drawable.toComposeBitmap(sizePx: Int = 96): ImageBitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    setBounds(0, 0, sizePx, sizePx)
    draw(canvas)
    return bmp.asImageBitmap()
}

class IconPicker : ComponentActivity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Custom.themed(base))
    private var resumeTick by mutableIntStateOf(0)

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UnboundExpressiveTheme {
                IconPickerScreen(
                    reloadKey = resumeTick,
                    onBack = { finish() },
                    onPick = { key ->
                        startActivity(Intent(this, IconEditor::class.java).putExtra("component", key))
                    },
                )
            }
        }
    }
}

@Composable
private fun IconPickerScreen(
    reloadKey: Int,
    onBack: () -> Unit,
    onPick: (String) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var rows by remember { mutableStateOf<List<AppRow>?>(null) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    LaunchedEffect(reloadKey) {
        Executors.UI_HELPER_EXECUTOR.execute {
            val c = context.applicationContext
            val filter = HiddenAppsFilter(c)
            val prefs = Custom.prefs(c)
            val collator = Collator.getInstance()
            val data = c.getSystemService(LauncherApps::class.java)
                .getActivityList(null, Process.myUserHandle()).mapNotNull { entry ->
                    if (!filter.shouldShowApp(entry.componentName)) return@mapNotNull null
                    val key = entry.componentName.flattenToString()
                    val original = runCatching { entry.label.toString() }.getOrNull() ?: return@mapNotNull null
                    AppRow(
                        entry = entry,
                        original = original,
                        label = prefs.getString("ub_label_$key", null) ?: original,
                        image = prefs.getString("ub_image_$key", null),
                    )
                }.sortedWith { a, b -> collator.compare(a.label, b.label) }
            Executors.MAIN_EXECUTOR.execute { rows = data }
        }
    }

    val filtered = remember(rows, query) {
        val list = rows ?: return@remember emptyList()
        val q = query.trim()
        if (q.isEmpty()) list
        else list.filter { it.label.contains(q, true) || it.original.contains(q, true) }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("App icons & labels", style = MaterialTheme.typography.headlineMediumEmphasized) },
                navigationIcon = { ExpressiveBackButton(onBack) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .padding(horizontal = 16.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search apps") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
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
                    .padding(top = 4.dp, bottom = 12.dp),
            )

            when {
                rows == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ContainedLoadingIndicator()
                }
                filtered.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No matching apps",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(filtered, key = { _, app -> app.key }) { idx, app ->
                        val detail = when {
                            app.original != app.label && app.image != null -> "Custom icon & label · ${app.original}"
                            app.original != app.label -> "Custom label · ${app.original}"
                            app.image != null -> "Custom icon"
                            else -> null
                        }
                        var iconBitmap by remember(app.key, app.image, reloadKey) { mutableStateOf<ImageBitmap?>(null) }
                        LaunchedEffect(app.key, app.image, reloadKey) {
                            Executors.UI_HELPER_EXECUTOR.execute {
                                val bmp = runCatching {
                                    context.preview(app, size = 128).toComposeBitmap(128)
                                }.getOrNull()
                                Executors.MAIN_EXECUTOR.execute { iconBitmap = bmp }
                            }
                        }
                        ExpressiveSettingsRow(
                            title = app.label,
                            subtitle = detail,
                            index = idx,
                            count = filtered.size,
                            showChevron = true,
                            leadingContent = {
                                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                    iconBitmap?.let { bmp ->
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = app.label,
                                            modifier = Modifier.size(42.dp),
                                        )
                                    }
                                }
                            },
                            onClick = { onPick(app.key) },
                        )
                    }
                }
            }
        }
    }
}
