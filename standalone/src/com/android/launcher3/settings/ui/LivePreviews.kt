package com.android.launcher3.settings.ui

import android.graphics.Path as AndroidPath
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.launcher3.Custom

/**
 * Shared clean Android-native wallpaper preview stage.
 * Avoids gimmicky gradients; uses tonal Material 3 surface/container harmony.
 */
@Composable
private fun PreviewStage(
    modifier: Modifier = Modifier,
    heightDp: Int = 156,
    content: @Composable BoxScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle architectural wallpaper shapes harmonized with the active scheme
            val c1 = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            val c2 = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(color = c1, radius = size.minDimension * 0.72f, center = Offset(size.width * 0.16f, size.height * 0.2f))
                drawCircle(color = c2, radius = size.minDimension * 0.62f, center = Offset(size.width * 0.88f, size.height * 0.86f))
            }
            content()
        }
    }
}

@Composable
fun AppearanceLivePreview(
    showStatusBar: Boolean,
    surfaceAlpha: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val surfaceColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = surfaceAlpha / 100f),
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "previewSurface",
    )
    PreviewStage(modifier = modifier, heightDp = 156) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Status bar preview
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showStatusBar) {
                    Text("9:41", style = MaterialTheme.typography.labelSmallEmphasized, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)))
                        Box(Modifier.width(14.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)))
                    }
                } else {
                    Text("Status bar hidden", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                }
            }

            // Expressive surface + accent pill
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = surfaceColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(MaterialShapes.Cookie9Sided.toShape())
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Column {
                            Text("Unbound", style = MaterialTheme.typography.titleSmallEmphasized)
                            Text(
                                text = if (reducedMotion) "Standard motion" else "Expressive spring motion",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(100),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "${surfaceAlpha}%",
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeLivePreview(
    cols: Int,
    iconScale: Int,
    labelScale: Int,
    showLabels: Boolean,
    labelColorMode: String,
    paddingDp: Int,
    pageIndicator: String,
    modifier: Modifier = Modifier,
) {
    val shownCols = cols.coerceIn(3, 6)
    val animPad by animateDpAsState(
        targetValue = (10 + paddingDp * 0.6f).dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "homePad",
    )
    val iconDp by animateDpAsState(
        targetValue = (32f * iconScale / 100f).coerceIn(22f, 40f).dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "homeIcon",
    )
    val labelColor = when (labelColorMode) {
        "White" -> Color.White
        "Dark" -> Color(0xFF1A1B1F)
        "Accent" -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val sampleNames = listOf("Phone", "Notes", "Photos", "Mail", "Music", "Clock")
    val sampleColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.tertiaryContainer,
        MaterialTheme.colorScheme.secondaryContainer,
    )

    PreviewStage(modifier = modifier, heightDp = 152) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = animPad, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (i in 0 until shownCols) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(iconDp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(sampleColors[i % sampleColors.size]),
                        )
                        if (showLabels) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = sampleNames[i % sampleNames.size],
                                color = labelColor,
                                fontSize = (10f * labelScale / 100f).coerceIn(8f, 13f).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Live Page Indicator Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                val activeColor = MaterialTheme.colorScheme.primary
                val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                when (pageIndicator) {
                    "Hidden" -> Text(
                        "Page indicator hidden",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                    "Line" -> Canvas(Modifier.width(96.dp).height(4.dp)) {
                        drawRoundRect(inactiveColor, cornerRadius = CornerRadius(4f, 4f))
                        drawRoundRect(activeColor, size = Size(size.width / 3f, size.height), cornerRadius = CornerRadius(4f, 4f))
                    }
                    "Dots" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(activeColor))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(inactiveColor))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(inactiveColor))
                    }
                    else -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(20.dp).height(7.dp).clip(CircleShape).background(activeColor))
                        Box(Modifier.size(7.dp).clip(CircleShape).background(inactiveColor))
                        Box(Modifier.size(7.dp).clip(CircleShape).background(inactiveColor))
                    }
                }
            }
        }
    }
}

