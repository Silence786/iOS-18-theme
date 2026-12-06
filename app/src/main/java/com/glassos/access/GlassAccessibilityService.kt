package com.glassos.access

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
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
            }
        }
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
            svc.startService(
                Intent(svc, OverlayService::class.java).apply {
                    action = OverlayService.ACTION_SHOW_CONTROL_CENTER
                }
            )
        }
    }
}
