package com.glassos.launcher

import android.graphics.Bitmap
import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
    maxRows: Int = 4,
    maxIconDp: Float = 72f,
    cellHeightDp: Float? = null,
    rowGapDp: Float = 8f,
    dragStepPxX: Float = 0f,
    dragStepPxY: Float = 0f,
    isResizing: Boolean = false,
    isEditMode: Boolean = false,
    showResizeHandle: Boolean = false,
    isDropTarget: Boolean = false,
    enableClick: Boolean = true,
    onLaunchChildItem: ((HomeItemEntity) -> Unit)? = null,
    onTakeOutChildItem: ((HomeItemEntity) -> Unit)? = null,
    onUngroupFolder: (() -> Unit)? = null,
    onChildTouchStateChanged: (Boolean) -> Unit = {},
    onDragOutChildItemStart: ((HomeItemEntity, Offset) -> Unit)? = null,
    onDragOutChildItemEnd: () -> Unit = {},
    onDragOutChildItemCancel: () -> Unit = {},
    onResizeStart: () -> Unit = {},
    onCommitResize: (Int, Int) -> Unit = { _, _ -> },
    onResizeEnd: () -> Unit = {}
) {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val density = LocalDensity.current
    val view = LocalView.current
    val latestEditMode = rememberUpdatedState(isEditMode)

    val presetOverride = when (snapshot.folderStyle) {
        "dark" -> GlassPreset.DARK_SMOKE
        "plain" -> GlassPreset.SOLID
        else -> null
    }
    val tintColor = remember(folder.colorHex) {
        val c = Color(folder.colorHex.toInt())
        if (folder.colorHex == 0x44FFFFFFL) null else c
    }

    val clampedMaxCols = maxCols.coerceIn(2, 6)
    val clampedMaxRows = maxRows.coerceIn(2, 4)

    var isDraggingCorner by remember { mutableStateOf(false) }
    var dragDeltaX by remember { mutableFloatStateOf(0f) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }
    var previewSpanX by remember(spanX) { mutableIntStateOf(spanX.coerceIn(1, clampedMaxCols)) }
    var previewSpanY by remember(spanY) { mutableIntStateOf(spanY.coerceIn(1, clampedMaxRows)) }

    val latestSpanX by rememberUpdatedState(spanX)
    val latestSpanY by rememberUpdatedState(spanY)
    val latestMaxCols by rememberUpdatedState(clampedMaxCols)
    val latestMaxRows by rememberUpdatedState(clampedMaxRows)

    val baseCompactDp = minOf(
        (58f * snapshot.iconSizeScale.coerceIn(0.85f, 1.30f)).coerceAtMost(72f),
        maxIconDp.coerceAtLeast(34f)
    )
    val labelReserveDp = if (snapshot.showIconLabels) 18f else 0f
    val baseHeightDp = if (spanY >= 2) {
        cellHeightDp?.let { ch ->
            (ch * spanY + rowGapDp * (spanY - 1) - labelReserveDp - 4f)
                .coerceAtLeast(baseCompactDp * spanY)
        } ?: (baseCompactDp * spanY + (spanY - 1) * 18f)
    } else {
        baseCompactDp
    }

    val stepPxX = if (dragStepPxX > 20f) dragStepPxX else with(density) { 68.dp.toPx() }
    val stepPxY = if (dragStepPxY > 20f) dragStepPxY else with(density) { 64.dp.toPx() }

    val liveExtraW = if (isDraggingCorner) with(density) { (dragDeltaX * 0.45f).toDp() }.value.coerceIn(-16f, 120f) else 0f
    val liveExtraH = if (isDraggingCorner) with(density) { (dragDeltaY * 0.45f).toDp() }.value.coerceIn(-12f, 160f) else 0f

    val targetHeight by animateDpAsState(
        targetValue = (baseHeightDp + liveExtraH).coerceIn(40f, 460f).dp,
        animationSpec = GlassMotion.bouncy(snapshot.reduceMotion),
        label = "folder_height_${folder.id}"
    )
    val liveScaleX by animateFloatAsState(
        targetValue = if (isDraggingCorner) (1f + liveExtraW / 220f).coerceIn(0.86f, 1.28f) else 1f,
        animationSpec = GlassMotion.snappy(snapshot.reduceMotion),
        label = "folder_live_sx_${folder.id}"
    )

    val activeSpanX = if (isDraggingCorner) previewSpanX else spanX.coerceIn(1, clampedMaxCols)
    val activeSpanY = if (isDraggingCorner) previewSpanY else spanY.coerceIn(1, clampedMaxRows)
    val isExpanded = activeSpanX >= 2 || activeSpanY >= 2
    val cardCorner = if (isExpanded) GlassRadii.large else GlassRadii.medium

    Column(
        modifier = modifier
            .let { mod -> if (enableClick) mod.glassPressScale().clickable(onClick = onClick) else mod },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .then(
                    if (activeSpanX >= 2) Modifier.fillMaxWidth()
                    else Modifier.width((baseCompactDp + liveExtraW.coerceAtLeast(0f)).dp)
                )
                .height(targetHeight)
                .graphicsLayer {
                    scaleX = liveScaleX
                }
                .liquidGlass(
                    cornerRadius = cardCorner,
                    tintLevel = if (isResizing || isDropTarget) GlassTintLevel.THIN else GlassTintLevel.ULTRA_THIN,
                    accentTint = if (isDropTarget) snapshot.effectiveAccentColor().copy(alpha = 0.34f) else tintColor,
                    presetOverride = presetOverride
                )
                .let { mod ->
                    when {
                        isDropTarget -> mod.border(2.5.dp, Color.White, RoundedCornerShape(cardCorner))
                        isResizing -> mod.border(1.2.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(cardCorner))
                        else -> mod
                    }
                }
        ) {
            if (isExpanded) {
                // Supports horizontal (2x1, 3x1, 4x1), vertical (1x2, 1x3, 1x4), and multi-row (2x2, 3x2, 4x2, etc.)
                val colsCount = activeSpanX.coerceIn(1, 4)
                val rowsCount = activeSpanY.coerceIn(1, 4)
                val totalSlots = colsCount * rowsCount
                val hasOverflow = itemsInside.size > totalSlots
                val directAppCount = if (hasOverflow) (totalSlots - 1).coerceAtLeast(1) else itemsInside.size
                val shownDirect = itemsInside.take(directAppCount)
                val overflowApps = if (hasOverflow) itemsInside.drop(directAppCount) else emptyList()

                val miniSize = when {
                    colsCount == 1 && rowsCount >= 2 -> minOf(46f, baseCompactDp * 0.80f).dp
                    rowsCount >= 2 -> 42.dp
                    colsCount >= 4 -> 36.dp
                    else -> 40.dp
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = if (colsCount == 1) 5.dp else 8.dp,
                            vertical = if (rowsCount >= 2) 8.dp else 6.dp
                        ),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    for (r in 0 until rowsCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (c in 0 until colsCount) {
                                val slotIdx = r * colsCount + c
                                if (hasOverflow && slotIdx == totalSlots - 1) {
                                    // Overflow cluster tile opens full folder overlay
                                    Box(
                                        modifier = Modifier
                                            .size(miniSize)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(alpha = 0.16f))
                                            .border(0.75.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                                            .glassPressScale(0.9f)
                                            .clickable { onClick() }
                                            .padding(4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            for (mr in 0 until 2) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceEvenly
                                                ) {
                                                    for (mc in 0 until 2) {
                                                        val ov = overflowApps.getOrNull(mr * 2 + mc)
                                                        val ovBmp = ov?.let { iconBitmaps["${it.packageName}/${it.className}"] }
                                                        val ovImg = remember(ovBmp) { ovBmp?.asImageBitmap() }
                                                        if (ovImg != null) {
                                                            Image(
                                                                bitmap = ovImg,
                                                                contentDescription = null,
                                                                modifier = Modifier.size((miniSize.value * 0.30f).dp)
                                                            )
                                                        } else if (ov != null) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size((miniSize.value * 0.30f).dp)
                                                                    .clip(CircleShape)
                                                                    .background(Color.White.copy(alpha = 0.3f))
                                                            )
                                                        } else {
                                                            Spacer(Modifier.size((miniSize.value * 0.30f).dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    val item = shownDirect.getOrNull(slotIdx)
                                    val bmp = item?.let { iconBitmaps["${it.packageName}/${it.className}"] }
                                    val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                                    var childRect = remember(item?.id) { Rect.Zero }
                                    Box(
                                        modifier = Modifier
                                            .size(miniSize)
                                            .onGloballyPositioned { coords ->
                                                if (item != null) childRect = coords.boundsInRoot()
                                            }
                                            .let { m ->
                                                if (item != null && !isResizing && onDragOutChildItemStart != null) {
                                                    m.glassPressScale(0.9f).appItemGestureHandler(
                                                        item = item,
                                                        isEditModeProvider = { latestEditMode.value },
                                                        hapticStrength = snapshot.hapticStrength,
                                                        view = view,
                                                        getBoundsInRoot = { childRect },
                                                        onTouchStateChanged = onChildTouchStateChanged,
                                                        onTap = {
                                                            if (latestEditMode.value && onTakeOutChildItem != null) {
                                                                onTakeOutChildItem(item)
                                                            } else {
                                                                onLaunchChildItem?.invoke(item)
                                                            }
                                                        },
                                                        onLongPressOnly = {
                                                            onTakeOutChildItem?.invoke(item)
                                                        },
                                                        onDragStart = { dragged, startPos ->
                                                            onDragOutChildItemStart(dragged, startPos)
                                                        },
                                                        onDragMove = { _ -> },
                                                        onDragEnd = onDragOutChildItemEnd,
                                                        onDragCancel = onDragOutChildItemCancel
                                                    )
                                                } else if (item != null && !isResizing && onLaunchChildItem != null) {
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
                                                    .background(Color.White.copy(alpha = 0.22f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = (item.labelOverride ?: item.packageName).take(1).uppercase(),
                                                    color = Color.White,
                                                    style = textStyles.caption1
                                                )
                                            }
                                        }
                                        if (item != null && isEditMode && !isDraggingCorner && onTakeOutChildItem != null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFFF453A))
                                                    .border(0.75.dp, Color.White, CircleShape)
                                                    .clickable { onTakeOutChildItem(item) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = "Take out to Home",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(10.dp)
                                                )
                                            }
                                        }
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

            if (isDropTarget) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(snapshot.effectiveAccentColor())
                        .border(1.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Drop into folder",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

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

            if (isEditMode && !isDraggingCorner && !isDropTarget && onUngroupFolder != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(3.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE5E5EA))
                        .clickable { onUngroupFolder() }
                        .testTag("folder_ungroup_${folder.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove folder",
                        tint = Color.Black,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            if (showResizeHandle || isResizing) {
                val handleStrokeColor = Color.White
                // 4 Crisp White L-shaped corner brackets matching video resize style
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val inset = 2.dp.toPx()
                    val len = minOf(size.minDimension * 0.26f, 14.dp.toPx())
                    val r = minOf(len * 0.65f, cardCorner.toPx() * 0.72f)
                    val strokePx = if (isResizing) 3.4.dp.toPx() else 2.6.dp.toPx()
                    val brStrokePx = if (isDraggingCorner) 4.4.dp.toPx() else 3.4.dp.toPx()

                    // Top-Left corner
                    drawArc(
                        color = handleStrokeColor.copy(alpha = 0.85f),
                        startAngle = 180f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    // Top-Right corner
                    drawArc(
                        color = handleStrokeColor.copy(alpha = 0.85f),
                        startAngle = 270f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(size.width - inset - r * 2f, inset),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    // Bottom-Left corner
                    drawArc(
                        color = handleStrokeColor.copy(alpha = 0.85f),
                        startAngle = 90f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(inset, size.height - inset - r * 2f),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    // Bottom-Right active drag corner
                    drawArc(
                        color = handleStrokeColor,
                        startAngle = 0f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(size.width - inset - r * 2f, size.height - inset - r * 2f),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = brStrokePx, cap = StrokeCap.Round)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(44.dp)
                        .pointerInput(folder.id, showResizeHandle, isResizing) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                isDraggingCorner = true
                                dragDeltaX = 0f
                                dragDeltaY = 0f
                                previewSpanX = latestSpanX.coerceIn(1, latestMaxCols)
                                previewSpanY = latestSpanY.coerceIn(1, latestMaxRows)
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
                                            .coerceIn(1, latestMaxRows)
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
                        }
                )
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
    availableAppsToAdd: List<HomeItemEntity> = emptyList(),
    onAddToFolder: ((HomeItemEntity) -> Unit)? = null,
    onRename: (String) -> Unit,
    onLaunchItem: (HomeItemEntity) -> Unit,
    onMoveOutToHome: (HomeItemEntity) -> Unit,
    onDragOutToHome: (HomeItemEntity, Offset) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    cardModifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val accent = snapshot.effectiveAccentColor()
    val appsByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    var titleText by remember(folder.id, folder.title) { mutableStateOf(folder.title) }
    var isTakeOutMode by remember(folder.id, isEditMode) { mutableStateOf(isEditMode) }
    var isAddMode by remember(folder.id) { mutableStateOf(false) }

    var modalRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var cardBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    val itemBoundsInRoot = remember { mutableStateMapOf<Long, Rect>() }
    var draggedChild by remember { mutableStateOf<HomeItemEntity?>(null) }
    var dragFingerPos by remember { mutableStateOf(Offset.Zero) }

    val isOutsideCard = remember(draggedChild, dragFingerPos, cardBoundsInRoot) {
        val cb = cardBoundsInRoot
        draggedChild != null && cb != null && !cb.contains(dragFingerPos)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { modalRootOrigin = it.positionInRoot() }
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        BlurredBackdropLayer(
            heavyBlur = true,
            scrimAlpha = 0.44f,
            extraBlurDp = 18.dp
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp)
                .then(cardModifier)
                .clickable(enabled = false) {}
                .padding(horizontal = 4.dp),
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
                    .padding(bottom = 10.dp)
            )

            // Add Apps + Take Out Apps action pills
            Row(
                modifier = Modifier.padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onAddToFolder != null && availableAppsToAdd.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isAddMode) accent else Color.White.copy(alpha = 0.16f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            .clickable {
                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                isAddMode = !isAddMode
                                if (isAddMode) isTakeOutMode = false
                            }
                            .testTag("folder_add_apps_toggle")
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isAddMode) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = "Add apps to folder",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isAddMode) "Done Adding" else "Add Apps",
                            color = Color.White,
                            style = textStyles.caption1,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isTakeOutMode) accent else Color.White.copy(alpha = 0.16f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        .clickable {
                            Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                            isTakeOutMode = !isTakeOutMode
                            if (isTakeOutMode) isAddMode = false
                        }
                        .testTag("folder_take_out_toggle")
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isTakeOutMode) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.DriveFileMove,
                        contentDescription = "Take apps out",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isTakeOutMode) "Done" else "Take Out",
                        color = Color.White,
                        style = textStyles.caption1,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 380.dp)
                    .onGloballyPositioned { cardBoundsInRoot = it.boundsInRoot() }
                    .liquidGlass(
                        cornerRadius = GlassRadii.xlarge,
                        tintLevel = GlassTintLevel.THIN
                    )
                    .let { mod ->
                        if (isOutsideCard) {
                            mod.border(2.dp, Color(0xFF30D158), RoundedCornerShape(GlassRadii.xlarge))
                        } else mod
                    }
                    .padding(16.dp)
            ) {
                if (isAddMode && onAddToFolder != null) {
                    if (availableAppsToAdd.isEmpty()) {
                        Text(
                            "All Home apps are already in folders",
                            color = Color.White.copy(alpha = 0.7f),
                            style = textStyles.body,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(8.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(availableAppsToAdd, key = { "add_${it.id}" }) { candidate ->
                                val app = appsByPkg[candidate.packageName]
                                val label = candidate.labelOverride ?: app?.label ?: candidate.packageName
                                val bmp = iconBitmaps["${candidate.packageName}/${candidate.className}"]
                                val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                                Box(
                                    modifier = Modifier
                                        .glassPressScale(0.92f)
                                        .clickable {
                                            Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                            onAddToFolder(candidate)
                                            Toast.makeText(context, "$label added to folder", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(4.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        if (imgBmp != null) {
                                            Image(
                                                bitmap = imgBmp,
                                                contentDescription = label,
                                                modifier = Modifier.size(56.dp)
                                            )
                                        } else {
                                            Icon(
                                                Icons.Rounded.Apps,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(56.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = label,
                                            color = Color.White,
                                            style = textStyles.caption1,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                            .border(1.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "Add $label",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (itemsInside.isEmpty()) {
                    Text(
                        "Empty Folder",
                        color = Color.White.copy(alpha = 0.6f),
                        style = textStyles.body,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        userScrollEnabled = draggedChild == null,
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(itemsInside, key = { it.id }) { item ->
                            val app = appsByPkg[item.packageName]
                            val label = item.labelOverride ?: app?.label ?: item.packageName
                            val bmp = iconBitmaps["${item.packageName}/${item.className}"]
                            val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
                            val isDraggingThis = draggedChild?.id == item.id

                            val latestOnLaunch by rememberUpdatedState {
                                onLaunchItem(item)
                                onDismiss()
                            }
                            val latestOnTakeOut by rememberUpdatedState {
                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                onMoveOutToHome(item)
                                Toast.makeText(context, "$label moved to Home", Toast.LENGTH_SHORT).show()
                            }

                            Box(
                                modifier = Modifier
                                    .onGloballyPositioned { itemBoundsInRoot[item.id] = it.boundsInRoot() }
                                    .glassPressScale()
                                    .pointerInput(item.id, isTakeOutMode) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val downPos = down.position
                                            val slop = viewConfiguration.touchSlop
                                            var dragStarted = false
                                            var moved = 0f

                                            fun rootPos(local: Offset): Offset =
                                                (itemBoundsInRoot[item.id]?.topLeft ?: modalRootOrigin) + local

                                            val pre = withTimeoutOrNull(260L) {
                                                while (true) {
                                                    val ev = awaitPointerEvent()
                                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                                                    if (ch == null || !ch.pressed) return@withTimeoutOrNull "TAP"
                                                    moved = (ch.position - downPos).getDistance()
                                                    if (moved > slop) {
                                                        return@withTimeoutOrNull "SCROLL_OR_DRAG"
                                                    }
                                                }
                                            }

                                            if (pre == "TAP") {
                                                if (moved <= slop) {
                                                    if (isTakeOutMode) {
                                                        latestOnTakeOut()
                                                    } else {
                                                        latestOnLaunch()
                                                    }
                                                }
                                                return@awaitEachGesture
                                            }

                                            if (pre == "SCROLL_OR_DRAG") {
                                                if (!isTakeOutMode && itemsInside.size > 9) {
                                                    // Let LazyVerticalGrid scroll when many items
                                                    return@awaitEachGesture
                                                }
                                                dragStarted = true
                                                Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                                dragFingerPos = rootPos(downPos)
                                                draggedChild = item
                                            } else {
                                                // Long press inside folder -> start drag-out & reveal Take Out badges!
                                                Haptics.perform(view, Haptics.Type.LONG_PRESS, snapshot.hapticStrength)
                                                isTakeOutMode = true
                                                while (true) {
                                                    val ev = awaitPointerEvent()
                                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                                                    if (ch == null || !ch.pressed) {
                                                        return@awaitEachGesture
                                                    }
                                                    if ((ch.position - downPos).getDistance() > slop) {
                                                        dragStarted = true
                                                        ch.consume()
                                                        dragFingerPos = rootPos(ch.position)
                                                        draggedChild = item
                                                        break
                                                    }
                                                }
                                            }

                                            if (dragStarted) {
                                                var handedOffToHome = false
                                                try {
                                                    while (true) {
                                                        val ev = awaitPointerEvent()
                                                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                                                        if (ch == null || !ch.pressed) {
                                                            val endPos = dragFingerPos
                                                            val cb = cardBoundsInRoot
                                                            val droppedOutside = cb != null && !cb.contains(endPos)
                                                            draggedChild = null
                                                            if (droppedOutside && !handedOffToHome) {
                                                                latestOnTakeOut()
                                                                onDismiss()
                                                            }
                                                            break
                                                        }
                                                        val nextRootPos = rootPos(ch.position)
                                                        dragFingerPos = nextRootPos
                                                        val cb = cardBoundsInRoot
                                                        if (cb != null && !cb.contains(nextRootPos)) {
                                                            handedOffToHome = true
                                                            draggedChild = null
                                                            ch.consume()
                                                            onDismiss()
                                                            onDragOutToHome(item, nextRootPos)
                                                            break
                                                        }
                                                        ch.consume()
                                                    }
                                                } finally {
                                                    draggedChild = null
                                                }
                                            }
                                        }
                                    }
                                    .graphicsLayer { alpha = if (isDraggingThis) 0.18f else 1f }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (imgBmp != null) {
                                        Image(
                                            bitmap = imgBmp,
                                            contentDescription = label,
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
                                        text = label,
                                        color = Color.White,
                                        style = textStyles.caption1,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (isTakeOutMode) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFF453A))
                                            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                            .clickable { latestOnTakeOut() }
                                            .testTag("folder_move_out_${item.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Move to Home",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (draggedChild != null) {
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isOutsideCard) Color(0xFF30D158).copy(alpha = 0.88f)
                            else Color.Black.copy(alpha = 0.65f)
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (isOutsideCard) "Release now to move app to Home Screen" else "Drag outside folder card to move to Home",
                        color = Color.White,
                        style = textStyles.caption1,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Floating dragged icon inside Folder overlay
        val activeDragged = draggedChild
        if (activeDragged != null) {
            val bmp = iconBitmaps["${activeDragged.packageName}/${activeDragged.className}"]
            val imgBmp = remember(bmp) { bmp?.asImageBitmap() }
            val halfPx = with(density) { 33.dp.toPx() }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .graphicsLayer {
                        translationX = dragFingerPos.x - modalRootOrigin.x - halfPx
                        translationY = dragFingerPos.y - modalRootOrigin.y - halfPx
                        scaleX = 1.15f
                        scaleY = 1.15f
                    }
                    .size(66.dp)
                    .shadow(18.dp, RoundedCornerShape(18.dp), ambientColor = Color.Black, spotColor = Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (imgBmp != null) {
                    Image(
                        bitmap = imgBmp,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp)
                    )
                } else {
                    Icon(
                        Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
        }
    }
}
