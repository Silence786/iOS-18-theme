package com.glassos.icons

import android.graphics.Path as AndroidPath
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.glassos.glass.GlassShapes
import com.glassos.glass.IconShape
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

object IconShapeMask {

    fun buildAndroidPath(
        shape: IconShape,
        width: Float,
        height: Float,
        exponent: Float = 4.2f
    ): AndroidPath {
        val path = AndroidPath()
        if (width <= 0f || height <= 0f) return path
        when (shape) {
            IconShape.SQUIRCLE, IconShape.CUSTOM_SUPERELLIPSE -> {
                val n = if (shape == IconShape.SQUIRCLE) 4.2f else exponent.coerceIn(3.0f, 6.0f)
                val a = width / 2f
                val b = height / 2f
                val p = 2f / n
                val steps = 80
                for (i in 0..steps) {
                    val theta = (2.0 * Math.PI * i) / steps
                    val cosT = cos(theta).toFloat()
                    val sinT = sin(theta).toFloat()
                    val x = a + a * sign(cosT) * abs(cosT).pow(p)
                    val y = b + b * sign(sinT) * abs(sinT).pow(p)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
            IconShape.CIRCLE -> {
                path.addOval(0f, 0f, width, height, AndroidPath.Direction.CW)
            }
            IconShape.ROUNDED_SQUARE -> {
                val r = width * 0.22f
                path.addRoundRect(0f, 0f, width, height, r, r, AndroidPath.Direction.CW)
            }
            IconShape.TEARDROP -> {
                val r = width / 2f
                val radii = floatArrayOf(r, r, r, r, width * 0.16f, width * 0.16f, r, r)
                path.addRoundRect(0f, 0f, width, height, radii, AndroidPath.Direction.CW)
            }
            IconShape.HEXAGON -> {
                val cx = width / 2f
                val cy = height / 2f
                val rx = width * 0.48f
                val ry = height * 0.48f
                for (i in 0 until 6) {
                    val angle = Math.toRadians((60.0 * i) - 30.0)
                    val x = cx + (rx * cos(angle)).toFloat()
                    val y = cy + (ry * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
        }
        return path
    }

    fun composeShape(iconShape: IconShape, exponent: Float = 4.2f): Shape = object : Shape {
        override fun createOutline(
            size: Size,
            layoutDirection: LayoutDirection,
            density: Density
        ): Outline {
            return when (iconShape) {
                IconShape.SQUIRCLE, IconShape.CUSTOM_SUPERELLIPSE -> {
                    val n = if (iconShape == IconShape.SQUIRCLE) 4.2f else exponent
                    Outline.Generic(GlassShapes.createSuperellipsePath(size.width, size.height, n))
                }
                else -> {
                    val path = androidx.compose.ui.graphics.Path()
                    val androidPath = buildAndroidPath(iconShape, size.width, size.height, exponent)
                    // Fallback approximation via polygon sampling for non-squircle custom outlines
                    val measure = android.graphics.PathMeasure(androidPath, true)
                    val len = measure.length
                    val coords = FloatArray(2)
                    val samples = 64
                    for (i in 0..samples) {
                        measure.getPosTan(len * i / samples, coords, null)
                        if (i == 0) path.moveTo(coords[0], coords[1]) else path.lineTo(coords[0], coords[1])
                    }
                    path.close()
                    Outline.Generic(path)
                }
            }
        }
    }
}
