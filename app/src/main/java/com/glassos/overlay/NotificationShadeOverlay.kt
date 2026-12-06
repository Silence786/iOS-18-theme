package com.glassos.overlay

import android.app.PendingIntent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.glassos.glass.GlassRadii
import com.glassos.glass.GlassTintLevel
import com.glassos.glass.LocalGlassTextStyles
import com.glassos.glass.LocalThemeSnapshot
import com.glassos.glass.liquidGlass
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MirroredNotification(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val contentIntent: PendingIntent?
)

class GlassNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        _isConnected.value = true
        refreshActive()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        instance = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshActive()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshActive()
    }

    private fun refreshActive() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val mirrored = active.mapNotNull { sbn ->
            val extras = sbn.notification.extras
            val title = extras.getCharSequence("android.title")?.toString() ?: sbn.packageName
            val text = extras.getCharSequence("android.text")?.toString() ?: ""
            MirroredNotification(
                key = sbn.key,
                packageName = sbn.packageName,
                title = title,
                text = text,
                postTime = sbn.postTime,
                contentIntent = sbn.notification.contentIntent
            )
        }
        _notifications.value = mirrored
        _badgeCounts.value = mirrored.groupingBy { it.packageName }.eachCount()
    }

    companion object {
        private var instance: GlassNotificationListenerService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _notifications = MutableStateFlow<List<MirroredNotification>>(emptyList())
        val notifications: StateFlow<List<MirroredNotification>> = _notifications.asStateFlow()

        private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()

        fun dismissNotification(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }
    }
}

@Composable
fun NotificationShadeOverlay(
    notifications: List<MirroredNotification>,
    onDismiss: () -> Unit,
    onDismissNotification: (String) -> Unit
) {
    val snapshot = LocalThemeSnapshot.current
    val textStyles = LocalGlassTextStyles.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(onClick = onDismiss)
            .statusBarsPadding()
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(enabled = false) {}
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Notification Center", color = Color.White, style = textStyles.title2)
                Text(
                    "Done",
                    color = snapshot.effectiveAccentColor(),
                    style = textStyles.headline,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            if (notifications.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(cornerRadius = GlassRadii.xlarge, tintLevel = GlassTintLevel.REGULAR)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                    Text("No active notifications", color = Color.White, style = textStyles.headline)
                    Text(
                        "System status-bar pull-down stays managed by Android. GlassOS mirrors notifications inside the launcher when Notification Access is enabled.",
                        color = Color.White.copy(alpha = 0.65f),
                        style = textStyles.caption1
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(notifications, key = { it.key }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(cornerRadius = GlassRadii.large, tintLevel = GlassTintLevel.REGULAR)
                                .clickable {
                                    runCatching { item.contentIntent?.send() }
                                    onDismiss()
                                }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = Color.White, style = textStyles.headline)
                                if (item.text.isNotBlank()) {
                                    Text(item.text, color = Color.White.copy(alpha = 0.78f), style = textStyles.subhead, maxLines = 3)
                                }
                            }
                            IconButton(onClick = { onDismissNotification(item.key) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = Color.White.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
            }
        }
    }
}
