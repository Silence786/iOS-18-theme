package com.glassos.glass

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import com.example.R
import com.glassos.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

data class WallpaperAnalysis(
    val dominantAccentArgb: Long = 0xFF3A3F52,
    val secondaryAccentArgb: Long = 0xFF52586B,
    val statusBarLuminance: Float = 0.25f,
    val overallLuminance: Float = 0.30f,
    val sourceBitmap: Bitmap? = null,
    val lightBlurBitmap: Bitmap? = null,
    val mediumBlurBitmap: Bitmap? = null,
    val heavyBlurBitmap: Bitmap? = null
)

class BackdropCache(private val context: Context) {

    private val _analysis = MutableStateFlow(WallpaperAnalysis())
    val analysis: StateFlow<WallpaperAnalysis> = _analysis.asStateFlow()

    @Volatile
    private var cachedSource: Bitmap? = null

    suspend fun refreshFromSystemOrFallback(fallbackBitmap: Bitmap? = null): WallpaperAnalysis =
        withContext(Dispatchers.Default) {
            val raw = fallbackBitmap ?: captureSystemWallpaperOrGenerate()
            val source = scaleDownForCache(raw, 900, 1950)
            cachedSource = source
            val analysis = computeAnalysis(source)
            _analysis.value = analysis
            analysis
        }

    suspend fun updateFromBitmap(bitmap: Bitmap): WallpaperAnalysis = withContext(Dispatchers.Default) {
        val scaled = scaleDownForCache(bitmap, 1080, 2340)
        cachedSource = scaled
        val analysis = computeAnalysis(scaled)
        _analysis.value = analysis
        analysis
    }

    @SuppressLint("MissingPermission")
    private fun captureSystemWallpaperOrGenerate(): Bitmap {
        try {
            val wm = WallpaperManager.getInstance(context)
            val drawable = wm.peekDrawable()
            if (drawable != null) {
                val bmp = drawable.toBitmap(
                    width = drawable.intrinsicWidth.coerceIn(720, 1440),
                    height = drawable.intrinsicHeight.coerceIn(1280, 2880),
                    config = Bitmap.Config.ARGB_8888
                )
                return bmp
            }
        } catch (t: SecurityException) {
            Logger.w("BackdropCache", "Cannot peek system wallpaper without permission; using crisp bundled wallpaper", t)
        } catch (t: Throwable) {
            Logger.w("BackdropCache", "Using crisp bundled wallpaper", t)
        }
        return BitmapFactory.decodeResource(context.resources, R.drawable.wall_ios_purple_1796539511392)
            ?: generateDefaultMeshBitmap(1080, 2340)
    }

    fun generateDefaultMeshBitmap(width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(
                0xFF060609.toInt(),
                0xFF12131A.toInt(),
                0xFF1D1F2A.toInt(),
                0xFF282B3A.toInt(),
                0xFF08090C.toInt()
            ),
            floatArrayOf(0f, 0.28f, 0.55f, 0.80f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        return bmp
    }

    private fun computeAnalysis(source: Bitmap): WallpaperAnalysis {
        val palette = Palette.from(source).maximumColorCount(12).generate()
        val dominantInt = palette.getVibrantColor(
            palette.getDominantColor(0xFF3A3F52.toInt())
        )
        val secondaryInt = palette.getLightVibrantColor(
            palette.getMutedColor(0xFF52586B.toInt())
        )
        val statusLum = sampleTopLuminance(source)
        val overallLum = sampleOverallLuminance(source)

        val lightBlur = GlassFallback.fastBlur(source, radius = 14, downsample = 3)
        val mediumBlur = GlassFallback.fastBlur(source, radius = 32, downsample = 4)
        val heavyBlur = GlassFallback.fastBlur(source, radius = 56, downsample = 5)

        return WallpaperAnalysis(
            dominantAccentArgb = (dominantInt.toLong() and 0xFFFFFFFFL) or 0xFF000000L,
            secondaryAccentArgb = (secondaryInt.toLong() and 0xFFFFFFFFL) or 0xFF000000L,
            statusBarLuminance = statusLum,
            overallLuminance = overallLum,
            sourceBitmap = source,
            lightBlurBitmap = lightBlur,
            mediumBlurBitmap = mediumBlur,
            heavyBlurBitmap = heavyBlur
        )
    }

    private fun sampleTopLuminance(bmp: Bitmap): Float {
        val topH = (bmp.height * 0.08f).toInt().coerceAtLeast(1)
        var sum = 0.0
        var count = 0
        val stepX = (bmp.width / 16).coerceAtLeast(1)
        val stepY = (topH / 4).coerceAtLeast(1)
        var y = 0
        while (y < topH) {
            var x = 0
            while (x < bmp.width) {
                val p = bmp.getPixel(x, y)
                sum += relativeLuminance(p)
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count == 0) 0.3f else (sum / count).toFloat()
    }

    private fun sampleOverallLuminance(bmp: Bitmap): Float {
        var sum = 0.0
        var count = 0
        val stepX = (bmp.width / 16).coerceAtLeast(1)
        val stepY = (bmp.height / 24).coerceAtLeast(1)
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                sum += relativeLuminance(bmp.getPixel(x, y))
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count == 0) 0.3f else (sum / count).toFloat()
    }

    private fun relativeLuminance(argb: Int): Double {
        val r = Color.red(argb) / 255.0
        val g = Color.green(argb) / 255.0
        val b = Color.blue(argb) / 255.0
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun scaleDownForCache(bmp: Bitmap, maxW: Int, maxH: Int): Bitmap {
        if (bmp.width <= maxW && bmp.height <= maxH) return bmp
        val ratio = minOf(maxW.toFloat() / bmp.width, maxH.toFloat() / bmp.height)
        val tw = (bmp.width * ratio).toInt().coerceAtLeast(16)
        val th = (bmp.height * ratio).toInt().coerceAtLeast(16)
        return Bitmap.createScaledBitmap(bmp, tw, th, true)
    }

    fun kMeansDominantHex(bmp: Bitmap): Long {
        val tiny = Bitmap.createScaledBitmap(bmp, 24, 24, true)
        val pixels = IntArray(24 * 24)
        tiny.getPixels(pixels, 0, 24, 0, 0, 24, 24)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        for (p in pixels) {
            val r = Color.red(p)
            val g = Color.green(p)
            val b = Color.blue(p)
            val sat = sqrt(((r - g) * (r - g) + (g - b) * (g - b)).toDouble())
            if (sat > 20.0) {
                rSum += r
                gSum += g
                bSum += b
                count++
            }
        }
        if (count == 0L) return 0xFF3A3F52
        val avgR = (rSum / count).toInt().coerceIn(0, 255)
        val avgG = (gSum / count).toInt().coerceIn(0, 255)
        val avgB = (bSum / count).toInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (avgR.toLong() shl 16) or (avgG.toLong() shl 8) or avgB.toLong()
    }
}
