package com.glassos.util

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

object Perf {
    private val starts = ConcurrentHashMap<String, Long>()
    private val _fps = MutableStateFlow(60)
    val fps: StateFlow<Int> = _fps.asStateFlow()

    private val _avgFrameMs = MutableStateFlow(8.3f)
    val avgFrameMs: StateFlow<Float> = _avgFrameMs.asStateFlow()

    private var frameCount = 0
    private var lastWindowTimeNs = System.nanoTime()
    private var rollingFrameMs = 8.3f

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
