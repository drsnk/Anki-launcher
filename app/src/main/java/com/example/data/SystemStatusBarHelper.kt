package com.example.data

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings

enum class SystemRingerState(val shortLabel: String, val fullLabel: String) {
    NORMAL("RING", "Sound On"),
    VIBRATE("VIB", "Vibrate Only"),
    SILENT("MUTE", "Silent / DND")
}

data class SystemStatusBarTile(
    val id: String,
    val badgeLabel: String,
    val title: String,
    val subtitle: String,
    val category: SystemBarTileCategory
)

enum class SystemBarTileCategory {
    NOTIFICATION_HISTORY,
    INTERNET_PANEL,
    SOUND_VOLUME_PANEL,
    DND_MODES,
    DISPLAY_BRIGHTNESS,
    BATTERY_SAVER
}

data class SystemStatusBarTelemetry(
    val ringerState: SystemRingerState = SystemRingerState.NORMAL,
    val batteryPercentage: Int = 92,
    val isCharging: Boolean = false
)

/**
 * Zero-permission Android System Status & Notification Bar helper.
 * Uses only standard public Android Intents and inline Settings Panels (Android 10+)
 * so the APK requires zero permissions in AndroidManifest.xml and passes Google Play Protect scans cleanly.
 */
object SystemStatusBarHelper {

    fun readStatusBarTelemetry(context: Context, battery: BatteryTelemetry): SystemStatusBarTelemetry {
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
            ringerState = ringerState,
            batteryPercentage = battery.percentage,
            isCharging = battery.charging
        )
    }

    fun buildSystemBarTiles(telemetry: SystemStatusBarTelemetry): List<SystemStatusBarTile> {
        return listOf(
            SystemStatusBarTile(
                id = "sys_notif_history",
                badgeLabel = "HIST",
                title = "System Notification History",
                subtitle = "Open Android's native OS notification log & recent app alerts",
                category = SystemBarTileCategory.NOTIFICATION_HISTORY
            ),
            SystemStatusBarTile(
                id = "sys_internet_panel",
                badgeLabel = "NET",
                title = "Internet & Wi-Fi Panel",
                subtitle = "Inline system connectivity sheet for Wi-Fi & mobile data",
                category = SystemBarTileCategory.INTERNET_PANEL
            ),
            SystemStatusBarTile(
                id = "sys_volume_panel",
                badgeLabel = telemetry.ringerState.shortLabel,
                title = "Sound & Volume (${telemetry.ringerState.fullLabel})",
                subtitle = "Inline system audio sliders for ring, media, and alarm volume",
                category = SystemBarTileCategory.SOUND_VOLUME_PANEL
            ),
            SystemStatusBarTile(
                id = "sys_dnd_modes",
                badgeLabel = "DND",
                title = "Do Not Disturb & App Alerts",
                subtitle = "Configure system interruption filtering and app notification channels",
                category = SystemBarTileCategory.DND_MODES
            ),
            SystemStatusBarTile(
                id = "sys_display",
                badgeLabel = "DISP",
                title = "Display & Brightness",
                subtitle = "Adjust screen brightness, dark theme, and adaptive timeout",
                category = SystemBarTileCategory.DISPLAY_BRIGHTNESS
            ),
            SystemStatusBarTile(
                id = "sys_battery",
                badgeLabel = "${telemetry.batteryPercentage}%",
                title = if (telemetry.isCharging) {
                    "Battery ${telemetry.batteryPercentage}% (Charging)"
                } else {
                    "Battery ${telemetry.batteryPercentage}%"
                },
                subtitle = "Open Android system battery saver and power usage breakdown",
                category = SystemBarTileCategory.BATTERY_SAVER
            )
        )
    }

    fun launchSystemBarAction(
        context: Context,
        category: SystemBarTileCategory,
        onNotice: (String) -> Unit
    ) {
        val primaryIntent = when (category) {
            SystemBarTileCategory.NOTIFICATION_HISTORY -> {
                Intent("android.settings.NOTIFICATION_HISTORY")
            }
            SystemBarTileCategory.INTERNET_PANEL -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
            }
            SystemBarTileCategory.SOUND_VOLUME_PANEL -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_VOLUME)
                } else {
                    Intent(Settings.ACTION_SOUND_SETTINGS)
                }
            }
            SystemBarTileCategory.DND_MODES -> {
                Intent(Settings.ACTION_SOUND_SETTINGS)
            }
            SystemBarTileCategory.DISPLAY_BRIGHTNESS -> {
                Intent(Settings.ACTION_DISPLAY_SETTINGS)
            }
            SystemBarTileCategory.BATTERY_SAVER -> {
                Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            }
        }

        val fallbackIntent = when (category) {
            SystemBarTileCategory.NOTIFICATION_HISTORY -> Intent(Settings.ACTION_SETTINGS)
            SystemBarTileCategory.INTERNET_PANEL -> Intent(Settings.ACTION_WIFI_SETTINGS)
            SystemBarTileCategory.SOUND_VOLUME_PANEL -> Intent(Settings.ACTION_SOUND_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }

        if (!tryStartActivity(context, primaryIntent)) {
            if (!tryStartActivity(context, fallbackIntent)) {
                onNotice("System panel unavailable on this device")
            }
        }
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
