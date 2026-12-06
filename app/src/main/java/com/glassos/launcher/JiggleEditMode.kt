package com.glassos.launcher

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.glassos.data.PageEntity
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
import com.glassos.glass.liquidGlass

@Composable
fun rememberJiggleAngle(enabled: Boolean, phaseSeed: Int): Float {
    val snapshot = LocalThemeSnapshot.current
    if (!enabled || snapshot.reduceMotion) return 0f
    val transition = rememberInfiniteTransition(label = "jiggle")
    val phase = (phaseSeed % 5) * 40
    val angle by transition.animateFloat(
        initialValue = -2.0f,
        targetValue = 2.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 150 + phase, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jiggle_angle"
    )
    return angle
}

@Composable
fun EditModeTopBar(
    onAddWidget: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenWalls: () -> Unit,
    onDone: () -> Unit
) {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .glassPressScale()
                    .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
                    .clickable(onClick = onAddWidget)
                    .testTag("add_widget_button")
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Widget", tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(3.dp))
                Text("Widget", color = Color.White, style = textStyles.caption1)
            }

            Row(
                modifier = Modifier
                    .glassPressScale()
                    .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
                    .clickable(onClick = onOpenCustomize)
                    .testTag("edit_customize_button")
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = "Customize Icons", tint = Color.White, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Customize", color = Color.White, style = textStyles.caption1)
            }

            Row(
                modifier = Modifier
                    .glassPressScale()
                    .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
                    .clickable(onClick = onOpenWalls)
                    .testTag("edit_walls_button")
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Wallpaper, contentDescription = "Wallpapers", tint = Color.White, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Walls", color = Color.White, style = textStyles.caption1)
            }
        }

        Row(
            modifier = Modifier
                .glassPressScale()
                .liquidGlass(
                    cornerRadius = GlassRadii.xlarge,
                    tintLevel = GlassTintLevel.THICK,
                    accentTint = snapshot.effectiveAccentColor()
                )
                .clickable(onClick = onDone)
                .testTag("done_edit_button")
                .padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Check, contentDescription = "Done editing", tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(3.dp))
            Text("Done", color = Color.White, style = textStyles.caption1)
        }
    }
}

@Composable
fun PageOverviewDialog(
    pages: List<PageEntity>,
    onToggleVisibility: (PageEntity) -> Unit,
    onAddPage: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val textStyles = LocalGlassTextStyles.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.THICK)
                .clickable(enabled = false) {}
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Edit Pages", color = Color.White, style = textStyles.title2)
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onAddPage)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add page", tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Page", color = Color.White, style = textStyles.footnote)
                }
            }

            Spacer(Modifier.height(16.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.height(280.dp)
            ) {
                items(pages, key = { it.pageIndex }) { page ->
                    Column(
                        modifier = Modifier
                            .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN)
                            .clickable {
                                onSelectPage(page.pageIndex)
                                onDismiss()
                            }
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 56.dp, height = 84.dp)
                                .graphicsLayer { alpha = if (page.hidden) 0.4f else 1f }
                                .background(Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${page.pageIndex + 1}", color = Color.White, style = textStyles.title3)
                        }
                        Spacer(Modifier.height(8.dp))
                        Icon(
                            imageVector = if (page.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (page.hidden) "Show page" else "Hide page",
                            tint = Color.White,
                            modifier = Modifier
                                .size(24.dp)
                                .clickable { onToggleVisibility(page) }
                        )
                    }
                }
            }
        }
    }
}
