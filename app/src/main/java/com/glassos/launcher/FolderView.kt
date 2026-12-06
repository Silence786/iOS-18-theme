package com.glassos.launcher

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glassos.data.FolderEntity
import com.glassos.data.HomeItemEntity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.glassos.glass.BlurredBackdropLayer
import com.glassos.glass.GlassMotion
import com.glassos.glass.glassPressScale
import com.glassos.glass.GlassPreset
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.liquidGlass

@Composable
fun FolderMiniIcon(
    folder: FolderEntity,
    itemsInside: List<HomeItemEntity>,
    iconBitmaps: Map<String, Bitmap>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val presetOverride = when (snapshot.folderStyle) {
        "dark" -> GlassPreset.DARK_SMOKE
        "plain" -> GlassPreset.SOLID
        else -> null
    }

    Column(
        modifier = modifier
            .glassPressScale()
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size((58f * snapshot.iconSizeScale).dp)
                .liquidGlass(
                    cornerRadius = GlassRadii.medium,
                    tintLevel = GlassTintLevel.THIN,
                    presetOverride = presetOverride
                )
                .padding(6.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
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
