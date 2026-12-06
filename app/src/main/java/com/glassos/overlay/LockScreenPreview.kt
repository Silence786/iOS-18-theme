package com.glassos.overlay

import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassos.data.SettingsStore
import com.glassos.glass.FontChoice
import com.glassos.glass.GlassFonts
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.glassPressScale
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
    wallpaperApplier: WallpaperApplier,
    settingsStore: SettingsStore
) {
    val context = LocalContext.current
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current
    val scope = rememberCoroutineScope()

    var depthBlur by remember { mutableFloatStateOf(0f) }
    var wallIdx by remember { mutableIntStateOf(0) }
    val fonts = listOf(FontChoice.IOS_ROUNDED, FontChoice.IOS_PRO, FontChoice.OUTFIT, FontChoice.INTER, FontChoice.SYSTEM)
    val clockPalette = listOf(
        0xFFFFFFFFL,
        0xFF64D2FFL,
        0xFF0A84FFL,
        0xFFBF5AF2L,
        0xFFFF375FL,
        0xFFFFD60AL,
        0xFF30D158L,
        0xFFFF9F0AL,
        0xFFD1D5DBL
    )

    val selectedItem = wallpaperRepository.curatedWallpapers[wallIdx % wallpaperRepository.curatedWallpapers.size]
    var compatBlurredPreview by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(selectedItem.id, depthBlur) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && depthBlur > 0.5f) {
            kotlinx.coroutines.delay(50)
            compatBlurredPreview = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val src = wallpaperRepository.renderProceduralBitmap(selectedItem)
                com.glassos.glass.GlassFallback.fastBlur(src, depthBlur.toInt().coerceAtLeast(1), downsample = 3)
            }
        } else {
            compatBlurredPreview = null
        }
    }

    val dateStr = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
    val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    val clockColor = Color(snapshot.lockClockColorHex)
    val clockFont = GlassFonts.resolve(snapshot.lockClockFontChoice)
    val clockWeight = if (snapshot.lockClockBold) FontWeight.Bold else FontWeight.Light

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
                "Customize your Silence iOS 18 Lock Screen clock colour, font, and wallpaper depth here or directly by tapping the clock on the Lock Screen.",
                color = Color.White.copy(alpha = 0.85f),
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
            ) {
                val previewModifier = Modifier
                    .fillMaxSize()
                    .let { mod ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && depthBlur > 0.5f) {
                            mod.blur((depthBlur * 0.65f).dp)
                        } else mod
                    }

                val compatBmp = compatBlurredPreview
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && compatBmp != null && depthBlur > 0.5f) {
                    val imgBmp = remember(compatBmp) { compatBmp.asImageBitmap() }
                    Image(
                        bitmap = imgBmp,
                        contentDescription = selectedItem.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (selectedItem.drawableResId != 0) {
                    Image(
                        painter = painterResource(id = selectedItem.drawableResId),
                        contentDescription = selectedItem.title,
                        contentScale = ContentScale.Crop,
                        modifier = previewModifier
                    )
                } else {
                    Box(
                        modifier = previewModifier.background(
                            Brush.linearGradient(
                                selectedItem.paletteColors.map { Color(it) }
                                    .ifEmpty { listOf(Color(0xFF0A0B0F), Color(0xFF282B36)) }
                            )
                        )
                    )
                }
                Column(
                    modifier = Modifier.fillMaxSize().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        DynamicIslandPill(isLockedMode = true)
                        Spacer(Modifier.height(10.dp))
                        Text(dateStr, color = clockColor.copy(alpha = 0.9f), style = textStyles.footnote.copy(fontFamily = clockFont))
                        Text(
                            timeStr,
                            color = clockColor,
                            fontFamily = clockFont,
                            fontWeight = clockWeight,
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Clock Font", color = Color.White, style = textStyles.headline)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                fonts.forEach { fc ->
                    val selected = snapshot.lockClockFontChoice == fc
                    Box(
                        modifier = Modifier
                            .glassPressScale()
                            .liquidGlass(
                                cornerRadius = GlassRadii.medium,
                                tintLevel = if (selected) GlassTintLevel.THICK else GlassTintLevel.ULTRA_THIN,
                                accentTint = if (selected) snapshot.effectiveAccentColor() else null
                            )
                            .clickable {
                                scope.launch { settingsStore.update { it.copy(lockClockFontChoice = fc) } }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(fc.label, color = Color.White, style = textStyles.caption1.copy(fontFamily = GlassFonts.resolve(fc)))
                    }
                }
            }

            Text("Clock Colour", color = Color.White, style = textStyles.headline)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                clockPalette.forEach { hex ->
                    val selected = snapshot.lockClockColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .glassPressScale()
                            .clip(CircleShape)
                            .background(Color(hex))
                            .then(
                                if (selected) Modifier.border(3.dp, Color.White, CircleShape)
                                else Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            )
                            .clickable {
                                scope.launch { settingsStore.update { it.copy(lockClockColorHex = hex) } }
                            }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(true to "Bold Clock", false to "Light Clock").forEach { (isBold, label) ->
                    val active = snapshot.lockClockBold == isBold
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .glassPressScale()
                            .liquidGlass(
                                cornerRadius = GlassRadii.medium,
                                tintLevel = if (active) GlassTintLevel.THICK else GlassTintLevel.ULTRA_THIN,
                                accentTint = if (active) snapshot.effectiveAccentColor() else null
                            )
                            .clickable {
                                scope.launch { settingsStore.update { it.copy(lockClockBold = isBold) } }
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = Color.White, style = textStyles.caption1)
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

            Button(
                onClick = {
                    context.startActivity(
                        android.content.Intent(context, LockScreenActivity::class.java)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Preview Live Lock Screen & Dynamic Island")
            }

            Text(
                "Silence iOS 18 · Developed by Silence",
                color = Color.White.copy(alpha = 0.65f),
                style = textStyles.caption2
            )
        }
        Spacer(Modifier.height(80.dp))
    }
}
