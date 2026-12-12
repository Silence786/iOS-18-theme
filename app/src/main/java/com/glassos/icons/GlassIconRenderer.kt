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
import android.os.Build
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import com.glassos.glass.IconShape
import com.glassos.glass.IconStyle
import com.glassos.glass.ThemeSnapshot

object GlassIconRenderer {

    private const val ICON_SIZE = 288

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
        val isDark = snapshot.isDarkResolved(true)

        val fgBitmap: Bitmap? = if (style == IconStyle.ORIGINAL) {
            null
        } else {
            customForeground ?: extractNormalizedForeground(
                drawable = rawIcon,
                size = size,
                glyphScale = snapshot.iconGlyphScale,
                legacyBgHandling = if (style == IconStyle.IOS_DARK || isDark) "white_remove" else snapshot.legacyBgHandling
            )
        }

        val dominantColor = extractDominantColor(rawIcon, size)
        val vibrantDominant = boostColorVibrance(dominantColor)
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
                if (customForeground != null) {
                    drawBitmapCenterCrop(canvas, customForeground, size, snapshot.iconSaturation)
                } else if (rawIcon is AdaptiveIconDrawable) {
                    val safeAdaptive = (rawIcon.mutate() as? AdaptiveIconDrawable) ?: rawIcon
                    val adaptiveBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                    val adaptiveCanvas = Canvas(adaptiveBmp)
                    val expand = (size * 0.25f).toInt()
                    safeAdaptive.background?.let { bg ->
                        bg.setBounds(-expand, -expand, size + expand, size + expand)
                        bg.draw(adaptiveCanvas)
                    }
                    safeAdaptive.foreground?.let { fg ->
                        fg.setBounds(-expand, -expand, size + expand, size + expand)
                        fg.draw(adaptiveCanvas)
                    }
                    drawWithSaturation(canvas, adaptiveBmp, size, snapshot.iconSaturation)
                    adaptiveBmp.recycle()
                } else {
                    val base = rawIcon.toBitmap(size, size, Bitmap.Config.ARGB_8888)
                    drawWithSaturation(canvas, base, size, snapshot.iconSaturation)
                    base.recycle()
                }
            }

            IconStyle.IOS_DARK -> {
                // Authentic iPhone iOS 18 Dark Mode matte obsidian squircle matching reference pack
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, size.toFloat(),
                        intArrayOf(Color.rgb(24, 25, 30), Color.rgb(15, 16, 20), Color.rgb(10, 11, 14)),
                        floatArrayOf(0f, 0.52f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

                // Subtle top-half dark ambient hue wash
                val auraCenterColor = ColorUtils.setAlphaComponent(vibrantDominant, 52)
                val auraMidColor = ColorUtils.setAlphaComponent(vibrantDominant, 14)
                val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
                    shader = RadialGradient(
                        size * 0.5f, size * 0.26f, size * 0.84f,
                        intArrayOf(auraCenterColor, auraMidColor, Color.TRANSPARENT),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), auraPaint)

                // High-contrast vivid HD foreground glyph (larger & punchier)
                val resolvedFg = fgBitmap!!
                drawGlyphWithPadding(
                    canvas = canvas,
                    fg = resolvedFg,
                    size = size,
                    paddingDp = snapshot.iconPaddingDp.coerceAtMost(5f),
                    saturation = (snapshot.iconSaturation * 1.22f).coerceAtMost(1.85f),
                    shadow = true,
                    luminanceBoost = 1.10f
                )
                drawGlossAndRim(
                    canvas = canvas,
                    maskPath = maskPath,
                    size = size,
                    gloss = snapshot.iconGloss * 0.25f,
                    rimLight = snapshot.iconRimLight.coerceAtLeast(0.55f) * 0.65f,
                    innerShadow = snapshot.iconInnerShadow * 0.7f
                )
            }

            IconStyle.LIQUID_GLASS -> {
                val resolvedFg = fgBitmap!!
                // Translucent colored tile derived from icon dominant hue (darkened seamlessly in Dark Mode)
                val topCol = if (isDark) {
                    ColorUtils.setAlphaComponent(ColorUtils.blendARGB(vibrantDominant, Color.rgb(16, 18, 26), 0.58f), 232)
                } else {
                    ColorUtils.setAlphaComponent(ColorUtils.blendARGB(dominantColor, Color.WHITE, 0.25f), 205)
                }
                val botCol = if (isDark) {
                    ColorUtils.setAlphaComponent(ColorUtils.blendARGB(vibrantDominant, Color.rgb(8, 9, 13), 0.78f), 244)
                } else {
                    ColorUtils.setAlphaComponent(ColorUtils.blendARGB(dominantColor, Color.BLACK, 0.28f), 220)
                }
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
                    shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), topCol, botCol, Shader.TileMode.CLAMP)
                }
                canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

                // Soft inner glow
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        size * 0.35f, size * 0.28f, size * 0.7f,
                        Color.argb(if (isDark) 58 else 90, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), glowPaint)

                // Embossed foreground glyph
                drawGlyphWithPadding(canvas, resolvedFg, size, snapshot.iconPaddingDp, snapshot.iconSaturation, shadow = true)
                drawGlossAndRim(canvas, maskPath, size, snapshot.iconGloss, snapshot.iconRimLight, snapshot.iconInnerShadow)
            }

            IconStyle.FROSTED_TILE -> {
                val resolvedFg = fgBitmap!!
                if (backdropSample != null) {
                    val scaledBackdrop = Bitmap.createScaledBitmap(backdropSample, size, size, true)
                    canvas.drawBitmap(scaledBackdrop, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    scaledBackdrop.recycle()
                } else {
                    canvas.drawColor(Color.argb(200, 28, 32, 46))
                }
                canvas.drawColor(if (isDark) Color.argb(95, 12, 14, 20) else Color.argb(65, 255, 255, 255))
                drawGlyphWithPadding(canvas, resolvedFg, size, snapshot.iconPaddingDp, snapshot.iconSaturation, shadow = true)
                drawGlossAndRim(canvas, maskPath, size, snapshot.iconGloss * 0.8f, snapshot.iconRimLight, snapshot.iconInnerShadow)
            }

            IconStyle.TINTED_MONO -> {
                val resolvedFg = fgBitmap!!
                val tileBg = if (isDark) Color.argb(235, 16, 17, 22) else Color.argb(230, 242, 244, 250)
                canvas.drawColor(tileBg)
                val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(accentColor, PorterDuff.Mode.SRC_IN)
                }
                val pad = ((snapshot.iconPaddingDp / 48f) * size).toInt().coerceIn(0, size / 3)
                val dest = android.graphics.Rect(pad, pad, size - pad, size - pad)
                canvas.drawBitmap(resolvedFg, null, dest, tintPaint)
                drawGlossAndRim(canvas, maskPath, size, snapshot.iconGloss * 0.65f, snapshot.iconRimLight, snapshot.iconInnerShadow)
            }

            IconStyle.OUTLINE_GLASS -> {
                val resolvedFg = fgBitmap!!
                canvas.drawColor(if (isDark) Color.argb(85, 10, 12, 18) else Color.argb(36, 255, 255, 255))
                drawGlyphWithPadding(canvas, resolvedFg, size, snapshot.iconPaddingDp, snapshot.iconSaturation, shadow = false)
                val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.style = Paint.Style.STROKE
                    strokeWidth = 7f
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
            fgBitmap?.recycle()
        }
        return out
    }

    private fun boostColorVibrance(color: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        hsl[1] = (hsl[1] * 1.25f).coerceIn(0.45f, 1f)
        hsl[2] = hsl[2].coerceIn(0.42f, 0.68f)
        return ColorUtils.HSLToColor(hsl)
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
        canvas.drawBitmap(processed, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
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
        if (r < 232 || g < 232 || b < 232) return src

        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val p = pixels[i]
            val pr = Color.red(p)
            val pg = Color.green(p)
            val pb = Color.blue(p)
            if (pr > 235 && pg > 235 && pb > 235) {
                pixels[i] = Color.TRANSPARENT
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun extractDominantColor(drawable: Drawable, size: Int): Int {
        return try {
            val bmp = drawable.toBitmap(64, 64, Bitmap.Config.ARGB_8888)
            val palette = Palette.from(bmp).maximumColorCount(8).generate()
            val c = palette.getVibrantColor(palette.getDominantColor(0xFF3A3F52.toInt()))
            bmp.recycle()
            c
        } catch (_: Throwable) {
            0xFF3A3F52.toInt()
        }
    }

    fun renderMonogramFallback(
        label: String,
        snapshot: ThemeSnapshot,
        size: Int = ICON_SIZE
    ): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val maskPath = IconShapeMask.buildAndroidPath(
            shape = snapshot.iconShape,
            width = size.toFloat(),
            height = size.toFloat(),
            exponent = snapshot.squircleExponent
        )
        val layer = canvas.saveLayer(0f, 0f, size.toFloat(), size.toFloat(), null)
        canvas.clipPath(maskPath)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, size.toFloat(),
                intArrayOf(Color.rgb(28, 30, 36), Color.rgb(16, 17, 22), Color.rgb(10, 11, 14)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        val ch = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = size * 0.44f
            isFakeBoldText = true
        }
        val fm = textPaint.fontMetrics
        val baseline = size / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(ch, size / 2f, baseline, textPaint)
        drawGlossAndRim(canvas, maskPath, size, 0.25f, 0.70f, 0.35f)
        canvas.restoreToCount(layer)
        return out
    }

    private fun drawWithSaturation(canvas: Canvas, bmp: Bitmap, size: Int, saturation: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) })
        }
        canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 0, size, size), paint)
    }

    private fun drawBitmapCenterCrop(canvas: Canvas, bmp: Bitmap, size: Int, saturation: Float) {
        val w = bmp.width.coerceAtLeast(1)
        val h = bmp.height.coerceAtLeast(1)
        val src = if (w == h) {
            android.graphics.Rect(0, 0, w, h)
        } else {
            val side = minOf(w, h)
            val left = (w - side) / 2
            val top = (h - side) / 2
            android.graphics.Rect(left, top, left + side, top + side)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) })
        }
        canvas.drawBitmap(bmp, src, android.graphics.Rect(0, 0, size, size), paint)
    }

    private fun drawGlyphWithPadding(
        canvas: Canvas,
        fg: Bitmap,
        size: Int,
        paddingDp: Float,
        saturation: Float,
        shadow: Boolean,
        luminanceBoost: Float = 1.0f
    ) {
        val pad = ((paddingDp / 64f) * size).toInt().coerceIn(0, size / 3)
        val dst = android.graphics.Rect(pad, pad, size - pad, size - pad)
        if (shadow) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(Color.argb(95, 0, 0, 0), PorterDuff.Mode.SRC_IN)
            }
            val shadowOffset = (size * 0.025f).toInt().coerceAtLeast(5)
            val shadowDst = android.graphics.Rect(pad, pad + shadowOffset, size - pad, size - pad + shadowOffset)
            canvas.drawBitmap(fg, null, shadowDst, shadowPaint)
        }
        val cm = ColorMatrix().apply { setSaturation(saturation) }
        if (luminanceBoost != 1.0f) {
            val scaleCm = ColorMatrix().apply {
                setScale(luminanceBoost, luminanceBoost, luminanceBoost, 1f)
            }
            cm.postConcat(scaleCm)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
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
