package com.glassos.access

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.glassos.GlassApp
import com.glassos.overlay.LiquidGlassVolumeHudState
import com.glassos.overlay.OverlayService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * GlassOS 18 AccessibilityService.
 * Privacy Contract:
 * - canRetrieveWindowContent is FALSE in accessibility_service_config.xml.
 * - Never reads text, passwords, or window contents.
 * - No data leaves the device. Zero analytics.
 */
class GlassAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isRunning.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrBlank()) {
                _foregroundPackage.value = pkg
                // If SystemUI Notification/QuickSettings tries to race our Control Center edge pull, dismiss SystemUI shade immediately
                if (pkg == "com.android.systemui" &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    OverlayService.wasHotZoneTriggeredRecently()
                ) {
                    performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                    OverlayService.triggerShowControlCenter(this)
                }
            }
        }
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false
        val keyCode = event.keyCode
        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }

        val app = applicationContext as? GlassApp
        val enabled = app?.container?.settingsStore?.snapshot?.value?.liquidVolumeHudEnabled ?: true
        if (!enabled) return false

        val canRenderOverlay = LiquidGlassVolumeHudState.isInAppHostActive || Settings.canDrawOverlays(this)
        if (!canRenderOverlay) return false

        if (event.action == KeyEvent.ACTION_DOWN) {
            val direction = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                AudioManager.ADJUST_RAISE
            } else {
                AudioManager.ADJUST_LOWER
            }
            LiquidGlassVolumeHudState.adjustVolumeFromHardwareKey(this, direction)
            if (!LiquidGlassVolumeHudState.isInAppHostActive) {
                OverlayService.triggerVolumeHud(this)
            }
        }
        // Consume both ACTION_DOWN and ACTION_UP so Android's stock system volume popup doesn't appear
        return true
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        _isRunning.value = false
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        instance = null
    }

    companion object {
        private var instance: GlassAccessibilityService? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _foregroundPackage = MutableStateFlow("")
        val foregroundPackage: StateFlow<String> = _foregroundPackage.asStateFlow()

        fun performAction(globalActionId: Int): Boolean {
            return instance?.performGlobalAction(globalActionId) == true
        }

        fun triggerBack(): Boolean = performAction(GLOBAL_ACTION_BACK)
        fun triggerHome(): Boolean = performAction(GLOBAL_ACTION_HOME)
        fun triggerRecents(): Boolean = performAction(GLOBAL_ACTION_RECENTS)
        fun triggerNotifications(): Boolean = performAction(GLOBAL_ACTION_NOTIFICATIONS)
        fun triggerQuickSettings(): Boolean = performAction(GLOBAL_ACTION_QUICK_SETTINGS)
        fun triggerPowerDialog(): Boolean = performAction(GLOBAL_ACTION_POWER_DIALOG)

        fun triggerLockScreen(): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                performAction(GLOBAL_ACTION_LOCK_SCREEN)
            } else false
        }

        fun triggerScreenshot(): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                performAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            } else false
        }

        fun openControlCenterFromService() {
            val svc = instance ?: return
            OverlayService.triggerShowControlCenter(svc)
        }
    }
}
