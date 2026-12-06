package com.glassos.launcher

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass
import com.glassos.util.Haptics
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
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
    modifier: Modifier = Modifier
) {
    val snapshot = LocalThemeSnapshot.current
    val view = LocalView.current
    val visibleItems = dockItems.take(snapshot.dockIconCount.coerceIn(3, 6))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(snapshot.dockHeightDp.dp)
                .liquidGlass(
                    cornerRadius = GlassRadii.dock,
                    tintLevel = GlassTintLevel.REGULAR
                )
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (visibleItems.isEmpty()) {
                Text("Dock", color = Color.White.copy(alpha = 0.7f))
            } else {
                visibleItems.forEach { item ->
                    val app = installedApps.find { it.packageName == item.packageName }
                    val key = "${item.packageName}/${item.className}"
                    val bmp = iconBitmaps[key]
                    val badgeCount = notificationCounts[item.packageName] ?: 0
                    val scale by animateFloatAsState(
                        targetValue = if (isEditMode) 0.94f else 1f,
                        animationSpec = GlassMotion.snappy(snapshot.reduceMotion),
                        label = "dock_scale"
                    )
                    var iconRect = androidx.compose.runtime.remember(item.id) { android.graphics.Rect() }

                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .scale(scale)
                            .glassPressScale()
                            .onGloballyPositioned { coords ->
                                val b = coords.boundsInWindow()
                                iconRect = android.graphics.Rect(
                                    b.left.roundToInt(),
                                    b.top.roundToInt(),
                                    b.right.roundToInt(),
                                    b.bottom.roundToInt()
                                )
                            }
                            .semantics {
                                contentDescription = app?.label ?: item.packageName
                            }
                            .combinedClickable(
                                onClick = {
                                    Haptics.perform(view, Haptics.Type.TAP, snapshot.hapticStrength)
                                    onAppClick(item, iconRect)
                                },
                                onLongClick = {
                                    Haptics.perform(view, Haptics.Type.LONG_PRESS, snapshot.hapticStrength)
                                    onAppLongClick(item)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = app?.label ?: item.packageName,
                                modifier = Modifier.size((54f * snapshot.iconSizeScale).dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color.White)
                            }
                        }

                        if (isEditMode) {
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
                        } else if (snapshot.showNotificationDots && badgeCount > 0) {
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
                                        style = com.glassos.glass.LocalGlassTextStyles.current.caption2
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
