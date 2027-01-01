package com.android.launcher3.settings

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.android.launcher3.Custom
import com.android.launcher3.settings.ui.ExpressiveBackButton
import com.android.launcher3.settings.ui.ExpressiveChoiceSheet
import com.android.launcher3.settings.ui.ExpressiveSectionHeader
import com.android.launcher3.settings.ui.ExpressiveSettingsRow
import com.android.launcher3.settings.ui.UnboundExpressiveTheme
import com.android.launcher3.util.Executors
import java.io.File
import java.util.UUID

class IconEditor : ComponentActivity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Custom.themed(base))

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val componentKey = intent.getStringExtra("component").orEmpty()
        if (componentKey.isEmpty()) {
            finish()
            return
        }
        setContent {
            UnboundExpressiveTheme {
                IconEditorScreen(
                    componentKey = componentKey,
                    onClose = { finish() },
                )
            }
        }
    }
}

@Composable
private fun IconEditorScreen(
    componentKey: String,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { Custom.prefs(context) }

    var item by remember { mutableStateOf<AppRow?>(null) }
    var packs by remember { mutableStateOf<List<Pair<String, Drawable>>>(emptyList()) }
    var labelText by remember { mutableStateOf("") }
    var draftBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var resetIcon by remember { mutableStateOf(false) }
    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showPackSheet by remember { mutableStateOf(false) }

    LaunchedEffect(componentKey) {
        Executors.UI_HELPER_EXECUTOR.execute {
            val entry = context.getSystemService(LauncherApps::class.java)
                .getActivityList(componentKey.substringBefore('/'), Process.myUserHandle())
                .find { it.componentName.flattenToString() == componentKey }
            if (entry == null) {
                Executors.MAIN_EXECUTOR.execute { onClose() }
                return@execute
            }
            val original = entry.label.toString()
            val row = AppRow(
                entry = entry,
                original = original,
                label = prefs.getString("ub_label_$componentKey", null) ?: original,
                image = prefs.getString("ub_image_$componentKey", null),
            )
            val foundPacks = installedPacks(context).mapNotNull { (pkg, title) ->
                val draw = runCatching { Custom.packIcon(context, pkg, componentKey) }.getOrNull() ?: return@mapNotNull null
                title to draw
            }
            Executors.MAIN_EXECUTOR.execute {
                item = row
                labelText = row.label
                packs = foundPacks
            }
        }
    }

    LaunchedEffect(item, draftBitmap, resetIcon) {
        val current = item ?: return@LaunchedEffect
        Executors.UI_HELPER_EXECUTOR.execute {
            val bmp = runCatching {
                context.preview(current, draft = draftBitmap, reset = resetIcon, size = 192).toComposeBitmap(192)
            }.getOrNull()
            Executors.MAIN_EXECUTOR.execute { previewBitmap = bmp }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        Executors.UI_HELPER_EXECUTOR.execute {
            val decoded = runCatching {
                val src = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                    val factor = 192f / maxOf(info.size.width, info.size.height)
                    decoder.setTargetSize(maxOf(1, (factor * info.size.width).toInt()), maxOf(1, (factor * info.size.height).toInt()))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888).also {
                    Canvas(it).drawBitmap(src, (192 - src.width) / 2f, (192 - src.height) / 2f, null)
                }
            }.getOrNull()
            Executors.MAIN_EXECUTOR.execute {
                if (decoded == null) {
                    Toast.makeText(context, "Could not read image", Toast.LENGTH_SHORT).show()
                } else {
                    draftBitmap = decoded
                    resetIcon = false
                }
            }
        }
    }

    fun commit() {
        val current = item ?: return
        saving = true
        val trimmed = labelText.trim().takeIf { it.isNotEmpty() && it != current.original }
        val bmp = draftBitmap
        val reset = resetIcon
        Executors.UI_HELPER_EXECUTOR.execute {
            val file = bmp?.let { File(context.filesDir, "icon-${UUID.randomUUID()}.png") }
            try {
                if (bmp != null && file != null) {
                    file.outputStream().use { check(bmp.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                }
                Executors.MAIN_EXECUTOR.execute {
                    val edit = prefs.edit().putString("ub_label_$componentKey", trimmed)
                    if (file != null || reset) edit.putString("ub_image_$componentKey", file?.name)
                    edit.apply()
                    Custom.itemChanged(context, componentKey)
                    onClose()
                }
            } catch (_: Exception) {
                file?.delete()
                Executors.MAIN_EXECUTOR.execute {
                    saving = false
                    Toast.makeText(context, "Unable to save icon", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text("Edit icon & label", style = MaterialTheme.typography.headlineMediumEmphasized) },
                navigationIcon = { ExpressiveBackButton(onClose) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        val current = item
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                ContainedLoadingIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 36.dp,
            ),
        ) {
            // Live Preview Stage
            item(key = "preview") {
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 26.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            previewBitmap?.let { bmp ->
                                Image(bitmap = bmp, contentDescription = labelText, modifier = Modifier.size(72.dp))
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = labelText.trim().ifEmpty { current.original },
                            style = MaterialTheme.typography.titleLargeEmphasized,
                        )
                        Text(
                            text = "Original · ${current.original}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "lbl_hdr") { ExpressiveSectionHeader("App label") }
            item(key = "lbl_field") {
                OutlinedTextField(
                    value = labelText,
                    onValueChange = { if (it.length <= 80) labelText = it },
                    label = { Text("Display name") },
                    placeholder = { Text(current.original) },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "act_hdr") { ExpressiveSectionHeader("Icon options") }
            item(key = "act_group") {
                val actions = buildList {
                    add("Choose image from device" to { imagePicker.launch("image/*") })
                    if (packs.isNotEmpty()) {
                        add("Choose from installed icon pack" to { showPackSheet = true })
                    }
                    add("Reset icon to default" to {
                        draftBitmap = null
                        resetIcon = true
                    })
                    add("Reset label to original" to { labelText = current.original })
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    actions.forEachIndexed { idx, (title, act) ->
                        ExpressiveSettingsRow(
                            title = title,
                            index = idx,
                            count = actions.size,
                            showChevron = true,
                            onClick = act,
                        )
                    }
                }
            }

            item(key = "buttons") {
                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                ) {
                    OutlinedButton(
                        onClick = onClose,
                        shapes = ButtonDefaults.shapes(),
                    ) { Text("Cancel") }
                    Button(
                        onClick = { commit() },
                        enabled = !saving,
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(if (saving) "Saving…" else "Save") }
                }
            }
        }
    }

    if (showPackSheet && packs.isNotEmpty()) {
        ExpressiveChoiceSheet(
            title = "Choose from icon pack",
            options = packs.mapIndexed { idx, (title, _) -> "$idx" to title },
            selectedKey = "",
            onDismiss = { showPackSheet = false },
            onSelect = { idxStr ->
                showPackSheet = false
                val idx = idxStr.toIntOrNull() ?: return@ExpressiveChoiceSheet
                val draw = packs.getOrNull(idx)?.second ?: return@ExpressiveChoiceSheet
                val image = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
                draw.setBounds(0, 0, 192, 192)
                draw.draw(Canvas(image))
                draftBitmap = image
                resetIcon = false
            },
        )
    }
}
