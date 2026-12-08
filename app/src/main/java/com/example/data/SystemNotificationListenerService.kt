package com.example.data

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SystemBarNotificationItem(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val shortMonogram: String,
    val title: String,
    val text: String,
    val postTimeMillis: Long,
    val formattedTime: String,
    val isClearable: Boolean,
    val isOngoing: Boolean,
    val category: String?,
    val contentIntent: PendingIntent?
)

enum class SystemRingerState {
    NORMAL,
    VIBRATE,
    SILENT
}

enum class SystemNetworkType {
    WIFI,
    CELLULAR,
    OTHER,
    OFFLINE
}

data class SystemStatusBarTelemetry(
    val networkType: SystemNetworkType = SystemNetworkType.WIFI,
    val ringerState: SystemRingerState = SystemRingerState.NORMAL
)

/**
 * Reactive hub for the Android System Notification Bar replacement.
 * Strictly filters out all notifications originating from the launcher app itself.
 */
object SystemNotificationHub {
    private val _activeOsNotifications = MutableStateFlow<List<SystemBarNotificationItem>>(emptyList())
    val activeOsNotifications: StateFlow<List<SystemBarNotificationItem>> = _activeOsNotifications.asStateFlow()

    private val _isListenerEnabled = MutableStateFlow(false)
    val isListenerEnabled: StateFlow<Boolean> = _isListenerEnabled.asStateFlow()

    @Volatile
    private var serviceRef: WeakReference<SystemNotificationListenerService>? = null

    fun attachService(service: SystemNotificationListenerService) {
        serviceRef = WeakReference(service)
        _isListenerEnabled.value = true
        refreshFromService()
    }

    fun detachService() {
        serviceRef = null
    }

    fun refreshPermissionState(context: Context): Boolean {
        val enabled = try {
            NotificationManagerCompat.getEnabledListenerPackages(context.applicationContext)
                .contains(context.packageName)
        } catch (_: Exception) {
            false
        }
        _isListenerEnabled.value = enabled
        if (enabled) {
            refreshFromService()
        }
        return enabled
    }

    fun refreshFromService() {
        val service = serviceRef?.get() ?: return
        try {
            val ownPkg = service.applicationContext.packageName
            val rawSbns = service.activeNotifications ?: emptyArray()
            val mapped = rawSbns
                // Strictly exclude all notifications from this launcher app itself
                .filter { sbn -> sbn.packageName != ownPkg }
                .mapNotNull { sbn -> mapStatusBarNotification(service.applicationContext, sbn) }
                .sortedWith(
                    compareBy<SystemBarNotificationItem> { it.isOngoing }
                        .thenByDescending { it.postTimeMillis }
                )
            _activeOsNotifications.value = mapped
        } catch (_: SecurityException) {
            // Listener not yet bound or permission revoked
        } catch (_: Exception) {
            // Ignore transient binder exceptions
        }
    }

    fun dismissOsNotification(key: String) {
        try {
            serviceRef?.get()?.cancelNotification(key)
        } catch (_: Exception) {
        }
        _activeOsNotifications.value = _activeOsNotifications.value.filterNot { it.key == key }
    }

    fun clearAllClearableOsNotifications() {
        try {
            serviceRef?.get()?.cancelAllNotifications()
        } catch (_: Exception) {
        }
        _activeOsNotifications.value = _activeOsNotifications.value.filter { !it.isClearable }
    }

    fun triggerNotificationIntent(
        context: Context,
        item: SystemBarNotificationItem,
        onNotice: (String) -> Unit
    ) {
        val pending = item.contentIntent
        if (pending != null) {
            try {
                pending.send()
                if (item.isClearable) {
                    dismissOsNotification(item.key)
                }
                return
            } catch (_: PendingIntent.CanceledException) {
                // Fall back to launching the package directly
            } catch (_: Exception) {
            }
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(item.packageName)
        if (launchIntent != null) {
            try {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return
            } catch (_: Exception) {
            }
        }
        onNotice("Opened ${item.appLabel}")
    }

    fun openNotificationListenerSettings(context: Context, onNotice: (String) -> Unit) {
        try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            onNotice("Open Android Settings → Notification Access to enable OS notifications")
        }
    }

    fun readSystemStatusBarTelemetry(context: Context): SystemStatusBarTelemetry {
        val networkType = try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = if (network != null) cm.getNetworkCapabilities(network) else null
            when {
                caps == null -> SystemNetworkType.OFFLINE
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> SystemNetworkType.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> SystemNetworkType.CELLULAR
                else -> SystemNetworkType.OTHER
            }
        } catch (_: Exception) {
            SystemNetworkType.WIFI
        }

        val ringerState = try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            when (am?.ringerMode) {
                AudioManager.RINGER_MODE_SILENT -> SystemRingerState.SILENT
                AudioManager.RINGER_MODE_VIBRATE -> SystemRingerState.VIBRATE
                else -> SystemRingerState.NORMAL
            }
        } catch (_: Exception) {
            SystemRingerState.NORMAL
        }

        return SystemStatusBarTelemetry(
            networkType = networkType,
            ringerState = ringerState
        )
    }

    private fun mapStatusBarNotification(
        context: Context,
        sbn: StatusBarNotification
    ): SystemBarNotificationItem? {
        if (sbn.packageName == context.packageName) return null
        val notification = sbn.notification ?: return null
        // Skip invisible group summary headers so we don't duplicate child notifications
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            return null
        }

        val isSecret = notification.visibility == Notification.VISIBILITY_SECRET
        val extras = notification.extras
        val rawTitle = if (isSecret) {
            ""
        } else {
            extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        }
        val rawText = if (isSecret) {
            "Private system notification"
        } else {
            extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        }

        val pm = context.packageManager
        val appLabel = try {
            val appInfo = pm.getApplicationInfo(sbn.packageName, 0)
            pm.getApplicationLabel(appInfo).toString().trim()
        } catch (_: Exception) {
            sbn.packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }.ifEmpty { "System" }

        val title = rawTitle.ifEmpty { appLabel }
        if (title.isEmpty() && rawText.isEmpty()) return null

        val cleanLetters = appLabel.filter { it.isLetterOrDigit() }.uppercase()
        val shortMonogram = cleanLetters.take(3).ifEmpty { "APP" }
        val formattedTime = SimpleDateFormat("HH:mm", Locale.getDefault())
            .format(Date(sbn.postTime))

        return SystemBarNotificationItem(
            key = sbn.key,
            packageName = sbn.packageName,
            appLabel = appLabel,
            shortMonogram = shortMonogram,
            title = title,
            text = rawText.ifEmpty { "Active system notification" },
            postTimeMillis = sbn.postTime,
            formattedTime = formattedTime,
            isClearable = sbn.isClearable,
            isOngoing = sbn.isOngoing,
            category = notification.category,
            contentIntent = notification.contentIntent
        )
    }
}

class SystemNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        SystemNotificationHub.attachService(this)
    }

    override fun onListenerDisconnected() {
        SystemNotificationHub.detachService()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        // Strictly ignore any notification posted by the launcher app itself
        if (sbn?.packageName == applicationContext.packageName) return
        SystemNotificationHub.refreshFromService()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        SystemNotificationHub.refreshFromService()
    }
}
