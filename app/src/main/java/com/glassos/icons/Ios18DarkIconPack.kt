package com.glassos.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.ColorUtils
import com.glassos.glass.ThemeSnapshot
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Built-in flagship iOS 18 Dark Mode Icon Pack matching the matte obsidian squircle +
 * subtle top ambient color tint + vivid gradient foreground style.
 */
object Ios18DarkIconPack {

    private enum class PackKind {
        PHONE,
        MESSAGES,
        CAMERA,
        PHOTOS,
        CALENDAR,
        CLOCK,
        MAIL,
        NOTES,
        REMINDERS,
        SETTINGS,
        MAPS,
        BROWSER,
        MUSIC,
        PODCASTS,
        STORE,
        VIDEO_CALL,
        TV_STREAM,
        WALLET,
        HEALTH,
        WEATHER,
        CALCULATOR,
        FILES
    }

    fun renderIfMatched(
        packageName: String,
        label: String,
        snapshot: ThemeSnapshot,
        size: Int
    ): Bitmap? {
        val kind = matchKind(packageName, label) ?: return null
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

        val ambientHex = when (kind) {
            PackKind.PHONE, PackKind.MESSAGES, PackKind.VIDEO_CALL -> 0xFF1ED760.toInt()
            PackKind.MAIL, PackKind.BROWSER, PackKind.STORE, PackKind.FILES, PackKind.WEATHER -> 0xFF0A84FF.toInt()
            PackKind.MUSIC, PackKind.HEALTH -> 0xFFFF2D55.toInt()
            PackKind.PODCASTS -> 0xFFBF5AF2.toInt()
            PackKind.NOTES -> 0xFFFFCC00.toInt()
            PackKind.MAPS -> 0xFF32D74B.toInt()
            else -> 0xFF8E8E93.toInt()
        }

        drawMatteObsidianTile(canvas, size, ambientHex)

        val s = size.toFloat()
        when (kind) {
            PackKind.PHONE -> drawPhone(canvas, s)
            PackKind.MESSAGES -> drawMessages(canvas, s)
            PackKind.CAMERA -> drawCamera(canvas, s)
            PackKind.PHOTOS -> drawPhotos(canvas, s)
            PackKind.CALENDAR -> drawCalendar(canvas, s)
            PackKind.CLOCK -> drawClock(canvas, s)
            PackKind.MAIL -> drawMail(canvas, s)
            PackKind.NOTES -> drawNotes(canvas, s)
            PackKind.REMINDERS -> drawReminders(canvas, s)
            PackKind.SETTINGS -> drawSettings(canvas, s)
            PackKind.MAPS -> drawMaps(canvas, s)
            PackKind.BROWSER -> drawBrowser(canvas, s)
            PackKind.MUSIC -> drawMusic(canvas, s)
            PackKind.PODCASTS -> drawPodcasts(canvas, s)
            PackKind.STORE -> drawStore(canvas, s)
            PackKind.VIDEO_CALL -> drawVideoCall(canvas, s)
            PackKind.TV_STREAM -> drawTvStream(canvas, s)
            PackKind.WALLET -> drawWallet(canvas, s)
            PackKind.HEALTH -> drawHealth(canvas, s)
            PackKind.WEATHER -> drawWeather(canvas, s)
            PackKind.CALCULATOR -> drawCalculator(canvas, s)
            PackKind.FILES -> drawFiles(canvas, s)
        }

        // Delicate dark-glass specular rim
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (size * 0.014f).coerceAtLeast(2.5f)
            shader = LinearGradient(
                0f, 0f, s, s,
                Color.argb(120, 255, 255, 255),
                Color.argb(26, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(maskPath, rimPaint)
        canvas.restoreToCount(layer)
        return out
    }

    private fun drawMatteObsidianTile(canvas: Canvas, size: Int, ambientTint: Int) {
        val s = size.toFloat()
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, s,
                intArrayOf(Color.rgb(24, 25, 30), Color.rgb(15, 16, 20), Color.rgb(10, 11, 14)),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, s, s, basePaint)

        // Subtle iOS 18 Dark top ambient color wash (matches reference JPG)
        val topGlow = ColorUtils.setAlphaComponent(ambientTint, 46)
        val midGlow = ColorUtils.setAlphaComponent(ambientTint, 12)
        val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = RadialGradient(
                s * 0.5f, s * 0.25f, s * 0.85f,
                intArrayOf(topGlow, midGlow, Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, s, s, tintPaint)
    }

    private fun drawPhone(canvas: Canvas, s: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.2f, s * 0.2f, s * 0.8f, s * 0.8f, Color.rgb(66, 240, 108), Color.rgb(22, 184, 62), Shader.TileMode.CLAMP)
        }
        val p = Path().apply {
            moveTo(s * 0.28f, s * 0.23f)
            cubicTo(s * 0.22f, s * 0.26f, s * 0.21f, s * 0.35f, s * 0.25f, s * 0.45f)
            cubicTo(s * 0.32f, s * 0.61f, s * 0.42f, s * 0.71f, s * 0.57f, s * 0.77f)
            cubicTo(s * 0.67f, s * 0.80f, s * 0.75f, s * 0.77f, s * 0.78f, s * 0.71f)
            cubicTo(s * 0.79f, s * 0.67f, s * 0.75f, s * 0.62f, s * 0.69f, s * 0.59f)
            cubicTo(s * 0.64f, s * 0.57f, s * 0.61f, s * 0.59f, s * 0.58f, s * 0.62f)
            cubicTo(s * 0.54f, s * 0.61f, s * 0.42f, s * 0.49f, s * 0.40f, s * 0.44f)
            cubicTo(s * 0.43f, s * 0.41f, s * 0.45f, s * 0.38f, s * 0.43f, s * 0.33f)
            cubicTo(s * 0.40f, s * 0.27f, s * 0.34f, s * 0.21f, s * 0.28f, s * 0.23f)
            close()
        }
        canvas.drawPath(p, paint)
    }