@Composable
fun DockLivePreview(
    enabled: Boolean,
    count: Int,
    bgStyle: String,
    alpha: Int,
    radiusDp: Int,
    heightScale: Int,
    paddingDp: Int,
    dockSearch: Boolean,
    modifier: Modifier = Modifier,
) {
    val radius by animateDpAsState(radiusDp.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dockRad")
    val pad by animateDpAsState((paddingDp * 0.7f).dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dockPad")
    val dockBg = when (bgStyle) {
        "None" -> Color.Transparent
        "Dark" -> Color(0xFF1A1920).copy(alpha = alpha / 100f)
        "Light" -> Color(0xFFF7F4FC).copy(alpha = alpha / 100f)
        "Accent" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = alpha / 100f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = alpha / 100f)
    }

    PreviewStage(modifier = modifier, heightDp = 148) {
        if (!enabled) {
            Text(
                text = "Dock disabled",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(radius),
                    color = dockBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((54f * heightScale / 100f).coerceIn(42f, 68f).dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = pad),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val tints = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary,
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.tertiaryContainer,
                        )
                        for (i in 0 until count.coerceIn(3, 7)) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(tints[i % tints.size]),
                            )
                        }
                    }
                }
                if (dockSearch) {
                    Surface(
                        shape = RoundedCornerShape(100),
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f),
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .height(34.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text("Search apps", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IconsLivePreview(
    shapeName: String,
    themedIcons: Boolean,
    autoMask: Boolean,
    modifier: Modifier = Modifier,
) {
    val effectiveShape = if (shapeName != "System") shapeName else if (autoMask) "Squircle" else "Circle"
    val primary = MaterialTheme.colorScheme.primary
    val primaryC = MaterialTheme.colorScheme.primaryContainer
    val palette = if (themedIcons) {
        listOf(primaryC, primaryC, primaryC, primaryC)
    } else {
        listOf(
            Color(0xFF4285F4),
            Color(0xFF34A853),
            Color(0xFFFBBC05),
            Color(0xFFEA4335),
        )
    }
    val fgPalette = if (themedIcons) {
        listOf(primary, primary, primary, primary)
    } else {
        listOf(Color.White, Color.White, Color(0xFF1F1F1F), Color.White)
    }

    PreviewStage(modifier = modifier, heightDp = 124) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (i in 0..3) {
                Canvas(modifier = Modifier.size(48.dp)) {
                    val path = Custom.buildShapePath(effectiveShape, 0f, 0f, size.minDimension).asComposePath()
                    clipPath(path) {
                        drawRect(palette[i])
                        val dotR = size.minDimension * (if (autoMask) 0.21f else 0.26f)
                        drawCircle(fgPalette[i], radius = dotR, center = center)
                    }
                }
            }
        }
    }
}

@Composable
fun FolderLivePreview(
    shapeName: String,
    bgStyle: String,
    previewStyle: String,
    showLabel: Boolean,
    labelScale: Int,
    modifier: Modifier = Modifier,
) {
    val folderBg = when (bgStyle) {
        "Transparent" -> Color.Transparent
        "Dark" -> Color(0xFF1C1B22)
        "Light" -> Color(0xFFF6F2FA)
        "Tinted" -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val accent1 = MaterialTheme.colorScheme.primary
    val accent2 = MaterialTheme.colorScheme.tertiary
    val accent3 = MaterialTheme.colorScheme.secondary
    val accent4 = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
    val items = listOf(accent1, accent2, accent3, accent4)

    PreviewStage(modifier = modifier, heightDp = 148) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(modifier = Modifier.size(72.dp)) {
                val s = size.minDimension
                val path: AndroidPath = Custom.buildShapePath(shapeName, 0f, 0f, s)
                clipPath(path.asComposePath()) {
                    drawRect(folderBg)
                    val iconR = s * 0.145f
                    when (previewStyle) {
                        "Stacked" -> {
                            items.forEachIndexed { i, c ->
                                val off = s * (0.28f + i * 0.11f)
                                drawCircle(c, radius = iconR, center = Offset(off, off))
                            }
                        }
                        "Fan" -> {
                            val xs = listOf(0.24f, 0.41f, 0.59f, 0.76f)
                            val ys = listOf(0.58f, 0.42f, 0.42f, 0.58f)
                            items.forEachIndexed { i, c ->
                                drawCircle(c, radius = iconR * 0.9f, center = Offset(s * xs[i], s * ys[i]))
                            }
                        }
                        else -> {
                            val spread = if (previewStyle == "Compact") 0.34f else 0.31f
                            val coords = listOf(
                                Offset(s * spread, s * spread),
                                Offset(s * (1 - spread), s * spread),
                                Offset(s * spread, s * (1 - spread)),
                                Offset(s * (1 - spread), s * (1 - spread)),
                            )
                            items.forEachIndexed { i, c ->
                                drawCircle(c, radius = iconR, center = coords[i])
                            }
                        }
                    }
                }
            }
            if (showLabel) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Utilities",
                    fontSize = (12f * labelScale / 100f).coerceIn(9f, 15f).sp,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun DrawerLivePreview(
    columns: Int,
    bgStyle: String,
    opacity: Int,
    showSearch: Boolean,
    searchStyle: String,
    modifier: Modifier = Modifier,
) {
    val bgAlpha by animateFloatAsState(opacity / 100f, MaterialTheme.motionScheme.fastEffectsSpec(), label = "drawerAlpha")
    val drawerBg = when (bgStyle) {
        "AMOLED" -> Color.Black.copy(alpha = bgAlpha)
        "Dark" -> Color(0xFF141318).copy(alpha = bgAlpha)
        "Light" -> Color(0xFFF7F5FC).copy(alpha = bgAlpha)
        "Accent" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = bgAlpha)
        else -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = bgAlpha)
    }
    val onBg = if (bgStyle in setOf("AMOLED", "Dark")) Color(0xFFE7E1EC) else MaterialTheme.colorScheme.onSurface

    PreviewStage(modifier = modifier, heightDp = 152) {
        Surface(
            color = drawerBg,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showSearch) {
                    val searchShape = when (searchStyle) {
                        "Rounded" -> RoundedCornerShape(12.dp)
                        "Minimal" -> RoundedCornerShape(12.dp)
                        else -> RoundedCornerShape(100)
                    }
                    Surface(
                        shape = searchShape,
                        color = if (searchStyle == "Minimal") Color.Transparent
                        else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                        border = if (searchStyle == "Minimal") androidx.compose.foundation.BorderStroke(
                            1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        ) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text("Search apps", style = MaterialTheme.typography.labelMedium, color = onBg.copy(alpha = 0.7f))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    val shown = columns.coerceIn(3, 6)
                    for (i in 0 until shown) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (i % 2 == 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.tertiary
                                ),
                        )
                    }
                }
            }
        }
    }
}
