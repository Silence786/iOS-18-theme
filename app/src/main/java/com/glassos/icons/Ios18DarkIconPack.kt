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

    internal enum class PackKind {
        PHONE,
        MESSAGES,
        WHATSAPP,
        TELEGRAM,
        MESSENGER,
        INSTAGRAM,
        FACEBOOK,
        SNAPCHAT,
        TWITTER_X,
        TIKTOK,
        DISCORD,
        CAMERA,
        PHOTOS,
        GOOGLE_PHOTOS,
        CALENDAR,
        CLOCK,
        MAIL,
        GMAIL,
        OUTLOOK,
        NOTES,
        REMINDERS,
        SETTINGS,
        MAPS,
        BROWSER,
        CHROME,
        MUSIC,
        SPOTIFY,
        PODCASTS,
        STORE,
        PLAY_STORE,
        VIDEO_CALL,
        GOOGLE_MEET,
        ZOOM,
        TV_STREAM,
        YOUTUBE,
        NETFLIX,
        WALLET,
        HEALTH,
        WEATHER,
        CALCULATOR,
        FILES,
        GOOGLE_DRIVE
    }

    /**
     * Pure-Kotlin resolver exposed for JVM unit testing so app-to-icon mapping collisions
     * can be verified without Android runtime dependencies.
     */
    internal fun resolveIconKindName(packageName: String, label: String = ""): String? =
        matchKind(packageName, label)?.name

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
            PackKind.WHATSAPP -> 0xFF25D366.toInt()
            PackKind.SPOTIFY -> 0xFF1DB954.toInt()
            PackKind.GOOGLE_MEET -> 0xFF00AC47.toInt()
            PackKind.TELEGRAM -> 0xFF2AABEE.toInt()
            PackKind.FACEBOOK -> 0xFF1877F2.toInt()
            PackKind.ZOOM -> 0xFF2D8CFF.toInt()
            PackKind.OUTLOOK -> 0xFF0078D4.toInt()
            PackKind.MAIL, PackKind.BROWSER, PackKind.STORE, PackKind.FILES, PackKind.WEATHER,
            PackKind.CHROME, PackKind.PLAY_STORE, PackKind.GOOGLE_PHOTOS -> 0xFF0A84FF.toInt()
            PackKind.GOOGLE_DRIVE -> 0xFF2EC486.toInt()
            PackKind.MESSENGER -> 0xFFA033FF.toInt()
            PackKind.DISCORD -> 0xFF5865F2.toInt()
            PackKind.INSTAGRAM -> 0xFFE1306C.toInt()
            PackKind.YOUTUBE, PackKind.NETFLIX, PackKind.GMAIL -> 0xFFFF2D46.toInt()
            PackKind.TIKTOK -> 0xFFFE2C55.toInt()
            PackKind.MUSIC, PackKind.HEALTH -> 0xFFFF2D55.toInt()
            PackKind.PODCASTS -> 0xFFBF5AF2.toInt()
            PackKind.NOTES -> 0xFFFFCC00.toInt()
            PackKind.SNAPCHAT -> 0xFFFFEA00.toInt()
            PackKind.MAPS -> 0xFF32D74B.toInt()
            else -> 0xFF8E8E93.toInt()
        }

        drawMatteObsidianTile(canvas, size, ambientHex)

        val s = size.toFloat()
        when (kind) {
            PackKind.PHONE -> drawPhone(canvas, s)
            PackKind.MESSAGES -> drawMessages(canvas, s)
            PackKind.WHATSAPP -> drawWhatsApp(canvas, s)
            PackKind.TELEGRAM -> drawTelegram(canvas, s)
            PackKind.MESSENGER -> drawMessenger(canvas, s)
            PackKind.INSTAGRAM -> drawInstagram(canvas, s)
            PackKind.FACEBOOK -> drawFacebook(canvas, s)
            PackKind.SNAPCHAT -> drawSnapchat(canvas, s)
            PackKind.TWITTER_X -> drawTwitterX(canvas, s)
            PackKind.TIKTOK -> drawTikTok(canvas, s)
            PackKind.DISCORD -> drawDiscord(canvas, s)
            PackKind.CAMERA -> drawCamera(canvas, s)
            PackKind.PHOTOS -> drawPhotos(canvas, s)
            PackKind.GOOGLE_PHOTOS -> drawGooglePhotos(canvas, s)
            PackKind.CALENDAR -> drawCalendar(canvas, s)
            PackKind.CLOCK -> drawClock(canvas, s)
            PackKind.MAIL -> drawMail(canvas, s)
            PackKind.GMAIL -> drawGmail(canvas, s)
            PackKind.OUTLOOK -> drawOutlook(canvas, s)
            PackKind.NOTES -> drawNotes(canvas, s)
            PackKind.REMINDERS -> drawReminders(canvas, s)
            PackKind.SETTINGS -> drawSettings(canvas, s)
            PackKind.MAPS -> drawMaps(canvas, s)
            PackKind.BROWSER -> drawBrowser(canvas, s)
            PackKind.CHROME -> drawChrome(canvas, s)
            PackKind.MUSIC -> drawMusic(canvas, s)
            PackKind.SPOTIFY -> drawSpotify(canvas, s)
            PackKind.PODCASTS -> drawPodcasts(canvas, s)
            PackKind.STORE -> drawStore(canvas, s)
            PackKind.PLAY_STORE -> drawPlayStore(canvas, s)
            PackKind.VIDEO_CALL -> drawVideoCall(canvas, s)
            PackKind.GOOGLE_MEET -> drawGoogleMeet(canvas, s)
            PackKind.ZOOM -> drawZoom(canvas, s)
            PackKind.TV_STREAM -> drawTvStream(canvas, s)
            PackKind.YOUTUBE -> drawYouTube(canvas, s)
            PackKind.NETFLIX -> drawNetflix(canvas, s)
            PackKind.WALLET -> drawWallet(canvas, s)
            PackKind.HEALTH -> drawHealth(canvas, s)
            PackKind.WEATHER -> drawWeather(canvas, s)
            PackKind.CALCULATOR -> drawCalculator(canvas, s)
            PackKind.FILES -> drawFiles(canvas, s)
            PackKind.GOOGLE_DRIVE -> drawGoogleDrive(canvas, s)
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
        val topGlow = ColorUtils.setAlphaComponent(ambientTint, 48)
        val midGlow = ColorUtils.setAlphaComponent(ambientTint, 13)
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

    private fun drawWhatsApp(canvas: Canvas, s: Float) {
        // Outer glowing WhatsApp emerald ring + speech tail + crisp phone handset
        val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                s * 0.18f, s * 0.18f, s * 0.82f, s * 0.82f,
                Color.rgb(68, 244, 126),
                Color.rgb(22, 186, 82),
                Shader.TileMode.CLAMP
            )
        }
        // Filled green circle + tail, then dark matte interior with bright green handset (Dark iOS 18 WhatsApp style)
        val cx = s * 0.505f
        val cy = s * 0.485f
        val outerR = s * 0.315f
        canvas.drawCircle(cx, cy, outerR, greenPaint)
        val outerTail = Path().apply {
            moveTo(s * 0.27f, s * 0.65f)
            lineTo(s * 0.18f, s * 0.82f)
            lineTo(s * 0.38f, s * 0.75f)
            close()
        }
        canvas.drawPath(outerTail, greenPaint)

        // Matte obsidian inner hollow to create crisp WhatsApp ring outline
        val darkInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 17, 19)
        }
        canvas.drawCircle(cx, cy, s * 0.242f, darkInner)
        val innerTail = Path().apply {
            moveTo(s * 0.30f, s * 0.64f)
            lineTo(s * 0.235f, s * 0.755f)
            lineTo(s * 0.37f, s * 0.705f)
            close()
        }
        canvas.drawPath(innerTail, darkInner)

        // Iconic WhatsApp green handset inside the ring
        val handset = Path().apply {
            moveTo(s * 0.39f, s * 0.35f)
            cubicTo(s * 0.355f, s * 0.37f, s * 0.35f, s * 0.43f, s * 0.38f, s * 0.495f)
            cubicTo(s * 0.42f, s * 0.58f, s * 0.485f, s * 0.625f, s * 0.565f, s * 0.65f)
            cubicTo(s * 0.625f, s * 0.665f, s * 0.665f, s * 0.635f, s * 0.675f, s * 0.595f)
            cubicTo(s * 0.68f, s * 0.57f, s * 0.65f, s * 0.545f, s * 0.61f, s * 0.53f)
            cubicTo(s * 0.585f, s * 0.52f, s * 0.565f, s * 0.535f, s * 0.55f, s * 0.55f)
            cubicTo(s * 0.525f, s * 0.54f, s * 0.47f, s * 0.49f, s * 0.46f, s * 0.46f)
            cubicTo(s * 0.475f, s * 0.445f, s * 0.49f, s * 0.425f, s * 0.475f, s * 0.40f)
            cubicTo(s * 0.455f, s * 0.365f, s * 0.42f, s * 0.338f, s * 0.39f, s * 0.35f)
            close()
        }
        canvas.drawPath(handset, greenPaint)
    }

    private fun drawTelegram(canvas: Canvas, s: Float) {
        // Sky-blue iOS 18 paper plane with shaded wing fold
        val mainWingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                s * 0.16f, s * 0.20f, s * 0.84f, s * 0.80f,
                Color.rgb(72, 206, 255),
                Color.rgb(26, 146, 232),
                Shader.TileMode.CLAMP
            )
        }
        val mainPlane = Path().apply {
            moveTo(s * 0.83f, s * 0.22f)
            lineTo(s * 0.14f, s * 0.49f)
            lineTo(s * 0.39f, s * 0.57f)
            lineTo(s * 0.72f, s * 0.34f)
            lineTo(s * 0.46f, s * 0.61f)
            lineTo(s * 0.71f, s * 0.80f)
            close()
        }
        canvas.drawPath(mainPlane, mainWingPaint)

        // Shaded inner fold
        val foldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 102, 178)
        }
        val innerFold = Path().apply {
            moveTo(s * 0.39f, s * 0.57f)
            lineTo(s * 0.43f, s * 0.76f)
            lineTo(s * 0.54f, s * 0.66f)
            lineTo(s * 0.46f, s * 0.61f)
            close()
        }
        canvas.drawPath(innerFold, foldPaint)

        // Crisp dark crease along central spine
        val crease = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(10, 48, 92)
            strokeWidth = s * 0.016f
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
        val spine = Path().apply {
            moveTo(s * 0.39f, s * 0.57f)
            lineTo(s * 0.72f, s * 0.34f)
            lineTo(s * 0.46f, s * 0.61f)
        }
        canvas.drawPath(spine, crease)
    }

    private fun drawMessenger(canvas: Canvas, s: Float) {
        val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                s * 0.2f, s * 0.75f, s * 0.8f, s * 0.22f,
                intArrayOf(Color.rgb(0, 148, 255), Color.rgb(154, 54, 255), Color.rgb(255, 82, 128)),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawOval(RectF(s * 0.18f, s * 0.20f, s * 0.82f, s * 0.76f), bubblePaint)
        val tail = Path().apply {
            moveTo(s * 0.32f, s * 0.68f)
            lineTo(s * 0.26f, s * 0.82f)
            lineTo(s * 0.45f, s * 0.73f)
            close()
        }
        canvas.drawPath(tail, bubblePaint)

        val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 15, 20)
        }
        val bolt = Path().apply {
            moveTo(s * 0.32f, s * 0.54f)
            lineTo(s * 0.46f, s * 0.40f)
            lineTo(s * 0.54f, s * 0.48f)
            lineTo(s * 0.68f, s * 0.40f)
            lineTo(s * 0.54f, s * 0.55f)
            lineTo(s * 0.46f, s * 0.47f)
            close()
        }
        canvas.drawPath(bolt, boltPaint)
    }

    private fun drawInstagram(canvas: Canvas, s: Float) {
        val grad = LinearGradient(
            s * 0.20f, s * 0.82f, s * 0.82f, s * 0.18f,
            intArrayOf(
                Color.rgb(254, 218, 117),
                Color.rgb(250, 126, 30),
                Color.rgb(214, 41, 118),
                Color.rgb(150, 47, 191)
            ),
            floatArrayOf(0f, 0.32f, 0.68f, 1f),
            Shader.TileMode.CLAMP
        )
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = grad
            style = Paint.Style.STROKE
            strokeWidth = s * 0.068f
        }
        canvas.drawRoundRect(RectF(s * 0.20f, s * 0.20f, s * 0.80f, s * 0.80f), s * 0.17f, s * 0.17f, stroke)
        canvas.drawCircle(s * 0.50f, s * 0.50f, s * 0.145f, stroke)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = grad }
        canvas.drawCircle(s * 0.67f, s * 0.33f, s * 0.042f, dot)
    }

    private fun drawFacebook(canvas: Canvas, s: Float) {
        val bgCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, s * 0.18f, 0f, s * 0.82f,
                Color.rgb(58, 152, 255),
                Color.rgb(20, 102, 224),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(s * 0.50f, s * 0.50f, s * 0.32f, bgCircle)

        val fPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 15, 20)
            textAlign = Paint.Align.CENTER
            textSize = s * 0.58f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("f", s * 0.51f, s * 0.77f, fPaint)
    }

    private fun drawSnapchat(canvas: Canvas, s: Float) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.18f, 0f, s * 0.82f, Color.rgb(255, 252, 56), Color.rgb(255, 210, 0), Shader.TileMode.CLAMP)
            style = Paint.Style.FILL
        }
        val ghost = Path().apply {
            moveTo(s * 0.50f, s * 0.21f)
            cubicTo(s * 0.64f, s * 0.21f, s * 0.68f, s * 0.33f, s * 0.66f, s * 0.45f)
            lineTo(s * 0.74f, s * 0.49f)
            quadTo(s * 0.76f, s * 0.53f, s * 0.69f, s * 0.55f)
            cubicTo(s * 0.72f, s * 0.63f, s * 0.79f, s * 0.68f, s * 0.80f, s * 0.71f)
            quadTo(s * 0.74f, s * 0.76f, s * 0.65f, s * 0.74f)
            quadTo(s * 0.58f, s * 0.79f, s * 0.50f, s * 0.79f)
            quadTo(s * 0.42f, s * 0.79f, s * 0.35f, s * 0.74f)
            quadTo(s * 0.26f, s * 0.76f, s * 0.20f, s * 0.71f)
            cubicTo(s * 0.21f, s * 0.68f, s * 0.28f, s * 0.63f, s * 0.31f, s * 0.55f)
            quadTo(s * 0.24f, s * 0.53f, s * 0.26f, s * 0.49f)
            lineTo(s * 0.34f, s * 0.45f)
            cubicTo(s * 0.32f, s * 0.33f, s * 0.36f, s * 0.21f, s * 0.50f, s * 0.21f)
            close()
        }
        canvas.drawPath(ghost, stroke)
    }

    private fun drawTwitterX(canvas: Canvas, s: Float) {
        val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.22f, s * 0.22f, s * 0.78f, s * 0.78f, Color.rgb(245, 247, 250), Color.rgb(175, 182, 194), Shader.TileMode.CLAMP)
            style = Paint.Style.STROKE
            strokeWidth = s * 0.068f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(s * 0.26f, s * 0.25f, s * 0.74f, s * 0.75f, bar)
        val thin = Paint(bar).apply {
            strokeWidth = s * 0.048f
        }
        canvas.drawLine(s * 0.74f, s * 0.25f, s * 0.26f, s * 0.75f, thin)
    }

    private fun drawTikTok(canvas: Canvas, s: Float) {
        fun drawNote(dx: Float, dy: Float, color: Int) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.STROKE
                strokeWidth = s * 0.085f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(RectF(s * 0.25f + dx, s * 0.47f + dy, s * 0.55f + dx, s * 0.77f + dy), 30f, 260f, false, p)
            canvas.drawLine(s * 0.55f + dx, s * 0.62f + dy, s * 0.55f + dx, s * 0.23f + dy, p)
            canvas.drawArc(RectF(s * 0.55f + dx, s * 0.13f + dy, s * 0.85f + dx, s * 0.41f + dy), 90f, 90f, false, p)
        }
        drawNote(-s * 0.025f, -s * 0.02f, Color.rgb(37, 244, 238))
        drawNote(s * 0.025f, s * 0.02f, Color.rgb(254, 44, 85))
        drawNote(0f, 0f, Color.rgb(245, 247, 252))
    }

    private fun drawDiscord(canvas: Canvas, s: Float) {
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.26f, 0f, s * 0.76f, Color.rgb(120, 138, 255), Color.rgb(84, 98, 232), Shader.TileMode.CLAMP)
        }
        val body = Path().apply {
            moveTo(s * 0.28f, s * 0.31f)
            quadTo(s * 0.50f, s * 0.27f, s * 0.72f, s * 0.31f)
            cubicTo(s * 0.80f, s * 0.45f, s * 0.82f, s * 0.58f, s * 0.76f, s * 0.71f)
            quadTo(s * 0.66f, s * 0.74f, s * 0.60f, s * 0.68f)
            quadTo(s * 0.50f, s * 0.70f, s * 0.40f, s * 0.68f)
            quadTo(s * 0.34f, s * 0.74f, s * 0.24f, s * 0.71f)
            cubicTo(s * 0.18f, s * 0.58f, s * 0.20f, s * 0.45f, s * 0.28f, s * 0.31f)
            close()
        }
        canvas.drawPath(body, bodyPaint)
        val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(14, 15, 20) }
        canvas.drawCircle(s * 0.40f, s * 0.51f, s * 0.062f, eye)
        canvas.drawCircle(s * 0.60f, s * 0.51f, s * 0.062f, eye)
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

    private fun drawGooglePhotos(canvas: Canvas, s: Float) {
        val cx = s * 0.50f
        val cy = s * 0.50f
        val r = s * 0.175f
        // Top red blade
        canvas.drawArc(RectF(cx - r * 2f, cy - r * 2f, cx, cy), 180f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(234, 67, 53) })
        // Right yellow blade
        canvas.drawArc(RectF(cx, cy - r * 2f, cx + r * 2f, cy), 270f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(251, 188, 5) })
        // Bottom green blade
        canvas.drawArc(RectF(cx, cy, cx + r * 2f, cy + r * 2f), 0f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(52, 168, 83) })
        // Left blue blade
        canvas.drawArc(RectF(cx - r * 2f, cy, cx, cy + r * 2f), 90f, 180f, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(66, 133, 244) })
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

    private fun drawGmail(canvas: Canvas, s: Float) {
        val stroke = s * 0.115f
        fun segPaint(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        // Left Blue pillar
        canvas.drawLine(s * 0.24f, s * 0.68f, s * 0.24f, s * 0.34f, segPaint(Color.rgb(66, 133, 244)))
        // Right Green pillar
        canvas.drawLine(s * 0.76f, s * 0.68f, s * 0.76f, s * 0.34f, segPaint(Color.rgb(52, 168, 83)))
        // Left Red V-wing
        canvas.drawLine(s * 0.24f, s * 0.34f, s * 0.50f, s * 0.55f, segPaint(Color.rgb(234, 67, 53)))
        // Right Yellow V-wing
        canvas.drawLine(s * 0.76f, s * 0.34f, s * 0.50f, s * 0.55f, segPaint(Color.rgb(251, 188, 5)))
    }

    private fun drawOutlook(canvas: Canvas, s: Float) {
        val env = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.28f, s * 0.24f, s * 0.84f, s * 0.78f, Color.rgb(48, 178, 255), Color.rgb(0, 114, 212), Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(s * 0.30f, s * 0.28f, s * 0.84f, s * 0.74f), s * 0.08f, s * 0.08f, env)
        val badge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 92, 188) }
        canvas.drawRoundRect(RectF(s * 0.16f, s * 0.34f, s * 0.52f, s * 0.70f), s * 0.08f, s * 0.08f, badge)
        val oStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = s * 0.045f
        }
        canvas.drawCircle(s * 0.34f, s * 0.52f, s * 0.095f, oStroke)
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

    private fun drawChrome(canvas: Canvas, s: Float) {
        val cx = s * 0.50f
        val cy = s * 0.50f
        val rOuter = s * 0.25f
        val stroke = s * 0.155f
        val ringRect = RectF(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter)
        fun arcPaint(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c
            style = Paint.Style.STROKE
            strokeWidth = stroke
        }
        // Top Red arc
        canvas.drawArc(ringRect, 205f, 130f, false, arcPaint(Color.rgb(234, 67, 53)))
        // Right Yellow arc
        canvas.drawArc(ringRect, 335f, 120f, false, arcPaint(Color.rgb(251, 188, 5)))
        // Bottom-left Green arc
        canvas.drawArc(ringRect, 95f, 110f, false, arcPaint(Color.rgb(52, 168, 83)))
        // Dark separator ring + vibrant Blue center orb
        canvas.drawCircle(cx, cy, s * 0.158f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(14, 15, 20) })
        val orb = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, cy - s * 0.13f, cx, cy + s * 0.13f, Color.rgb(92, 168, 255), Color.rgb(26, 115, 232), Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, s * 0.125f, orb)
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

    private fun drawSpotify(canvas: Canvas, s: Float) {
        val green = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.18f, 0f, s * 0.82f, Color.rgb(44, 224, 108), Color.rgb(22, 166, 72), Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(s * 0.50f, s * 0.50f, s * 0.32f, green)
        val wave = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(12, 14, 18)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        canvas.save()
        canvas.rotate(-10f, s * 0.50f, s * 0.50f)
        wave.strokeWidth = s * 0.052f
        canvas.drawArc(RectF(s * 0.27f, s * 0.35f, s * 0.75f, s * 0.63f), 220f, 100f, false, wave)
        wave.strokeWidth = s * 0.044f
        canvas.drawArc(RectF(s * 0.31f, s * 0.45f, s * 0.70f, s * 0.69f), 222f, 96f, false, wave)
        wave.strokeWidth = s * 0.036f
        canvas.drawArc(RectF(s * 0.35f, s * 0.54f, s * 0.65f, s * 0.74f), 224f, 92f, false, wave)
        canvas.restore()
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

    private fun drawPlayStore(canvas: Canvas, s: Float) {
        val left = s * 0.26f
        val right = s * 0.78f
        val top = s * 0.20f
        val bottom = s * 0.80f
        val midY = s * 0.50f
        val midX = s * 0.55f

        val cyan = Path().apply {
            moveTo(left, top)
            lineTo(midX, midY)
            lineTo(left, bottom)
            close()
        }
        canvas.drawPath(cyan, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0, 196, 255) })

        val green = Path().apply {
            moveTo(left, top)
            lineTo(s * 0.65f, s * 0.40f)
            lineTo(midX, midY)
            close()
        }
        canvas.drawPath(green, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(52, 168, 83) })

        val red = Path().apply {
            moveTo(left, bottom)
            lineTo(s * 0.65f, s * 0.60f)
            lineTo(midX, midY)
            close()
        }
        canvas.drawPath(red, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(234, 67, 53) })

        val yellow = Path().apply {
            moveTo(s * 0.65f, s * 0.40f)
            lineTo(right, midY)
            lineTo(s * 0.65f, s * 0.60f)
            lineTo(midX, midY)
            close()
        }
        canvas.drawPath(yellow, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(251, 188, 5) })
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

    private fun drawGoogleMeet(canvas: Canvas, s: Float) {
        canvas.drawRoundRect(RectF(s * 0.18f, s * 0.30f, s * 0.44f, s * 0.54f), s * 0.06f, s * 0.06f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(251, 188, 5) })
        canvas.drawRoundRect(RectF(s * 0.18f, s * 0.48f, s * 0.44f, s * 0.70f), s * 0.06f, s * 0.06f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(66, 133, 244) })
        canvas.drawRoundRect(RectF(s * 0.36f, s * 0.30f, s * 0.65f, s * 0.70f), s * 0.07f, s * 0.07f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(52, 168, 83) })
        val lens = Path().apply {
            moveTo(s * 0.65f, s * 0.43f)
            lineTo(s * 0.83f, s * 0.31f)
            lineTo(s * 0.83f, s * 0.69f)
            lineTo(s * 0.65f, s * 0.57f)
            close()
        }
        canvas.drawPath(lens, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0, 131, 45) })
    }

    private fun drawZoom(canvas: Canvas, s: Float) {
        val blue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.18f, 0f, s * 0.82f, Color.rgb(66, 165, 255), Color.rgb(20, 108, 232), Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(s * 0.50f, s * 0.50f, s * 0.32f, blue)
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(RectF(s * 0.28f, s * 0.39f, s * 0.56f, s * 0.61f), s * 0.06f, s * 0.06f, white)
        val cone = Path().apply {
            moveTo(s * 0.58f, s * 0.45f)
            lineTo(s * 0.72f, s * 0.38f)
            lineTo(s * 0.72f, s * 0.62f)
            lineTo(s * 0.58f, s * 0.55f)
            close()
        }
        canvas.drawPath(cone, white)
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

    private fun drawYouTube(canvas: Canvas, s: Float) {
        val badge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, s * 0.24f, 0f, s * 0.76f, Color.rgb(255, 34, 62), Color.rgb(204, 0, 22), Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(s * 0.16f, s * 0.26f, s * 0.84f, s * 0.74f), s * 0.14f, s * 0.14f, badge)
        val tri = Path().apply {
            moveTo(s * 0.42f, s * 0.38f)
            lineTo(s * 0.64f, s * 0.50f)
            lineTo(s * 0.42f, s * 0.62f)
            close()
        }
        canvas.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    private fun drawNetflix(canvas: Canvas, s: Float) {
        val darkRed = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(178, 7, 16) }
        val leftBar = RectF(s * 0.28f, s * 0.20f, s * 0.41f, s * 0.80f)
        val rightBar = RectF(s * 0.59f, s * 0.20f, s * 0.72f, s * 0.80f)
        canvas.drawRect(leftBar, darkRed)
        canvas.drawRect(rightBar, darkRed)

        val brightRed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.28f, s * 0.20f, s * 0.72f, s * 0.80f, Color.rgb(255, 36, 48), Color.rgb(218, 9, 20), Shader.TileMode.CLAMP)
        }
        val diag = Path().apply {
            moveTo(s * 0.28f, s * 0.20f)
            lineTo(s * 0.41f, s * 0.20f)
            lineTo(s * 0.72f, s * 0.80f)
            lineTo(s * 0.59f, s * 0.80f)
            close()
        }
        canvas.drawPath(diag, brightRed)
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

    private fun drawGoogleDrive(canvas: Canvas, s: Float) {
        // Classic 3-ribbon Google Drive triangle on dark obsidian tile
        val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.18f, s * 0.20f, s * 0.48f, s * 0.76f, Color.rgb(42, 198, 118), Color.rgb(15, 157, 88), Shader.TileMode.CLAMP)
        }
        val greenRibbon = Path().apply {
            moveTo(s * 0.41f, s * 0.22f)
            lineTo(s * 0.52f, s * 0.40f)
            lineTo(s * 0.31f, s * 0.76f)
            lineTo(s * 0.19f, s * 0.59f)
            close()
        }
        canvas.drawPath(greenRibbon, greenPaint)

        val yellowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.41f, s * 0.22f, s * 0.82f, s * 0.59f, Color.rgb(255, 206, 46), Color.rgb(244, 168, 0), Shader.TileMode.CLAMP)
        }
        val yellowRibbon = Path().apply {
            moveTo(s * 0.41f, s * 0.22f)
            lineTo(s * 0.59f, s * 0.22f)
            lineTo(s * 0.81f, s * 0.59f)
            lineTo(s * 0.62f, s * 0.59f)
            close()
        }
        canvas.drawPath(yellowRibbon, yellowPaint)

        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(s * 0.31f, s * 0.59f, s * 0.81f, s * 0.76f, Color.rgb(78, 156, 255), Color.rgb(28, 112, 236), Shader.TileMode.CLAMP)
        }
        val blueRibbon = Path().apply {
            moveTo(s * 0.39f, s * 0.59f)
            lineTo(s * 0.81f, s * 0.59f)
            lineTo(s * 0.71f, s * 0.76f)
            lineTo(s * 0.31f, s * 0.76f)
            close()
        }
        canvas.drawPath(blueRibbon, bluePaint)

        // Subtle dark fold separation lines so ribbons stay razor-sharp
        val crease = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 15, 20)
            strokeWidth = s * 0.018f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(s * 0.41f, s * 0.22f, s * 0.52f, s * 0.40f, crease)
        canvas.drawLine(s * 0.39f, s * 0.59f, s * 0.62f, s * 0.59f, crease)
        canvas.drawLine(s * 0.39f, s * 0.59f, s * 0.31f, s * 0.76f, crease)
    }

    private val tokenSplitRegex = Regex("[._\\-\\s]+")

    private fun matchKind(packageName: String, label: String): PackKind? {
        val pkg = packageName.lowercase(Locale.US).trim()
        val lbl = label.lowercase(Locale.US).trim()
        val tokens = (pkg.split(tokenSplitRegex) + lbl.split(tokenSplitRegex))
            .filter { it.isNotBlank() }
            .toSet()

        return when {
            // Distinct messaging & social apps checked first so they NEVER collide with SMS Messages
            pkg.startsWith("com.whatsapp") || "whatsapp" in tokens -> PackKind.WHATSAPP
            pkg.contains("telegram") || "telegram" in tokens || pkg == "org.thunderdog.challegram" -> PackKind.TELEGRAM
            pkg.startsWith("com.facebook.orca") || pkg.startsWith("com.facebook.mlite") || lbl == "messenger" -> PackKind.MESSENGER
            pkg.startsWith("com.instagram") || "instagram" in tokens -> PackKind.INSTAGRAM
            pkg.startsWith("com.facebook.katana") || pkg.startsWith("com.facebook.lite") || "facebook" in tokens -> PackKind.FACEBOOK
            pkg.startsWith("com.snapchat") || "snapchat" in tokens -> PackKind.SNAPCHAT
            pkg.startsWith("com.twitter") || "twitter" in tokens || lbl == "x" -> PackKind.TWITTER_X
            pkg.contains("musically") || pkg.startsWith("com.ss.android.ugc.trill") || "tiktok" in tokens -> PackKind.TIKTOK
            pkg.startsWith("com.discord") || "discord" in tokens -> PackKind.DISCORD

            // Distinct cloud storage vs local Files manager (never collapse Google Drive into Files)
            pkg == "com.google.android.apps.docs" || "drive" in tokens || lbl == "drive" || lbl.contains("google drive") -> PackKind.GOOGLE_DRIVE
            pkg == "com.android.documentsui" || pkg == "com.google.android.documentsui" ||
                pkg == "com.google.android.apps.nbu.files" || pkg == "com.sec.android.app.myfiles" ||
                "files" in tokens || lbl == "file manager" || lbl == "my files" -> PackKind.FILES

            // Distinct email apps (never collapse Gmail or Outlook into generic Mail, and never match raw "gm" substring)
            pkg == "com.google.android.gm" || pkg.startsWith("com.google.android.gm.") || "gmail" in tokens -> PackKind.GMAIL
            pkg.contains("outlook") || "outlook" in tokens -> PackKind.OUTLOOK
            "mail" in tokens || "email" in tokens || lbl.contains("mail") -> PackKind.MAIL

            // Distinct browsers
            pkg.startsWith("com.android.chrome") || pkg.startsWith("com.chrome.") || "chrome" in tokens -> PackKind.CHROME
            "browser" in tokens || "safari" in tokens || "firefox" in tokens || "internet" in tokens -> PackKind.BROWSER

            // Distinct video / streaming apps
            (pkg.contains("youtube") || "youtube" in tokens) && "music" !in tokens -> PackKind.YOUTUBE
            pkg.contains("netflix") || "netflix" in tokens -> PackKind.NETFLIX
            lbl == "tv" || lbl == "apple tv" -> PackKind.TV_STREAM

            // Distinct music & audio apps
            pkg.startsWith("com.spotify") || "spotify" in tokens -> PackKind.SPOTIFY
            "music" in tokens || "phonograph" in tokens -> PackKind.MUSIC
            "podcast" in tokens || "podcasts" in tokens -> PackKind.PODCASTS

            // Distinct video calling apps
            pkg == "com.google.android.apps.meetings" || pkg == "com.google.android.apps.tachyon" ||
                "meet" in tokens || "duo" in tokens -> PackKind.GOOGLE_MEET
            pkg.startsWith("us.zoom") || "zoom" in tokens -> PackKind.ZOOM
            "facetime" in tokens -> PackKind.VIDEO_CALL

            // Distinct app stores
            pkg == "com.android.vending" || lbl == "play store" || lbl == "google play" -> PackKind.PLAY_STORE
            lbl == "app store" -> PackKind.STORE

            // Distinct photos vs gallery
            pkg == "com.google.android.apps.photos" || lbl == "google photos" -> PackKind.GOOGLE_PHOTOS
            "gallery" in tokens || lbl == "photos" -> PackKind.PHOTOS

            // Core utilities
            "dialer" in tokens || "telecom" in tokens || lbl == "phone" -> PackKind.PHONE
            pkg == "com.google.android.apps.messaging" || pkg == "com.android.mms" ||
                "messaging" in tokens || "mms" in tokens || lbl == "messages" -> PackKind.MESSAGES
            "camera" in tokens || lbl == "camera" -> PackKind.CAMERA
            "calendar" in tokens || lbl == "calendar" -> PackKind.CALENDAR
            "deskclock" in tokens || lbl == "clock" -> PackKind.CLOCK
            "notes" in tokens || "keep" in tokens -> PackKind.NOTES
            "reminder" in tokens || "reminders" in tokens || "tasks" in tokens -> PackKind.REMINDERS
            "settings" in tokens || lbl == "settings" -> PackKind.SETTINGS
            "maps" in tokens || lbl == "maps" -> PackKind.MAPS
            "wallet" in tokens || "gpay" in tokens || lbl == "pay" || lbl.contains("google pay") -> PackKind.WALLET
            "health" in tokens || "fitness" in tokens -> PackKind.HEALTH
            "weather" in tokens -> PackKind.WEATHER
            "calculator" in tokens -> PackKind.CALCULATOR
            else -> null
        }
    }

    private fun Int.copyAlpha(alpha: Int): Int = ColorUtils.setAlphaComponent(this, alpha.coerceIn(0, 255))
}