    private fun drawMessages(canvas: Canvas, s: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.2f, s * 0.2f, s * 0.8f, s * 0.8f, Color.rgb(66, 240, 108), Color.rgb(22, 184, 62), Shader.TileMode.CLAMP)
        }
        canvas.drawOval(RectF(s * 0.18f, s * 0.23f, s * 0.82f, s * 0.73f), paint)
        val tail = Path().apply {
            moveTo(s * 0.36f, s * 0.67f)
            lineTo(s * 0.24f, s * 0.79f)
            lineTo(s * 0.47f, s * 0.71f)
            close()
        }
        canvas.drawPath(tail, paint)
    }

    private fun drawCamera(canvas: Canvas, s: Float) {
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.25f, 0f, s * 0.78f, Color.rgb(218, 222, 230), Color.rgb(122, 127, 138), Shader.TileMode.CLAMP)
        }
        val body = Path().apply {
            moveTo(s * 0.36f, s * 0.30f)
            lineTo(s * 0.42f, s * 0.24f)
            lineTo(s * 0.58f, s * 0.24f)
            lineTo(s * 0.64f, s * 0.30f)
            lineTo(s * 0.78f, s * 0.30f)
            quadTo(s * 0.84f, s * 0.30f, s * 0.84f, s * 0.37f)
            lineTo(s * 0.84f, s * 0.69f)
            quadTo(s * 0.84f, s * 0.76f, s * 0.77f, s * 0.76f)
            lineTo(s * 0.23f, s * 0.76f)
            quadTo(s * 0.16f, s * 0.76f, s * 0.16f, s * 0.69f)
            lineTo(s * 0.16f, s * 0.37f)
            quadTo(s * 0.16f, s * 0.30f, s * 0.23f, s * 0.30f)
            close()
        }
        canvas.drawPath(body, bodyPaint)
        val darkLens = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 24, 30) }
        canvas.drawCircle(s * 0.50f, s * 0.54f, s * 0.16f, darkLens)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(185, 190, 200)
            style = Paint.Style.STROKE
            strokeWidth = s * 0.032f
        }
        canvas.drawCircle(s * 0.50f, s * 0.54f, s * 0.115f, ring)
        val flash = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 214, 10) }
        canvas.drawCircle(s * 0.73f, s * 0.38f, s * 0.032f, flash)
    }

    private fun drawPhotos(canvas: Canvas, s: Float) {
        val petalColors = intArrayOf(
            Color.rgb(255, 149, 0),
            Color.rgb(255, 214, 10),
            Color.rgb(138, 224, 52),
            Color.rgb(48, 209, 88),
            Color.rgb(50, 173, 230),
            Color.rgb(94, 92, 230),
            Color.rgb(191, 90, 242),
            Color.rgb(255, 55, 95)
        )
        val cx = s * 0.5f
        val cy = s * 0.5f
        val dist = s * 0.195f
        val rw = s * 0.125f
        val rh = s * 0.175f
        petalColors.forEachIndexed { idx, col ->
            canvas.save()
            canvas.rotate(idx * 45f, cx, cy)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorUtils.setAlphaComponent(col, 228)
            }
            canvas.drawRoundRect(RectF(cx - rw, cy - dist - rh, cx + rw, cy - dist + rh * 0.55f), rw, rw, p)
            canvas.restore()
        }
    }

    private fun drawCalendar(canvas: Canvas, s: Float) {
        val cal = Calendar.getInstance()
        val dow = SimpleDateFormat("EEE", Locale.US).format(cal.time).uppercase()
        val day = cal.get(Calendar.DAY_OF_MONTH).toString()

        val dowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 69, 58)
            textAlign = Paint.Align.CENTER
            textSize = s * 0.155f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(dow, s * 0.5f, s * 0.31f, dowPaint)

        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(235, 238, 244)
            textAlign = Paint.Align.CENTER
            textSize = s * 0.44f
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        canvas.drawText(day, s * 0.5f, s * 0.78f, dayPaint)
    }

    private fun drawClock(canvas: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        val r = s * 0.37f
        val face = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(44, 46, 52) }
        canvas.drawCircle(cx, cy, r, face)

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = s * 0.085f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        for (i in 1..12) {
            val rad = Math.toRadians((i * 30.0) - 90.0)
            val tx = cx + (r * 0.74f * cos(rad)).toFloat()
            val ty = cy + (r * 0.74f * sin(rad)).toFloat() + s * 0.03f
            canvas.drawText(i.toString(), tx, ty, numPaint)
        }
        val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = s * 0.028f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cy, cx - r * 0.45f, cy - r * 0.2f, handPaint)
        handPaint.strokeWidth = s * 0.022f
        canvas.drawLine(cx, cy, cx + r * 0.1f, cy - r * 0.65f, handPaint)
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 159, 10)
            strokeWidth = s * 0.014f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cy, cx - r * 0.35f, cy + r * 0.6f, secPaint)
        canvas.drawCircle(cx, cy, s * 0.024f, secPaint)
    }

    private fun drawMail(canvas: Canvas, s: Float) {
        val envPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.15f, s * 0.28f, s * 0.85f, s * 0.74f, Color.rgb(88, 196, 255), Color.rgb(0, 122, 255), Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(s * 0.16f, s * 0.29f, s * 0.84f, s * 0.72f), s * 0.07f, s * 0.07f, envPaint)
        val fold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 16, 24)
            style = Paint.Style.STROKE
            strokeWidth = s * 0.026f
            strokeJoin = Paint.Join.ROUND
        }
        val fp = Path().apply {
            moveTo(s * 0.18f, s * 0.32f)
            lineTo(s * 0.50f, s * 0.56f)
            lineTo(s * 0.82f, s * 0.32f)
        }
        canvas.drawPath(fp, fold)
    }

    private fun drawNotes(canvas: Canvas, s: Float) {
        val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, s * 0.27f, Color.rgb(255, 204, 0), Color.rgb(214, 158, 0), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, s, s * 0.27f, topPaint)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(72, 74, 82)
            strokeWidth = s * 0.016f
        }
        for (y in listOf(0.45f, 0.64f, 0.83f)) {
            canvas.drawLine(0f, s * y, s, s * y, linePaint)
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(142, 144, 154) }
        var x = s * 0.08f
        while (x < s * 0.94f) {
            canvas.drawCircle(x, s * 0.33f, s * 0.012f, dotPaint)
            x += s * 0.07f
        }
    }

    private fun drawReminders(canvas: Canvas, s: Float) {
        val dots = listOf(Color.rgb(10, 132, 255), Color.rgb(255, 69, 58), Color.rgb(255, 159, 10))
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(78, 80, 88)
            strokeWidth = s * 0.028f
            strokeCap = Paint.Cap.ROUND
        }
        dots.forEachIndexed { idx, col ->
            val y = s * (0.28f + idx * 0.22f)
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col }
            canvas.drawCircle(s * 0.24f, y, s * 0.07f, dp)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(150, 152, 160)
                style = Paint.Style.STROKE
                strokeWidth = s * 0.016f
            }
            canvas.drawCircle(s * 0.24f, y, s * 0.082f, stroke)
            canvas.drawLine(s * 0.40f, y, s * 0.82f, y, linePaint)
        }
    }

    private fun drawSettings(canvas: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        val gearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.14f, 0f, s * 0.86f, Color.rgb(208, 212, 220), Color.rgb(102, 108, 120), Shader.TileMode.CLAMP)
            style = Paint.Style.STROKE
            strokeWidth = s * 0.07f
        }
        val teeth = 24
        val toothPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(175, 180, 190)
            strokeWidth = s * 0.032f
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until teeth) {
            val rad = Math.toRadians(i * (360.0 / teeth))
            canvas.drawLine(
                cx + (s * 0.30f * cos(rad)).toFloat(),
                cy + (s * 0.30f * sin(rad)).toFloat(),
                cx + (s * 0.37f * cos(rad)).toFloat(),
                cy + (s * 0.37f * sin(rad)).toFloat(),
                toothPaint
            )
        }
        canvas.drawCircle(cx, cy, s * 0.28f, gearPaint)
        gearPaint.strokeWidth = s * 0.045f
        canvas.drawCircle(cx, cy, s * 0.13f, gearPaint)
        for (i in 0 until 3) {
            val rad = Math.toRadians(i * 120.0 - 90.0)
            canvas.drawLine(
                cx + (s * 0.13f * cos(rad)).toFloat(),
                cy + (s * 0.13f * sin(rad)).toFloat(),
                cx + (s * 0.27f * cos(rad)).toFloat(),
                cy + (s * 0.27f * sin(rad)).toFloat(),
                toothPaint
            )
        }
    }

    private fun drawMaps(canvas: Canvas, s: Float) {
        val parkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(34, 118, 92) }
        canvas.drawRect(s * 0.36f, 0f, s, s * 0.72f, parkPaint)
        val roadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(58, 60, 70)
            strokeWidth = s * 0.10f
        }
        canvas.drawLine(0f, s * 0.62f, s, s * 0.38f, roadPaint)
        val blueRoute = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(10, 132, 255)
            strokeWidth = s * 0.12f
        }
        canvas.drawLine(s * 0.36f, 0f, s * 0.36f, s, blueRoute)
        val badge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(10, 132, 255) }
        canvas.drawCircle(s * 0.36f, s * 0.56f, s * 0.18f, badge)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(200, 210, 225)
            style = Paint.Style.STROKE
            strokeWidth = s * 0.025f
        }
        canvas.drawCircle(s * 0.36f, s * 0.56f, s * 0.18f, ring)
        val arrow = Path().apply {
            moveTo(s * 0.36f, s * 0.44f)
            lineTo(s * 0.45f, s * 0.65f)
            lineTo(s * 0.36f, s * 0.60f)
            lineTo(s * 0.27f, s * 0.65f)
            close()
        }
        canvas.drawPath(arrow, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    private fun drawBrowser(canvas: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        val r = s * 0.36f
        val dial = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, r, Color.rgb(24, 128, 255), Color.rgb(10, 48, 138), Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, r, dial)
        val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE.copyAlpha(185)
            strokeWidth = s * 0.010f
        }
        for (i in 0 until 36) {
            val rad = Math.toRadians(i * 10.0)
            val inner = if (i % 3 == 0) r * 0.78f else r * 0.85f
            canvas.drawLine(
                cx + (inner * cos(rad)).toFloat(), cy + (inner * sin(rad)).toFloat(),
                cx + (r * 0.94f * cos(rad)).toFloat(), cy + (r * 0.94f * sin(rad)).toFloat(),
                tick
            )
        }
        val redNeedle = Path().apply {
            moveTo(cx + r * 0.62f, cy - r * 0.62f)
            lineTo(cx + r * 0.10f, cy + r * 0.10f)
            lineTo(cx - r * 0.10f, cy - r * 0.10f)
            close()
        }
        canvas.drawPath(redNeedle, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 59, 48) })
        val whiteNeedle = Path().apply {
            moveTo(cx - r * 0.62f, cy + r * 0.62f)
            lineTo(cx + r * 0.10f, cy + r * 0.10f)
            lineTo(cx - r * 0.10f, cy - r * 0.10f)
            close()
        }
        canvas.drawPath(whiteNeedle, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    private fun drawMusic(canvas: Canvas, s: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.25f, s * 0.20f, s * 0.75f, s * 0.80f, Color.rgb(255, 92, 120), Color.rgb(230, 26, 68), Shader.TileMode.CLAMP)
        }
        canvas.drawOval(RectF(s * 0.22f, s * 0.62f, s * 0.43f, s * 0.78f), paint)
        canvas.drawOval(RectF(s * 0.56f, s * 0.56f, s * 0.77f, s * 0.72f), paint)
        val stem = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = paint.shader
            strokeWidth = s * 0.068f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(s * 0.40f, s * 0.68f, s * 0.40f, s * 0.28f, stem)
        canvas.drawLine(s * 0.74f, s * 0.62f, s * 0.74f, s * 0.22f, stem)
        val bar = Path().apply {
            moveTo(s * 0.37f, s * 0.27f)
            lineTo(s * 0.77f, s * 0.20f)
            lineTo(s * 0.77f, s * 0.31f)
            lineTo(s * 0.37f, s * 0.38f)
            close()
        }
        canvas.drawPath(bar, paint)
    }

    private fun drawPodcasts(canvas: Canvas, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.16f, 0f, s * 0.84f, Color.rgb(210, 110, 255), Color.rgb(138, 43, 226), Shader.TileMode.CLAMP)
            style = Paint.Style.STROKE
            strokeWidth = s * 0.045f
            strokeCap = Paint.Cap.ROUND
        }
        val cx = s * 0.5f
        val cy = s * 0.44f
        canvas.drawArc(RectF(cx - s * 0.29f, cy - s * 0.29f, cx + s * 0.29f, cy + s * 0.29f), 140f, 260f, false, p)
        canvas.drawArc(RectF(cx - s * 0.18f, cy - s * 0.18f, cx + s * 0.18f, cy + s * 0.18f), 145f, 250f, false, p)
        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = p.shader }
        canvas.drawCircle(cx, cy, s * 0.075f, fillP)
        canvas.drawRoundRect(RectF(cx - s * 0.055f, s * 0.52f, cx + s * 0.055f, s * 0.80f), s * 0.05f, s * 0.05f, fillP)
    }

    private fun drawStore(canvas: Canvas, s: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.2f, s * 0.2f, s * 0.8f, s * 0.8f, Color.rgb(64, 200, 255), Color.rgb(0, 110, 255), Shader.TileMode.CLAMP)
            style = Paint.Style.STROKE
            strokeWidth = s * 0.075f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(s * 0.53f, s * 0.23f, s * 0.27f, s * 0.72f, paint)
        canvas.drawLine(s * 0.47f, s * 0.23f, s * 0.73f, s * 0.72f, paint)
        canvas.drawLine(s * 0.22f, s * 0.61f, s * 0.78f, s * 0.61f, paint)
    }

    private fun drawVideoCall(canvas: Canvas, s: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.25f, 0f, s * 0.75f, Color.rgb(66, 240, 108), Color.rgb(22, 184, 62), Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(s * 0.16f, s * 0.30f, s * 0.64f, s * 0.70f), s * 0.09f, s * 0.09f, paint)
        val lens = Path().apply {
            moveTo(s * 0.66f, s * 0.44f)
            lineTo(s * 0.84f, s * 0.32f)
            lineTo(s * 0.84f, s * 0.68f)
            lineTo(s * 0.66f, s * 0.56f)
            close()
        }
        canvas.drawPath(lens, paint)
    }

    private fun drawTvStream(canvas: Canvas, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.28f, 0f, s * 0.72f, Color.rgb(245, 245, 250), Color.rgb(160, 165, 175), Shader.TileMode.CLAMP)
        }
        val play = Path().apply {
            moveTo(s * 0.32f, s * 0.30f)
            lineTo(s * 0.74f, s * 0.50f)
            lineTo(s * 0.32f, s * 0.70f)
            close()
        }
        canvas.drawPath(play, p)
    }

    private fun drawWallet(canvas: Canvas, s: Float) {
        val cardColors = intArrayOf(Color.rgb(10, 132, 255), Color.rgb(255, 196, 0), Color.rgb(48, 209, 88), Color.rgb(255, 69, 58))
        cardColors.forEachIndexed { i, col ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col }
            val top = s * (0.24f + i * 0.06f)
            canvas.drawRoundRect(RectF(s * 0.20f, top, s * 0.80f, top + s * 0.22f), s * 0.04f, s * 0.04f, p)
        }
        val pocket = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.46f, 0f, s * 0.78f, Color.rgb(198, 202, 210), Color.rgb(138, 142, 152), Shader.TileMode.CLAMP)
        }
        val path = Path().apply {
            moveTo(s * 0.18f, s * 0.46f)
            lineTo(s * 0.38f, s * 0.46f)
            quadTo(s * 0.50f, s * 0.55f, s * 0.62f, s * 0.46f)
            lineTo(s * 0.82f, s * 0.46f)
            lineTo(s * 0.82f, s * 0.74f)
            quadTo(s * 0.82f, s * 0.78f, s * 0.76f, s * 0.78f)
            lineTo(s * 0.24f, s * 0.78f)
            quadTo(s * 0.18f, s * 0.78f, s * 0.18f, s * 0.74f)
            close()
        }
        canvas.drawPath(path, pocket)
    }

    private fun drawHealth(canvas: Canvas, s: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.35f, s * 0.22f, s * 0.75f, s * 0.66f, Color.rgb(255, 85, 130), Color.rgb(230, 20, 66), Shader.TileMode.CLAMP)
        }
        val cx = s * 0.58f
        val cy = s * 0.39f
        val r = s * 0.11f
        canvas.drawCircle(cx - r * 0.78f, cy, r, paint)
        canvas.drawCircle(cx + r * 0.78f, cy, r, paint)
        val tri = Path().apply {
            moveTo(cx - r * 1.66f, cy + r * 0.35f)
            lineTo(cx, cy + r * 2.15f)
            lineTo(cx + r * 1.66f, cy + r * 0.35f)
            close()
        }
        canvas.drawPath(tri, paint)
    }

    private fun drawWeather(canvas: Canvas, s: Float) {
        val sun = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.2f, 0f, s * 0.55f, Color.rgb(255, 224, 66), Color.rgb(255, 159, 10), Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(s * 0.60f, s * 0.38f, s * 0.16f, sun)
        val cloud = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.42f, 0f, s * 0.74f, Color.WHITE, Color.rgb(200, 212, 232), Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(s * 0.36f, s * 0.58f, s * 0.14f, cloud)
        canvas.drawCircle(s * 0.54f, s * 0.54f, s * 0.17f, cloud)
        canvas.drawRoundRect(RectF(s * 0.22f, s * 0.54f, s * 0.72f, s * 0.72f), s * 0.09f, s * 0.09f, cloud)
    }

    private fun drawCalculator(canvas: Canvas, s: Float) {
        val btn = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(58, 60, 68) }
        val orange = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 159, 10) }
        canvas.drawCircle(s * 0.34f, s * 0.34f, s * 0.11f, btn)
        canvas.drawCircle(s * 0.66f, s * 0.34f, s * 0.11f, btn)
        canvas.drawCircle(s * 0.34f, s * 0.66f, s * 0.11f, btn)
        canvas.drawCircle(s * 0.66f, s * 0.66f, s * 0.11f, orange)
    }

    private fun drawFiles(canvas: Canvas, s: Float) {
        val folder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.24f, 0f, s * 0.76f, Color.rgb(72, 188, 255), Color.rgb(0, 122, 255), Shader.TileMode.CLAMP)
        }
        val path = Path().apply {
            moveTo(s * 0.16f, s * 0.30f)
            lineTo(s * 0.40f, s * 0.30f)
            lineTo(s * 0.48f, s * 0.36f)
            lineTo(s * 0.84f, s * 0.36f)
            lineTo(s * 0.84f, s * 0.74f)
            lineTo(s * 0.16f, s * 0.74f)
            close()
        }
        canvas.drawPath(path, folder)
    }

    private fun matchKind(packageName: String, label: String): PackKind? {
        val key = "${packageName.lowercase(Locale.US)} ${label.lowercase(Locale.US)}"
        return when {
            key.contains("dialer") || key.contains("telecom") || key.endsWith(" phone") || label.equals("Phone", true) -> PackKind.PHONE
            key.contains("messaging") || key.contains("mms") || label.equals("Messages", true) || key.contains("whatsapp") || key.contains("telegram") -> PackKind.MESSAGES
            key.contains("camera") -> PackKind.CAMERA
            key.contains("gallery") || key.contains("photos") -> PackKind.PHOTOS
            key.contains("calendar") -> PackKind.CALENDAR
            key.contains("deskclock") || label.equals("Clock", true) -> PackKind.CLOCK
            key.contains("gm") || key.contains("mail") || key.contains("outlook") -> PackKind.MAIL
            key.contains("notes") || key.contains("keep") -> PackKind.NOTES
            key.contains("reminder") || key.contains("tasks") -> PackKind.REMINDERS
            key.contains("settings") -> PackKind.SETTINGS
            key.contains("maps") -> PackKind.MAPS
            key.contains("chrome") || key.contains("browser") || key.contains("safari") || key.contains("firefox") -> PackKind.BROWSER
            key.contains("music") || key.contains("spotify") || key.contains("phonograph") -> PackKind.MUSIC
            key.contains("podcast") -> PackKind.PODCASTS
            key.contains("vending") || key.contains("play store") || key.contains("app store") -> PackKind.STORE
            key.contains("meet") || key.contains("duo") || key.contains("facetime") || key.contains("zoom") -> PackKind.VIDEO_CALL
            key.contains("youtube") || key.contains("netflix") || label.equals("TV", true) -> PackKind.TV_STREAM
            key.contains("wallet") || key.contains("gpay") || key.contains("pay") -> PackKind.WALLET
            key.contains("health") || key.contains("fitness") -> PackKind.HEALTH
            key.contains("weather") -> PackKind.WEATHER
            key.contains("calculator") -> PackKind.CALCULATOR
            key.contains("documentsui") || key.contains("files") || key.contains("drive") -> PackKind.FILES
            else -> null
        }
    }

    private fun Int.copyAlpha(alpha: Int): Int = ColorUtils.setAlphaComponent(this, alpha.coerceIn(0, 255))
}
