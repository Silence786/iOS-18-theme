package com.glassos.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.R
import com.glassos.GlassApp
import com.glassos.glass.GlassThemeProvider
import kotlin.math.abs

class OverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private var windowManager: WindowManager? = null
    private var hotZoneView: View? = null
    private var controlCenterView: ComposeView? = null
    private var volumeHudView: ComposeView? = null
    private var dynamicIslandView: ComposeView? = null

    private var screenReceiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_SCREEN_ON) {
                val app = applicationContext as? GlassApp ?: return
                val snap = app.container.settingsStore.snapshot.value
                if (snap.backgroundOverlayEnabled && snap.lockScreenOverlayEnabled) {
                    runCatching {
                        startActivity(
                            Intent(this@OverlayService, LockScreenActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        windowManager = getSystemService(WindowManager::class.java)
        val snap = (applicationContext as? GlassApp)?.container?.settingsStore?.snapshot?.value
        if (snap?.backgroundOverlayEnabled == true) {
            startQuietForeground()
            registerScreenReceiverIfNeeded()
            if (Settings.canDrawOverlays(this)) {
                attachHotZone()
                attachDynamicIslandIfEnabled()
            }
        }
    }

    private fun registerScreenReceiverIfNeeded() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenReceiver, filter)
        }
        screenReceiverRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val snap = (applicationContext as? GlassApp)?.container?.settingsStore?.snapshot?.value
        val bgEnabled = snap?.backgroundOverlayEnabled == true

        when (intent?.action) {
            ACTION_SHOW_CONTROL_CENTER -> showControlCenter()
            ACTION_HIDE_CONTROL_CENTER -> {
                hideControlCenter()
                if (!bgEnabled) stopSelf()
            }
            ACTION_SHOW_VOLUME_HUD -> showVolumeHud()
            ACTION_REFRESH_OVERLAYS -> {
                detachAllOverlays()
                if (bgEnabled && Settings.canDrawOverlays(this)) {
                    startQuietForeground()
                    registerScreenReceiverIfNeeded()
                    attachHotZone()
                    attachDynamicIslandIfEnabled()
                } else {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
            ACTION_STOP_SERVICE -> {
                detachAllOverlays()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                if (!bgEnabled) {
                    // Ensure Android's foreground promise is satisfied if invoked via startForegroundService, then immediately stop
                    startQuietForeground()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                startQuietForeground()
                registerScreenReceiverIfNeeded()
                if (Settings.canDrawOverlays(this)) {
                    attachHotZone()
                    attachDynamicIslandIfEnabled()
                }
            }
        }
        return if (bgEnabled) START_STICKY else START_NOT_STICKY
    }

    private fun startQuietForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        nm?.createNotificationChannel(ch)
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun attachHotZone() {
        if (hotZoneView != null || !Settings.canDrawOverlays(this)) return
        val app = applicationContext as? GlassApp ?: return
        val snap = app.container.settingsStore.snapshot.value
        val density = resources.displayMetrics.density
        val statusBarRes = resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBarPx = if (statusBarRes > 0) resources.getDimensionPixelSize(statusBarRes) else (32 * density).toInt()
        val widthPx = (maxOf(snap.hotZoneWidthDp, 108f) * density).toInt().coerceIn(80, 420)
        val heightPx = (statusBarPx + (14f * density).toInt()).coerceIn(48, 180)

        var downY = 0f
        var triggeredInGesture = false

        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (velocityY > 220f && !triggeredInGesture) {
                    triggeredInGesture = true
                    recordHotZoneTrigger()
                    val launcherCallback = onInLauncherControlCenterRequested
                    if (LiquidGlassVolumeHudState.isInAppHostActive && launcherCallback != null) {
                        launcherCallback()
                    } else {
                        showControlCenter()
                    }
                    return true
                }
                return false
            }
        })

        val view = View(this).apply {
            setOnTouchListener { _, event ->
                detector.onTouchEvent(event)
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downY = event.rawY
                        triggeredInGesture = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dy = event.rawY - downY
                        if (!triggeredInGesture && dy > 24f) {
                            triggeredInGesture = true
                            recordHotZoneTrigger()
                            val launcherCallback = onInLauncherControlCenterRequested
                            if (LiquidGlassVolumeHudState.isInAppHostActive && launcherCallback != null) {
                                launcherCallback()
                            } else {
                                showControlCenter()
                            }
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        triggeredInGesture = false
                    }
                }
                true
            }
        }
        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
        }
        runCatching {
            windowManager?.addView(view, params)
            hotZoneView = view
        }
    }

    private fun attachDynamicIslandIfEnabled() {
        // LauncherActivity and LockScreenActivity already render interactive DynamicIslandPill
        // aligned with the front camera cutout; keep Control Center overlay & volume HUD active cleanly.
    }

    fun showControlCenter() {
        if (controlCenterView != null || !Settings.canDrawOverlays(this)) return
        val app = applicationContext as? GlassApp ?: return
        val compose = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
            isFocusableInTouchMode = true
            setOnKeyListener { _, keyCode, event ->
                when {
                    keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP -> {
                        hideControlCenter()
                        true
                    }
                    (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
                        app.container.settingsStore.snapshot.value.liquidVolumeHudEnabled -> {
                        if (event.action == KeyEvent.ACTION_DOWN) {
                            val dir = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                            LiquidGlassVolumeHudState.adjustVolumeFromHardwareKey(this@OverlayService, dir)
                        }
                        true
                    }
                    else -> false
                }
            }
            setContent {
                val snap by app.container.settingsStore.snapshot.collectAsStateWithLifecycle()
                val tiles by app.container.settingsStore.ccTiles.collectAsStateWithLifecycle()
                GlassThemeProvider(snapshot = snap, engine = app.container.glassEngine) {
                    ControlCenterOverlay(
                        activeTiles = tiles,
                        settingsStore = app.container.settingsStore,
                        useInternalBlurBackdrop = true,
                        onClose = { hideControlCenter() }
                    )
                }
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT
        ).apply {
            dimAmount = 0.42f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                blurBehindRadius = 120
            }
        }
        runCatching {
            windowManager?.addView(compose, params)
            compose.requestFocus()
            controlCenterView = compose
        }
    }

    fun hideControlCenter() {
        controlCenterView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        controlCenterView = null
        stopIfBackgroundDisabled()
    }

    fun showVolumeHud() {
        if (LiquidGlassVolumeHudState.isInAppHostActive) return
        if (volumeHudView != null || !Settings.canDrawOverlays(this)) return
        val app = applicationContext as? GlassApp ?: return
        val density = resources.displayMetrics.density

        val compose = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
            setContent {
                val snap by app.container.settingsStore.snapshot.collectAsStateWithLifecycle()
                GlassThemeProvider(snapshot = snap, engine = app.container.glassEngine) {
                    LiquidGlassVolumeBarOverlay(
                        alignRightSide = true,
                        onFullyHidden = { hideVolumeHud() }
                    )
                }
            }
        }
        val params = WindowManager.LayoutParams(
            (242f * density).toInt(),
            (278f * density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            y = -(36f * density).toInt()
        }
        runCatching {
            windowManager?.addView(compose, params)
            volumeHudView = compose
        }
    }

    fun hideVolumeHud() {
        volumeHudView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        volumeHudView = null
        stopIfBackgroundDisabled()
    }

    private fun stopIfBackgroundDisabled() {
        val snap = (applicationContext as? GlassApp)?.container?.settingsStore?.snapshot?.value
        if (snap?.backgroundOverlayEnabled != true && controlCenterView == null && volumeHudView == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun detachAllOverlays() {
        hideControlCenter()
        hideVolumeHud()
        hotZoneView?.let { runCatching { windowManager?.removeView(it) } }
        hotZoneView = null
        dynamicIslandView?.let { runCatching { windowManager?.removeView(it) } }
        dynamicIslandView = null
    }

    override fun onDestroy() {
        super.onDestroy()
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            screenReceiverRegistered = false
        }
        detachAllOverlays()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "glassos_overlay_channel"
        private const val NOTIFICATION_ID = 4101
        const val ACTION_SHOW_CONTROL_CENTER = "com.glassos.overlay.SHOW_CC"
        const val ACTION_HIDE_CONTROL_CENTER = "com.glassos.overlay.HIDE_CC"
        const val ACTION_SHOW_VOLUME_HUD = "com.glassos.overlay.SHOW_VOL"
        const val ACTION_REFRESH_OVERLAYS = "com.glassos.overlay.REFRESH"
        const val ACTION_STOP_SERVICE = "com.glassos.overlay.STOP"

        @Volatile
        var onInLauncherControlCenterRequested: (() -> Unit)? = null

        @Volatile
        private var lastHotZoneTriggerMs: Long = 0L

        fun recordHotZoneTrigger() {
            lastHotZoneTriggerMs = System.currentTimeMillis()
        }

        fun wasHotZoneTriggeredRecently(windowMs: Long = 1100L): Boolean {
            return abs(System.currentTimeMillis() - lastHotZoneTriggerMs) <= windowMs
        }

        fun triggerShowControlCenter(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, OverlayService::class.java).apply {
                        action = ACTION_SHOW_CONTROL_CENTER
                    }
                )
            }
        }

        fun triggerVolumeHud(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, OverlayService::class.java).apply {
                        action = ACTION_SHOW_VOLUME_HUD
                    }
                )
            }
        }
    }
}
