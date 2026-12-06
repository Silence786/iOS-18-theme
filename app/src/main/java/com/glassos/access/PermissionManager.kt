package com.glassos.access

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.glassos.launcher.LauncherActivity
import com.glassos.overlay.GlassNotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PermissionHealthState(
    val isDefaultLauncher: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val hasNotificationsPermission: Boolean = false,
    val hasNotificationListener: Boolean = false
) {
    val grantedCount: Int
        get() = listOf(
            isDefaultLauncher,
            hasOverlayPermission,
            isAccessibilityEnabled,
            hasNotificationsPermission,
            hasNotificationListener
        ).count { it }
}

class PermissionManager(private val context: Context) {

    private val _state = MutableStateFlow(PermissionHealthState())
    val state: StateFlow<PermissionHealthState> = _state.asStateFlow()

    private val sessionDenials = mutableMapOf<String, Int>()

    fun refresh() {
        val isHome = checkIsDefaultLauncher()
        val overlay = Settings.canDrawOverlays(context)
        val accessibility = isAccessibilityServiceEnabled()
        val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
        val notifListener = GlassNotificationListenerService.isConnected.value || isNotificationListenerEnabledInSettings()

        _state.value = PermissionHealthState(
            isDefaultLauncher = isHome,
            hasOverlayPermission = overlay,
            isAccessibilityEnabled = accessibility,
            hasNotificationsPermission = notifications,
            hasNotificationListener = notifListener
        )
    }

    fun recordDenial(key: String) {
        sessionDenials[key] = (sessionDenials[key] ?: 0) + 1
    }

    fun shouldShowManualGuideOnly(key: String): Boolean = (sessionDenials[key] ?: 0) >= 2

    private fun checkIsDefaultLauncher(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return rm.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return res?.activityInfo?.packageName == context.packageName &&
            res.activityInfo?.name == LauncherActivity::class.java.name
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        if (GlassAccessibilityService.isRunning.value) return true
        val expected = ComponentName(context, GlassAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun isNotificationListenerEnabledInSettings(): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        return flat.contains(context.packageName)
    }

    fun buildDefaultLauncherIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return rm.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return Intent(Settings.ACTION_HOME_SETTINGS)
    }

    fun buildOverlayPermissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    fun buildAccessibilityIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun buildNotificationListenerIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
}
