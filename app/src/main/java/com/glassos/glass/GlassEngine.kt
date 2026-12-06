package com.glassos.glass

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import com.glassos.util.Perf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger

enum class EffectiveQuality {
    ULTRA,
    HIGH,
    BALANCED,
    BATTERY
}

class GlassQualityManager(private val context: Context) {
    private val _effectiveQuality = MutableStateFlow(EffectiveQuality.HIGH)
    val effectiveQuality: StateFlow<EffectiveQuality> = _effectiveQuality.asStateFlow()

    private val activeBlurPanels = AtomicInteger(0)
    private var slowFrameStreak = 0
    private var fastFrameStreak = 0

    fun registerLiveBlurPanel(maxPanels: Int): Boolean {
        val current = activeBlurPanels.incrementAndGet()
        return current <= maxPanels
    }

    fun unregisterLiveBlurPanel() {
        activeBlurPanels.updateAndGet { (it - 1).coerceAtLeast(0) }
    }

    fun evaluate(snapshot: ThemeSnapshot) {
        val requested = snapshot.qualityLevel
        if (requested != QualityLevel.ADAPTIVE) {
            _effectiveQuality.value = when (requested) {
                QualityLevel.ULTRA -> EffectiveQuality.ULTRA
                QualityLevel.HIGH -> EffectiveQuality.HIGH
                QualityLevel.BALANCED -> EffectiveQuality.BALANCED
                QualityLevel.BATTERY -> EffectiveQuality.BATTERY
                QualityLevel.ADAPTIVE -> EffectiveQuality.HIGH
            }
            return
        }

        val pm = context.getSystemService(PowerManager::class.java)
        val powerSave = pm?.isPowerSaveMode == true
        val thermalSevere = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE) >= PowerManager.THERMAL_STATUS_SEVERE
        } else {
            false
        }
        val bm = context.getSystemService(BatteryManager::class.java)
        val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
        val lowBattery = batteryPct in 1..snapshot.disableEffectsBelowBatteryPct

        if (powerSave || thermalSevere || lowBattery) {
            _effectiveQuality.value = EffectiveQuality.BATTERY
            return
        }

        val frameMs = Perf.avgFrameMs.value
        if (frameMs > 14f) {
            slowFrameStreak++
            fastFrameStreak = 0
            if (slowFrameStreak >= 30) {
                _effectiveQuality.value = when (_effectiveQuality.value) {
                    EffectiveQuality.ULTRA -> EffectiveQuality.HIGH
                    EffectiveQuality.HIGH -> EffectiveQuality.BALANCED
                    EffectiveQuality.BALANCED -> EffectiveQuality.BATTERY
                    EffectiveQuality.BATTERY -> EffectiveQuality.BATTERY
                }
                slowFrameStreak = 0
            }
        } else {
            fastFrameStreak++
            slowFrameStreak = 0
            if (fastFrameStreak >= 90 && _effectiveQuality.value != EffectiveQuality.ULTRA) {
                _effectiveQuality.value = EffectiveQuality.HIGH
                fastFrameStreak = 0
            }
        }
    }
}

class GlassEngine(private val context: Context) : SensorEventListener {

    val qualityManager = GlassQualityManager(context)
    val backdropCache = BackdropCache(context)

    private val _tilt = MutableStateFlow(Offset.Zero)
    val tilt: StateFlow<Offset> = _tilt.asStateFlow()

    private var sensorManager: SensorManager? = null
    private var sensorsStarted = false

    // Reusable shader objects to avoid per-frame allocations
    private var refractionShader: Any? = null
    private var sheenShader: Any? = null
    private var noiseShader: Any? = null

    fun startSensorsIfAvailable() {
        if (sensorsStarted) return
        val sm = context.getSystemService(SensorManager::class.java) ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return
        sensorManager = sm
        sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        sensorsStarted = true
    }

    fun stopSensors() {
        if (!sensorsStarted) return
        sensorManager?.unregisterListener(this)
        sensorsStarted = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || event.values.size < 2) return
        val tx = (event.values[0] * 1.4f).coerceIn(-1f, 1f)
        val ty = (event.values[1] * 1.4f).coerceIn(-1f, 1f)
        val prev = _tilt.value
        val nx = prev.x * 0.82f + tx * 0.18f
        val ny = prev.y * 0.82f + ty * 0.18f
        if (kotlin.math.abs(nx - prev.x) > 0.025f || kotlin.math.abs(ny - prev.y) > 0.025f) {
            _tilt.value = Offset(nx, ny)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    fun isCompatibilityMode(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S

    fun supportsAgsl(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    @RequiresApi(Build.VERSION_CODES.S)
    fun buildBlurAndColorRenderEffect(
        blurPx: Float,
        saturation: Float,
        brightnessShift: Float,
        refractionStrength: Float,
        chromaticAberration: Float,
        cornerRadiusPx: Float,
        widthPx: Float,
        heightPx: Float,
        tilt: Offset,
        quality: EffectiveQuality
    ): RenderEffect? {
        if (quality == EffectiveQuality.BATTERY) return null
        val safeBlur = blurPx.coerceIn(0.5f, 120f)
        val blurEffect = RenderEffect.createBlurEffect(safeBlur, safeBlur, Shader.TileMode.CLAMP)

        val satMatrix = ColorMatrix().apply { setSaturation(saturation.coerceIn(0.5f, 2.2f)) }
        val shift = brightnessShift.coerceIn(-0.3f, 0.3f) * 255f
        val brightMatrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, shift,
                0f, 1f, 0f, 0f, shift,
                0f, 0f, 1f, 0f, shift,
                0f, 0f, 0f, 1f, 0f
            )
        )
        satMatrix.postConcat(brightMatrix)
        val colorEffect = RenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(satMatrix),
            blurEffect
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            quality >= EffectiveQuality.HIGH &&
            refractionStrength > 0.02f &&
            widthPx > 1f && heightPx > 1f
        ) {
            return try {
                val shader = (refractionShader as? RuntimeShader)
                    ?: RuntimeShader(GlassShaders.GLASS_REFRACTION_AGSL).also { refractionShader = it }
                shader.setFloatUniform("uSize", widthPx, heightPx)
                shader.setFloatUniform("uCornerRadius", cornerRadiusPx)
                shader.setFloatUniform("uRefractionStrength", refractionStrength)
                shader.setFloatUniform("uChromaticAberration", chromaticAberration)
                shader.setFloatUniform("uTilt", tilt.x, tilt.y)
                RenderEffect.createRuntimeShaderEffect(shader, "content").let {
                    RenderEffect.createChainEffect(it, colorEffect)
                }
            } catch (_: Throwable) {
                colorEffect
            }
        }
        return colorEffect
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun obtainSheenShader(): RuntimeShader {
        return (sheenShader as? RuntimeShader)
            ?: RuntimeShader(GlassShaders.SPECULAR_SHEEN_AGSL).also { sheenShader = it }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun obtainNoiseShader(): RuntimeShader {
        return (noiseShader as? RuntimeShader)
            ?: RuntimeShader(GlassShaders.NOISE_GRAIN_AGSL).also { noiseShader = it }
    }
}
