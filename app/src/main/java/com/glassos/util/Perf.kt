package com.glassos.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Choreographer
import android.view.Display
import android.view.Window
import androidx.core.app.ActivityOptionsCompat
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

object Perf {
    private val starts = ConcurrentHashMap<String, Long>()
    private val _fps = MutableStateFlow(120)
    val fps: StateFlow<Int> = _fps.asStateFlow()

    private val _avgFrameMs = MutableStateFlow(8.3f)
    val avgFrameMs: StateFlow<Float> = _avgFrameMs.asStateFlow()

    private var frameCount = 0
    private var lastWindowTimeNs = System.nanoTime()
    private var rollingFrameMs = 8.3f

    private var lastFrameCallbackNs = 0L
    private var choreographerAttached = false
    private var activeWindowsCount = 0

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (lastFrameCallbackNs != 0L) {
                val deltaNs = (frameTimeNanos - lastFrameCallbackNs).coerceIn(1_000_000L, 100_000_000L)
                recordFrameTimeNs(deltaNs)
            }
            lastFrameCallbackNs = frameTimeNanos
            if (choreographerAttached && activeWindowsCount > 0) {
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    fun startWindowFrameTracking() {
        activeWindowsCount++
        if (!choreographerAttached) {
            choreographerAttached = true
            lastFrameCallbackNs = 0L
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    fun stopWindowFrameTracking() {
        activeWindowsCount = (activeWindowsCount - 1).coerceAtLeast(0)
        if (activeWindowsCount == 0 && choreographerAttached) {
            choreographerAttached = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        }
    }

    /**
     * Requests the highest available display refresh rate (e.g., 90Hz / 120Hz / 144Hz)
     * for maximum smoothness across Home animations, paging, and app drag-and-drop.
     */
    fun requestPeakRefreshRate(window: Window) {
        runCatching {
            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.context.display
            } else {
                @Suppress("DEPRECATION")
                window.windowManager?.defaultDisplay
            }
            val bestMode = display?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.refreshRate > 60f) {
                val attrs = window.attributes
                if (attrs.preferredDisplayModeId != bestMode.modeId) {
                    attrs.preferredDisplayModeId = bestMode.modeId
                    window.attributes = attrs
                }
            }
        }
    }

    fun markStart(key: String) {
        starts[key] = SystemClock.elapsedRealtimeNanos()
    }

    fun markEnd(key: String): Float {
        val start = starts.remove(key) ?: return 0f
        val elapsedMs = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000f
        Logger.d("Perf", "$key took ${"%.2f".format(elapsedMs)} ms")
        return elapsedMs
    }

    fun recordFrameTimeNs(durationNs: Long) {
        val ms = (durationNs / 1_000_000f).coerceIn(0.5f, 100f)
        rollingFrameMs = rollingFrameMs * 0.9f + ms * 0.1f
        frameCount++
        val now = System.nanoTime()
        val windowNs = now - lastWindowTimeNs
        if (windowNs >= 500_000_000L) {
            val computedFps = ((frameCount * 1_000_000_000.0) / windowNs).toInt().coerceIn(1, 144)
            _fps.value = computedFps
            _avgFrameMs.value = rollingFrameMs
            frameCount = 0
            lastWindowTimeNs = now
        }
    }
}

/**
 * Launches internal GlassOS activities without unnecessary cross-task NEW_TASK splits
 * when invoked from an Activity context, applying smooth iOS open animations so the
 * underlying stock launcher never peeks through.
 */
fun Context.launchGlassActivity(intent: Intent) {
    val opts: Bundle? = runCatching {
        ActivityOptionsCompat.makeCustomAnimation(
            this,
            R.anim.ios_app_open_enter,
            R.anim.ios_app_open_exit
        ).toBundle()
    }.getOrNull()
    if (this is Activity) {
        startActivity(intent, opts)
    } else {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent, opts)
    }
}

fun Activity.applyGlassCloseTransition() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        overrideActivityTransition(
            Activity.OVERRIDE_TRANSITION_CLOSE,
            R.anim.ios_app_close_enter,
            R.anim.ios_app_close_exit
        )
    } else {
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.ios_app_close_enter, R.anim.ios_app_close_exit)
    }
}
