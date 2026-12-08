package com.glassos.launcher

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.glassos.data.HomeItemEntity
import com.glassos.glass.GlassMotion
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import kotlin.math.roundToInt

@Composable
fun Dock(
    dockItems: List<HomeItemEntity>,
    installedApps: List<InstalledApp>,
    iconBitmaps: Map<String, Bitmap>,
    isEditMode: Boolean,
    notificationCounts: Map<String, Int>,
    onAppClick: (HomeItemEntity, android.graphics.Rect?) -> Unit,
    onAppLongClick: (HomeItemEntity) -> Unit,
    onRemoveClick: (HomeItemEntity) -> Unit,
    draggedItemId: Long? = null,
    hoveredTargetId: Long? = null,
    onItemBoundsChanged: (Long, Rect) -> Unit = { _, _ -> },
    onChildTouchStateChanged: (Boolean) -> Unit = {},
    onItemDragStart: (HomeItemEntity, Offset) -> Unit = { _, _ -> },
    onItemDragMove: (Offset) -> Unit = {},
    onItemDragEnd: () -> Unit = {},
    onItemDragCancel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val view = LocalView.current
    val latestEditMode = androidx.compose.runtime.rememberUpdatedState(isEditMode)
    val visibleItems = remember(dockItems, snapshot.dockIconCount) {
        dockItems.take(snapshot.dockIconCount.coerceIn(3, 6))
    }
    val appsByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val scaleMultiplier = snapshot.iconSizeScale.coerceIn(0.85f, 1.30f)
    val targetIconDp = (58f * scaleMultiplier).coerceAtMost(66f).dp
    val computedDockHeight = (snapshot.dockHeightDp.coerceAtLeast(if (scaleMultiplier > 1.12f) 90f else 84f)).dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(computedDockHeight)
                .liquidGlass(
                    cornerRadius = GlassRadii.dock,
                    tintLevel = GlassTintLevel.THICK,
                    useLiveBlur = false
                )
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (visibleItems.isEmpty()) {
                Text("Dock", color = Color.White.copy(alpha = 0.7f))
            } else {
                visibleItems.forEach { item ->
                    val app = appsByPkg[item.packageName]
                    val displayLabel = item.labelOverride ?: app?.label ?: item.packageName
                    val key = "${item.packageName}/${item.className}"
                    val bmp = iconBitmaps[key]
                    val imageBitmap = remember(bmp) { bmp?.asImageBitmap() }
                    val badgeCount = notificationCounts[item.packageName] ?: 0
                    val isBeingDragged = draggedItemId == item.id
                    val isHovered = hoveredTargetId == item.id
                    val scale by animateFloatAsState(
                        targetValue = when {
                            isHovered -> 1.10f
                            isEditMode -> 0.94f
                            else -> 1f
                        },
                        animationSpec = GlassMotion.snappy(snapshot.reduceMotion),
                        label = "dock_scale_${item.id}"
                    )
                    var iconRect = remember(item.id) { android.graphics.Rect() }
                    var rootRect = remember(item.id) { Rect.Zero }

                    Box(
                        modifier = Modifier
                            .size(targetIconDp + 4.dp)
                            .glassPressScale()
                            .onGloballyPositioned { coords ->
                                rootRect = coords.boundsInRoot()
                                onItemBoundsChanged(item.id, rootRect)
                                val b = coords.boundsInWindow()
                                iconRect = android.graphics.Rect(
                                    b.left.roundToInt(),
                                    b.top.roundToInt(),
                                    b.right.roundToInt(),
                                    b.bottom.roundToInt()
                                )
                            }
                            .semantics {
                                contentDescription = displayLabel
                            }
                            .appItemGestureHandler(
                                item = item,
                                isEditModeProvider = { latestEditMode.value },
                                hapticStrength = snapshot.hapticStrength,
                                view = view,
                                getBoundsInRoot = { rootRect },
                                onTouchStateChanged = onChildTouchStateChanged,
                                onTap = { onAppClick(item, iconRect) },
                                onLongPressOnly = { onAppLongClick(item) },
                                onDragStart = onItemDragStart,
                                onDragMove = onItemDragMove,
                                onDragEnd = onItemDragEnd,
                                onDragCancel = onItemDragCancel
                            )
                            .graphicsLayer {
                                alpha = if (isBeingDragged) 0.18f else 1f
                                scaleX = scale
                                scaleY = scale
                            }
                            .let { mod ->
                                if (isHovered) {
                                    mod.border(2.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(18.dp))
                                } else mod
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (imageBitmap != null) {
                            Image(
                                bitmap = imageBitmap,
                                contentDescription = displayLabel,
                                modifier = Modifier.size(targetIconDp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(targetIconDp - 2.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF1A1B21)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = displayLabel.take(1).uppercase(),
                                    color = Color.White,
                                    style = textStyles.title3
                                )
                            }
                        }

                        if (isEditMode && !isBeingDragged) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE5E5EA))
                                    .clickable { onRemoveClick(item) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remove from dock",
                                    tint = Color.Black,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        } else if (!isBeingDragged && snapshot.showNotificationDots && badgeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF453A)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (snapshot.showNotificationCount) {
                                    Text(
                                        text = badgeCount.coerceAtMost(99).toString(),
                                        color = Color.White,
                                        style = textStyles.caption2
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
