package com.glassos.launcher

import android.graphics.Bitmap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glassos.data.FolderEntity
import com.glassos.data.HomeItemEntity
import com.glassos.glass.BlurredBackdropLayer
import com.glassos.glass.GlassMotion
import com.glassos.glass.GlassPreset
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.util.Haptics
import kotlin.math.roundToInt

@Composable
fun FolderMiniIcon(
    folder: FolderEntity,
    itemsInside: List<HomeItemEntity>,
    iconBitmaps: Map<String, Bitmap>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    spanX: Int = 1,
    spanY: Int = 1,
    maxCols: Int = 4,
    maxIconDp: Float = 72f,
    cellHeightDp: Float? = null,
    isResizing: Boolean = false,
    showResizeHandle: Boolean = false,
    enableClick: Boolean = true,
    onLaunchChildItem: ((HomeItemEntity) -> Unit)? = null,
    onResizeStart: () -> Unit = {},
    onCommitResize: (Int, Int) -> Unit = { _, _ -> },
    onResizeEnd: () -> Unit = {}
) {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val density = LocalDensity.current
    val view = LocalView.current

    val presetOverride = when (snapshot.folderStyle) {
        "dark" -> GlassPreset.DARK_SMOKE
        "plain" -> GlassPreset.SOLID
        else -> null
    }
    val tintColor = remember(folder.colorHex) {
        val c = Color(folder.colorHex.toInt())
        if (folder.colorHex == 0x44FFFFFFL) null else c
    }

    var isDraggingCorner by remember { mutableStateOf(false) }
    var dragDeltaX by remember { mutableFloatStateOf(0f) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }
    var previewSpanX by remember(spanX) { mutableIntStateOf(spanX.coerceIn(1, 3)) }
    var previewSpanY by remember(spanY) { mutableIntStateOf(spanY.coerceIn(1, 2)) }

    val latestSpanX by rememberUpdatedState(spanX)
    val latestSpanY by rememberUpdatedState(spanY)
    val latestMaxCols by rememberUpdatedState(maxCols.coerceIn(2, 3))

    val baseCompactDp = minOf(
        (58f * snapshot.iconSizeScale.coerceIn(0.85f, 1.30f)).coerceAtMost(72f),
        maxIconDp.coerceAtLeast(34f)
    )
    val baseHeightDp = if (spanY >= 2) {
        cellHeightDp?.let { (it * 2f - 24f).coerceIn(96f, 200f) } ?: (baseCompactDp * 2.25f)
    } else {
        baseCompactDp
    }
    val stepPxX = with(density) { 68.dp.toPx() }
    val stepPxY = with(density) { 62.dp.toPx() }

    val liveExtraW = if (isDraggingCorner) with(density) { (dragDeltaX * 0.45f).toDp() }.value.coerceIn(-16f, 88f) else 0f
    val liveExtraH = if (isDraggingCorner) with(density) { (dragDeltaY * 0.45f).toDp() }.value.coerceIn(-12f, 88f) else 0f

    val targetHeight by animateDpAsState(
        targetValue = (baseHeightDp + liveExtraH).coerceIn(40f, 210f).dp,
        animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
        label = "folder_height_${folder.id}"
    )
    val liveScaleX by animateFloatAsState(
        targetValue = if (isDraggingCorner) (1f + liveExtraW / 180f).coerceIn(0.86f, 1.32f) else 1f,
        animationSpec = GlassMotion.snappy(snapshot.reduceMotion),
        label = "folder_live_sx_${folder.id}"
    )

    val isExpanded = previewSpanX >= 2 || previewSpanY >= 2 || spanX >= 2 || spanY >= 2
    val cardCorner = if (isExpanded) GlassRadii.large else GlassRadii.medium

    Column(
        modifier = modifier
            .let { mod -> if (enableClick) mod.glassPressScale().clickable(onClick = onClick) else mod },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .then(
                    if (spanX >= 2) Modifier.fillMaxWidth()
                    else Modifier.width((baseCompactDp + liveExtraW.coerceAtLeast(0f)).dp)
                )
                .height(targetHeight)
                .graphicsLayer {
                    scaleX = liveScaleX
                }
                .liquidGlass(
                    cornerRadius = cardCorner,
                    tintLevel = if (isResizing) GlassTintLevel.REGULAR else GlassTintLevel.THIN,
                    accentTint = tintColor,
                    presetOverride = presetOverride
                )
                .let { mod ->
                    if (isResizing) {
                        mod.border(1.5.dp, Color.White.copy(alpha = 0.78f), RoundedCornerShape(cardCorner))
                    } else mod
                }
        ) {
            // Folder mini-grid content
            if (isExpanded) {
                val colsCount = if (spanX >= 2) 4 else 2
                val rowsCount = if (spanY >= 2) 2 else 1
                val maxVisible = colsCount * rowsCount
                val shownItems = itemsInside.take(maxVisible)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (spanY >= 2) 10.dp else 7.dp),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    for (r in 0 until rowsCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (c in 0 until colsCount) {
                                val item = shownItems.getOrNull(r * colsCount + c)
                                val bmp = item?.let { iconBitmaps["${it.packageName}/${it.className}"] }
                                val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                                val miniSize = if (spanY >= 2) 42.dp else 36.dp
                                Box(
                                    modifier = Modifier
                                        .size(miniSize)
                                        .let { m ->
                                            if (item != null && !isResizing && onLaunchChildItem != null) {
                                                m.glassPressScale(0.9f).clickable { onLaunchChildItem(item) }
                                            } else m
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (imgBmp != null) {
                                        Image(
                                            bitmap = imgBmp,
                                            contentDescription = item?.labelOverride ?: item?.packageName,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else if (item != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color.White.copy(alpha = 0.22f))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    for (row in 0 until 3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            for (col in 0 until 3) {
                                val idx = row * 3 + col
                                val item = itemsInside.getOrNull(idx)
                                val bmp = item?.let { iconBitmaps["${it.packageName}/${it.className}"] }
                                val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                                if (imgBmp != null) {
                                    Image(
                                        bitmap = imgBmp,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                } else if (item != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.3f))
                                    )
                                } else {
                                    Spacer(Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Live size chip while dragging corner handle
            if (isDraggingCorner) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${previewSpanX}×${previewSpanY}",
                        color = Color.White,
                        style = textStyles.caption2
                    )
                }
            }

            // Curved Corner Border Resize Handle (Bottom-Right corner arc following border curve)
            if (showResizeHandle || isResizing) {
                val handleStrokeColor = if (isDraggingCorner) Color.White else Color.White.copy(alpha = 0.94f)
                val arcSizeDp = 28.dp
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(38.dp)
                        .pointerInput(folder.id, showResizeHandle, isResizing) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                isDraggingCorner = true
                                dragDeltaX = 0f
                                dragDeltaY = 0f
                                previewSpanX = latestSpanX.coerceIn(1, latestMaxCols)
                                previewSpanY = latestSpanY.coerceIn(1, 2)
                                onResizeStart()
                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                        if (change == null || !change.pressed) break
                                        val delta = change.positionChange()
                                        change.consume()
                                        dragDeltaX += delta.x
                                        dragDeltaY += delta.y

                                        val nextX = (latestSpanX + (dragDeltaX / stepPxX).roundToInt())
                                            .coerceIn(1, latestMaxCols)
                                        val nextY = (latestSpanY + (dragDeltaY / stepPxY).roundToInt())
                                            .coerceIn(1, 2)
                                        if (nextX != previewSpanX || nextY != previewSpanY) {
                                            previewSpanX = nextX
                                            previewSpanY = nextY
                                            Haptics.perform(view, Haptics.Type.TICK, snapshot.hapticStrength)
                                        }
                                    }
                                    onCommitResize(previewSpanX, previewSpanY)
                                } finally {
                                    isDraggingCorner = false
                                    dragDeltaX = 0f
                                    dragDeltaY = 0f
                                    onResizeEnd()
                                }
                            }
                        },
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(arcSizeDp)
                            .padding(3.dp)
                    ) {
                        val strokePx = if (isDraggingCorner) 4.8.dp.toPx() else 3.8.dp.toPx()
                        // Draw curved arc right along the bottom-right corner border (0..90 deg)
                        drawArc(
                            color = handleStrokeColor,
                            startAngle = 0f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = Offset(0f, 0f),
                            size = Size(size.width, size.height),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        if (snapshot.showIconLabels) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = folder.title,
                color = Color.White,
                style = textStyles.caption1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun FolderOverlayModal(
    folder: FolderEntity,
    itemsInside: List<HomeItemEntity>,
    installedApps: List<InstalledApp>,
    iconBitmaps: Map<String, Bitmap>,
    isEditMode: Boolean,
    onRename: (String) -> Unit,
    onLaunchItem: (HomeItemEntity) -> Unit,
    onMoveOutToHome: (HomeItemEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val appsByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    var titleText by remember(folder.id, folder.title) { mutableStateOf(folder.title) }
    var entered by remember(folder.id) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(folder.id) { entered = true }

    val modalScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.72f,
        animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
        label = "folder_scale"
    )
    val modalAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = GlassMotion.snappy(snapshot.reduceMotion),
        label = "folder_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        BlurredBackdropLayer(
            heavyBlur = true,
            scrimAlpha = 0.44f,
            extraBlurDp = 24.dp,
            modifier = Modifier.graphicsLayer { alpha = modalAlpha }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .graphicsLayer {
                    scaleX = modalScale
                    scaleY = modalScale
                    alpha = modalAlpha
                }
                .clickable(enabled = false) {}
                .padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BasicTextField(
                value = titleText,
                onValueChange = {
                    titleText = it
                    onRename(it)
                },
                singleLine = true,
                textStyle = textStyles.largeTitle.copy(color = Color.White, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .liquidGlass(
                        cornerRadius = GlassRadii.xlarge,
                        tintLevel = GlassTintLevel.REGULAR
                    )
                    .padding(16.dp)
            ) {
                if (itemsInside.isEmpty()) {
                    Text(
                        "Empty Folder",
                        color = Color.White.copy(alpha = 0.6f),
                        style = textStyles.body,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(itemsInside, key = { it.id }) { item ->
                            val app = appsByPkg[item.packageName]
                            val bmp = iconBitmaps["${item.packageName}/${item.className}"]
                            val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                            Box(
                                modifier = Modifier
                                    .glassPressScale()
                                    .clickable {
                                        onLaunchItem(item)
                                        onDismiss()
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (imgBmp != null) {
                                        Image(
                                            bitmap = imgBmp,
                                            contentDescription = app?.label ?: item.packageName,
                                            modifier = Modifier.size(62.dp)
                                        )
                                    } else {
                                        Icon(
                                            Icons.Rounded.Apps,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(62.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = app?.label ?: item.packageName,
                                        color = Color.White,
                                        style = textStyles.caption1,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (isEditMode) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.25f))
                                            .clickable { onMoveOutToHome(item) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.DriveFileMove,
                                            contentDescription = "Move to Home",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
