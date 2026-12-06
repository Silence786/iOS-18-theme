package com.glassos.overlay

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassos.glass.FontChoice
import com.glassos.glass.GlassFonts
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.liquidGlass
import com.glassos.wallpaper.WallpaperApplier
import com.glassos.wallpaper.WallpaperEditParams
import com.glassos.wallpaper.WallpaperRepository
import com.glassos.wallpaper.WallpaperTarget
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LockScreenStudioScreen(
    wallpaperRepository: WallpaperRepository,
    wallpaperApplier: WallpaperApplier
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val scope = rememberCoroutineScope()

    var clockFontIdx by remember { mutableIntStateOf(0) }
    var depthBlur by remember { mutableFloatStateOf(0f) }
    var wallIdx by remember { mutableIntStateOf(0) }
    val fonts = listOf(FontChoice.INTER, FontChoice.OUTFIT, FontChoice.SYSTEM)

    val selectedItem = wallpaperRepository.curatedWallpapers[wallIdx % wallpaperRepository.curatedWallpapers.size]
    val dateStr = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
    val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Lock Screen Studio", color = Color.White, style = textStyles.largeTitle)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.THIN)
                .padding(12.dp)
        ) {
            Text(
                "Android Security Notice: Third-party apps cannot safely replace the system Lock Screen. Design your wallpaper depth & preview here, then apply directly to your Lock Screen.",
                color = Color.White.copy(alpha = 0.8f),
                style = textStyles.caption1
            )
        }

        // Interactive Lock Screen Preview
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(230.dp)
                    .aspectRatio(0.48f)
                    .liquidGlass(cornerRadius = 34.dp, tintLevel = GlassTintLevel.ULTRA_THIN, useLiveBlur = false)
                    .background(
                        Brush.linearGradient(
                            selectedItem.paletteColors.map { Color(it) }
                                .ifEmpty { listOf(Color(0xFF0A1026), Color(0xFF0A84FF)) }
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height(14.dp))
                        Text(dateStr, color = Color.White.copy(alpha = 0.9f), style = textStyles.footnote)
                        Text(
                            timeStr,
                            color = Color.White,
                            fontFamily = GlassFonts.resolve(fonts[clockFontIdx % fonts.size]),
                            fontSize = 54.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN, useLiveBlur = false),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("22° Clear", color = Color.White, style = textStyles.caption1)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .liquidGlass(cornerRadius = GlassRadii.medium, tintLevel = GlassTintLevel.THIN, useLiveBlur = false),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("88% Bat", color = Color.White, style = textStyles.caption1)
                        }
                    }
                }
            }
        }

        // Studio Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Clock Typography", color = Color.White, style = textStyles.headline)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fonts.forEachIndexed { i, fc ->
                    Box(
                        modifier = Modifier
                            .liquidGlass(
                                cornerRadius = GlassRadii.medium,
                                tintLevel = if (clockFontIdx == i) GlassTintLevel.THICK else GlassTintLevel.ULTRA_THIN,
                                accentTint = if (clockFontIdx == i) snapshot.effectiveAccentColor() else null
                            )
                            .clickable { clockFontIdx = i }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(fc.label, color = Color.White, style = textStyles.caption1)
                    }
                }
            }

            Text("Depth Blur (${depthBlur.toInt()} px)", color = Color.White, style = textStyles.subhead)
            Slider(value = depthBlur, onValueChange = { depthBlur = it }, valueRange = 0f..40f)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { wallIdx = (wallIdx + 1) % wallpaperRepository.curatedWallpapers.size },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cycle Backdrop")
                }
                Button(
                    onClick = {
                        scope.launch {
                            val bmp = wallpaperRepository.renderProceduralBitmap(selectedItem)
                            val res = wallpaperApplier.applyBitmap(
                                bmp,
                                WallpaperTarget.LOCK,
                                WallpaperEditParams(blurRadius = depthBlur.toInt())
                            )
                            Toast.makeText(
                                context,
                                if (res.isSuccess) "Lock Screen wallpaper updated" else "Failed: ${res.exceptionOrNull()?.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Apply to Lock")
                }
            }
        }
        Spacer(Modifier.height(80.dp))
    }
}
