package com.glassos.wallpaper

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.glassos.data.SettingsStore
import com.glassos.glass.BackdropCache
import com.glassos.glass.GlassFallback
import com.glassos.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class WallpaperTarget {
    HOME,
    LOCK,
    BOTH
}

data class WallpaperEditParams(
    val blurRadius: Int = 0,
    val dimAlpha: Float = 0f,
    val brightness: Float = 0f,
    val saturation: Float = 1f,
    val vignette: Float = 0f,
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false
)

class WallpaperApplier(
    private val context: Context,
    private val backdropCache: BackdropCache,
    private val settingsStore: SettingsStore
) {

    fun processBitmapForApply(source: Bitmap, edit: WallpaperEditParams): Bitmap {
        val dm = context.resources.displayMetrics
        val maxW = (dm.widthPixels * 2).coerceAtMost(2880)
        val maxH = (dm.heightPixels * 2).coerceAtMost(3200)

        var working = downsampleIfOversized(source, maxW, maxH)

        if (edit.rotationDegrees != 0f || edit.flipHorizontal) {
            val m = Matrix().apply {
                if (edit.rotationDegrees != 0f) postRotate(edit.rotationDegrees)
                if (edit.flipHorizontal) postScale(-1f, 1f)
            }
            val rotated = Bitmap.createBitmap(working, 0, 0, working.width, working.height, m, true)
            if (rotated !== working && working !== source) working.recycle()
            working = rotated
        }

        if (edit.blurRadius > 0) {
            val blurred = GlassFallback.fastBlur(working, edit.blurRadius, downsample = 2)
            val upscaled = Bitmap.createScaledBitmap(blurred, working.width, working.height, true)
            blurred.recycle()
            if (working !== source) working.recycle()
            working = upscaled
        }

        val out = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cm = ColorMatrix().apply { setSaturation(edit.saturation.coerceIn(0.2f, 2.2f)) }
        val shift = edit.brightness.coerceIn(-0.4f, 0.4f) * 255f
        cm.postConcat(
            ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, shift,
                    0f, 1f, 0f, 0f, shift,
                    0f, 0f, 1f, 0f, shift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(working, 0f, 0f, paint)

        if (edit.dimAlpha > 0.01f) {
            canvas.drawColor(android.graphics.Color.argb((edit.dimAlpha.coerceIn(0f, 0.85f) * 255).toInt(), 0, 0, 0))
        }

        if (edit.vignette > 0.01f) {
            val r = (working.width.coerceAtLeast(working.height) * 0.75f).coerceAtLeast(1f)
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    working.width / 2f, working.height / 2f, r,
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.argb((edit.vignette.coerceIn(0f, 0.9f) * 220).toInt(), 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, working.width.toFloat(), working.height.toFloat(), vigPaint)
        }

        if (working !== source) working.recycle()
        return out
    }

    suspend fun applyBitmap(
        rawBitmap: Bitmap,
        target: WallpaperTarget,
        edit: WallpaperEditParams = WallpaperEditParams()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val processed = processBitmapForApply(rawBitmap, edit)
            val wm = WallpaperManager.getInstance(context)
            val flags = when (target) {
                WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            }
            wm.setBitmap(processed, null, true, flags)

            val analysis = backdropCache.updateFromBitmap(processed)
            settingsStore.update {
                it.copy(
                    dynamicWallpaperAccentHex = analysis.dominantAccentArgb,
                    dynamicWallpaperLuminance = analysis.statusBarLuminance
                )
            }
            Result.success(Unit)
        } catch (se: SecurityException) {
            Logger.e("WallpaperApplier", "Permission denied applying wallpaper", se)
            Result.failure(IllegalStateException("System blocked setting wallpaper. Check OEM wallpaper permissions.", se))
        } catch (oom: OutOfMemoryError) {
            Logger.e("WallpaperApplier", "OOM applying wallpaper", oom)
            Result.failure(IllegalStateException("Image too large for device memory. Try lowering resolution.", oom))
        } catch (t: Throwable) {
            Logger.e("WallpaperApplier", "Failed applying wallpaper", t)
            Result.failure(t)
        }
    }

    suspend fun saveToGallery(bitmap: Bitmap, title: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanName = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "glassos_wall" } + "_${System.currentTimeMillis()}.jpg"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, cleanName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/GlassOS")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("MediaStore insert returned null")
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                Result.success(uri.toString())
            } else {
                val dir = File(context.filesDir, "wallpapers").apply { mkdirs() }
                val file = File(dir, cleanName)
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                Result.success(file.absolutePath)
            }
        } catch (t: Throwable) {
            Logger.e("WallpaperApplier", "Save failed", t)
            Result.failure(t)
        }
    }

    fun decodeBoundedFile(path: String): Bitmap? {
        val dm = context.resources.displayMetrics
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, dm.widthPixels * 2, dm.heightPixels * 2)
        opts.inJustDecodeBounds = false
        return BitmapFactory.decodeFile(path, opts)
    }

    private fun downsampleIfOversized(src: Bitmap, maxW: Int, maxH: Int): Bitmap {
        if (src.width <= maxW && src.height <= maxH) return src
        val ratio = minOf(maxW.toFloat() / src.width, maxH.toFloat() / src.height)
        val tw = (src.width * ratio).toInt().coerceAtLeast(64)
        val th = (src.height * ratio).toInt().coerceAtLeast(64)
        return Bitmap.createScaledBitmap(src, tw, th, true)
    }

    private fun calculateInSampleSize(w: Int, h: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (h > reqH || w > reqW) {
            val halfH = h / 2
            val halfW = w / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
