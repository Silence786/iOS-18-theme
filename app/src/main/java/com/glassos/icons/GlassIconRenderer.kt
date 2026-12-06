package com.glassos.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import com.glassos.glass.IconShape
import com.glassos.glass.IconStyle
import com.glassos.glass.ThemeSnapshot

object GlassIconRenderer {

    private const val ICON_SIZE = 192

    fun render(
        rawIcon: Drawable,
        snapshot: ThemeSnapshot,
        styleOverride: IconStyle? = null,
        customForeground: Bitmap? = null,
        backdropSample: Bitmap? = null
    ): Bitmap {
        val style = styleOverride ?: snapshot.iconStyle
        val size = ICON_SIZE
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val fgBitmap = customForeground ?: extractNormalizedForeground(
            rawIcon,
            size,
            snapshot.iconGlyphScale,
            snapshot.legacyBgHandling
        )

        val dominantColor = extractDominantColor(rawIcon, size)
        val accentColor = snapshot.effectiveAccentColor().let {
            Color.argb(
                255,
                (it.red * 255).toInt(),
                (it.green * 255).toInt(),
                (it.blue * 255).toInt()
            )
        }

        val maskPath = IconShapeMask.buildAndroidPath(
            shape = snapshot.iconShape,
            width = size.toFloat(),
            height = size.toFloat(),
            exponent = snapshot.squircleExponent
        )

        val layer = canvas.saveLayer(0f, 0f, size.toFloat(), size.toFloat(), null)
        canvas.clipPath(maskPath)

        when (style) {
            IconStyle.ORIGINAL -> {
                val base = rawIcon.toBitmap(size, size, Bitmap.Config.ARGB_8888)
                drawWithSaturation(canvas, base, size, snapshot.iconSaturation)
                base.recycle()
            }

            IconStyle.LIQUID_GLASS -> {
                // Translucent colored tile derived from icon dominant hue
                val topCol = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(dominantColor, Color.WHITE, 0.25f), 200)
                val botCol = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(dominantColor, Color.BLACK, 0.28f), 215)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), topCol, botCol, Shader.TileMode.CLAMP)
                }
                canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

                // Soft inner glow
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        size * 0.35f, size * 0.28f, size * 0.7f,
                        Color.argb(90, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), glowPaint)

                // Embossed foreground glyph
                drawGlyphWithPadding(canvas, fgBitmap, size, snapshot.iconPaddingDp, snapshot.iconSaturation, shadow = true)
                drawGlossAndRim(canvas, maskPath, size, snapshot.iconGloss, snapshot.iconRimLight, snapshot.iconInnerShadow)
            }

            IconStyle.FROSTED_TILE -> {
                if (backdropSample != null) {
                    val scaledBackdrop = Bitmap.createScaledBitmap(backdropSample, size, size, true)
                    canvas.drawBitmap(scaledBackdrop, 0f, 0f, null)
                    scaledBackdrop.recycle()
                } else {
                    canvas.drawColor(Color.argb(180, 38, 44, 62))
                }
                canvas.drawColor(Color.argb(65, 255, 255, 255))
                drawGlyphWithPadding(canvas, fgBitmap, size, snapshot.iconPaddingDp, snapshot.iconSaturation, shadow = true)
                drawGlossAndRim(canvas, maskPath, size, snapshot.iconGloss * 0.8f, snapshot.iconRimLight, snapshot.iconInnerShadow)
            }

            IconStyle.TINTED_MONO -> {
                val isDark = snapshot.themeMode != com.glassos.glass.ThemeMode.LIGHT
                val tileBg = if (isDark) Color.argb(220, 24, 26, 34) else Color.argb(230, 242, 244, 250)
                canvas.drawColor(tileBg)
                val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(accentColor, PorterDuff.Mode.SRC_IN)
                }
                val pad = ((snapshot.iconPaddingDp / 48f) * size).toInt().coerceIn(0, size / 3)
                val dest = android.graphics.Rect(pad, pad, size - pad, size - pad)
                canvas.drawBitmap(fgBitmap, null, dest, tintPaint)
                drawGlossAndRim(canvas, maskPath, size, snapshot.iconGloss * 0.65f, snapshot.iconRimLight, snapshot.iconInnerShadow)
            }

            IconStyle.OUTLINE_GLASS -> {
                canvas.drawColor(Color.argb(36, 255, 255, 255))
                drawGlyphWithPadding(canvas, fgBitmap, size, snapshot.iconPaddingDp, snapshot.iconSaturation, shadow = false)
                val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = 6f
                    shader = LinearGradient(
                        0f, 0f, size.toFloat(), size.toFloat(),
                        Color.argb(235, 255, 255, 255),
                        Color.argb(110, 160, 210, 255),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawPath(maskPath, rimPaint)
            }
        }

        canvas.restoreToCount(layer)
        if (customForeground == null) {
            fgBitmap.recycle()
        }
        return out
    }

    private fun extractNormalizedForeground(
        drawable: Drawable,
        size: Int,
        glyphScale: Float,
        legacyBgHandling: String
    ): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val safeScale = glyphScale.coerceIn(0.55f, 1.05f)
        if (drawable is AdaptiveIconDrawable && drawable.foreground != null) {
            val fg = drawable.foreground
            val inset = ((1f - safeScale) * size * 0.5f).toInt()
            // AdaptiveIconDrawable foreground uses 108dp canvas with 72dp safe zone
            val expand = (size * 0.14f).toInt()
            fg.setBounds(inset - expand, inset - expand, size - inset + expand, size - inset + expand)
            fg.draw(canvas)
            return out
        }

        val raw = drawable.toBitmap(size, size, Bitmap.Config.ARGB_8888)
        val processed = if (legacyBgHandling == "white_remove") removeNearWhiteCorners(raw) else raw
        val inset = ((1f - safeScale) * size * 0.5f).toInt()
        val dst = android.graphics.Rect(inset, inset, size - inset, size - inset)
        canvas.drawBitmap(processed, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        if (processed !== raw) processed.recycle()
        raw.recycle()
        return out
    }

    private fun removeNearWhiteCorners(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val corner = src.getPixel(2, 2)
        val r = Color.red(corner)
        val g = Color.green(corner)
        val b = Color.blue(corner)
        if (r < 235 || g < 235 || b < 235) return src

        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val p = pixels[i]
            val pr = Color.red(p)
            val pg = Color.green(p)
            val pb = Color.blue(p)
            if (pr > 238 && pg > 238 && pb > 238) {
                pixels[i] = Color.TRANSPARENT
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun extractDominantColor(drawable: Drawable, size: Int): Int {
        return try {
            val bmp = drawable.toBitmap(48, 48, Bitmap.Config.ARGB_8888)
            val palette = Palette.from(bmp).maximumColorCount(8).generate()
            val c = palette.getVibrantColor(palette.getDominantColor(0xFF0A84FF.toInt()))
            bmp.recycle()
            c
        } catch (_: Throwable) {
            0xFF0A84FF.toInt()
        }
    }

    private fun drawWithSaturation(canvas: Canvas, bmp: Bitmap, size: Int, saturation: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) })
        }
        canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 0, size, size), paint)
    }

    private fun drawGlyphWithPadding(
        canvas: Canvas,
        fg: Bitmap,
        size: Int,
        paddingDp: Float,
        saturation: Float,
        shadow: Boolean
    ) {
        val pad = ((paddingDp / 64f) * size).toInt().coerceIn(0, size / 3)
        val dst = android.graphics.Rect(pad, pad, size - pad, size - pad)
        if (shadow) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = PorterDuffColorFilter(Color.argb(72, 0, 0, 0), PorterDuff.Mode.SRC_IN)
            }
            val shadowDst = android.graphics.Rect(pad, pad + 5, size - pad, size - pad + 5)
            canvas.drawBitmap(fg, null, shadowDst, shadowPaint)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) })
        }
        canvas.drawBitmap(fg, null, dst, paint)
    }

    private fun drawGlossAndRim(
        canvas: Canvas,
        maskPath: android.graphics.Path,
        size: Int,
        gloss: Float,
        rimLight: Float,
        innerShadow: Float
    ) {
        if (gloss > 0.02f) {
            val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, size * 0.55f,
                    Color.argb((gloss.coerceIn(0f, 1f) * 95).toInt(), 255, 255, 255),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, size.toFloat(), size * 0.55f, glossPaint)
        }

        if (innerShadow > 0.02f) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 8f
                shader = LinearGradient(
                    0f, 0f, size.toFloat(), size.toFloat(),
                    Color.TRANSPARENT,
                    Color.argb((innerShadow.coerceIn(0f, 1f) * 110).toInt(), 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(maskPath, shadowPaint)
        }

        if (rimLight > 0.02f) {
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4.5f
                shader = LinearGradient(
                    0f, 0f, size.toFloat(), size.toFloat(),
                    Color.argb((rimLight.coerceIn(0f, 1f) * 230).toInt(), 255, 255, 255),
                    Color.argb((rimLight.coerceIn(0f, 1f) * 45).toInt(), 255, 255, 255),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(maskPath, rimPaint)
        }
    }
}
