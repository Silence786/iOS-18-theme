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
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.GestureDetector
import android.view.Gravity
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
import com.glassos.MainActivity
import com.glassos.glass.GlassThemeProvider

class OverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private var windowManager: WindowManager? = null
    private var hotZoneView: View? = null
    private var controlCenterView: ComposeView? = null
    private var dynamicIslandView: ComposeView? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_SCREEN_ON) {
                val app = applicationContext as? GlassApp ?: return
                val snap = app.container.settingsStore.snapshot.value
                if (snap.lockScreenOverlayEnabled) {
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
        startQuietForeground()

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

        if (Settings.canDrawOverlays(this)) {
            attachHotZone()
            attachDynamicIslandIfEnabled()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW_CONTROL_CENTER -> showControlCenter()
            ACTION_HIDE_CONTROL_CENTER -> hideControlCenter()
            ACTION_REFRESH_OVERLAYS -> {
                detachAllOverlays()
                if (Settings.canDrawOverlays(this)) {
                    attachHotZone()
                    attachDynamicIslandIfEnabled()
                }
            }
        }
        return START_STICKY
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
        val widthPx = (snap.hotZoneWidthDp * density).toInt().coerceIn(24, 160)
        val heightPx = (resources.displayMetrics.heightPixels * snap.hotZoneHeightFraction).toInt().coerceIn(120, 900)

        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (velocityY > 400f) {
                    showControlCenter()
                    return true
                }
                return false
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                showControlCenter()
                return true
            }
        })

        val view = View(this).apply {
            setOnTouchListener { _, event -> detector.onTouchEvent(event) }
        }
        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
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
        val app = applicationContext as? GlassApp ?: return
        val snap = app.container.settingsStore.snapshot.value
        if (!snap.dynamicIslandEnabled || dynamicIslandView != null || !Settings.canDrawOverlays(this)) return

        val compose = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
            setContent {
                val curSnap by app.container.settingsStore.snapshot.collectAsStateWithLifecycle()
                GlassThemeProvider(snapshot = curSnap, engine = app.container.glassEngine) {
                    DynamicIslandPill(
                        isLockedMode = false,
                        onOpenControlCenter = { showControlCenter() },
                        onOpenLockScreen = {
                            runCatching {
                                startActivity(
                                    Intent(this@OverlayService, LockScreenActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                    }
                                )
                            }
                        },
                        onOpenSettings = {
                            runCatching {
                                startActivity(
                                    Intent(this@OverlayService, MainActivity::class.java).apply {
                                        putExtra("route", "settings")
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        }
                    )
                }
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = snap.dynamicIslandOffsetX.toInt()
            y = (16 + snap.dynamicIslandOffsetY).toInt()
        }
        runCatching {
            windowManager?.addView(compose, params)
            dynamicIslandView = compose
        }
    }

    fun showControlCenter() {
        if (controlCenterView != null || !Settings.canDrawOverlays(this)) return
        val app = applicationContext as? GlassApp ?: return
        val compose = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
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
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT
        ).apply {
            dimAmount = 0.25f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                blurBehindRadius = 96
            }
        }
        runCatching {
            windowManager?.addView(compose, params)
            controlCenterView = compose
        }
    }

    fun hideControlCenter() {
        controlCenterView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        controlCenterView = null
    }

    private fun detachAllOverlays() {
        hideControlCenter()
        hotZoneView?.let { runCatching { windowManager?.removeView(it) } }
        hotZoneView = null
        dynamicIslandView?.let { runCatching { windowManager?.removeView(it) } }
        dynamicIslandView = null
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { unregisterReceiver(screenReceiver) }
        detachAllOverlays()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "glassos_overlay_channel"
        private const val NOTIFICATION_ID = 4101
        const val ACTION_SHOW_CONTROL_CENTER = "com.glassos.overlay.SHOW_CC"
        const val ACTION_HIDE_CONTROL_CENTER = "com.glassos.overlay.HIDE_CC"
        const val ACTION_REFRESH_OVERLAYS = "com.glassos.overlay.REFRESH"
    }
}
