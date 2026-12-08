package com.example.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.ui.graphics.vector.ImageVector

object DeviceLauncherHelper {

    fun readBatteryTelemetry(context: Context): BatteryTelemetry {
        return try {
            val intent = context.applicationContext.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            if (intent == null) {
                BatteryTelemetry()
            } else {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val pct = if (level >= 0 && scale > 0) {
                    ((level * 100f) / scale).toInt().coerceIn(0, 100)
                } else {
                    92
                }
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 275)
                val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4120)
                BatteryTelemetry(
                    percentage = pct,
                    charging = charging,
                    temperatureCelsius = tempTenths / 10f,
                    voltageMv = if (voltage < 100) voltage * 1000 else voltage
                )
            }
        } catch (_: Exception) {
            BatteryTelemetry()
        }
    }

    fun loadLaunchableApps(context: Context): List<LaunchableApp> {
        val coreShortcuts = listOf(
            LaunchableApp(
                id = "shortcut.phone",
                label = "Phone",
                category = "Communication",
                packageName = null,
                icon = Icons.Outlined.Call,
                fallbackIntent = Intent(Intent.ACTION_DIAL)
            ),
            LaunchableApp(
                id = "shortcut.browser",
                label = "Browser",
                category = "Web & Reading",
                packageName = null,
                icon = Icons.Outlined.Public,
                fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.wikipedia.org"))
            ),
            LaunchableApp(
                id = "shortcut.messages",
                label = "Messages",
                category = "Communication",
                packageName = null,
                icon = Icons.Outlined.ChatBubbleOutline,
                fallbackIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
            ),
            LaunchableApp(
                id = "shortcut.clock",
                label = "Alarms & Clock",
                category = "Utilities",
                packageName = null,
                icon = Icons.Outlined.Alarm,
                fallbackIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
            ),
            LaunchableApp(
                id = "shortcut.settings",
                label = "System Settings",
                category = "System",
                packageName = null,
                icon = Icons.Outlined.Settings,
                fallbackIntent = Intent(Settings.ACTION_SETTINGS)
            ),
            LaunchableApp(
                id = "shortcut.battery",
                label = "Battery Saver",
                category = "System",
                packageName = null,
                icon = Icons.Outlined.BatterySaver,
                fallbackIntent = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            ),
            LaunchableApp(
                id = "shortcut.wifi",
                label = "Network & Wi-Fi",
                category = "System",
                packageName = null,
                icon = Icons.Outlined.Wifi,
                fallbackIntent = Intent(Settings.ACTION_WIFI_SETTINGS)
            ),
            LaunchableApp(
                id = "shortcut.calendar",
                label = "Calendar",
                category = "Productivity",
                packageName = null,
                icon = Icons.Outlined.CalendarMonth,
                fallbackIntent = Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI)
            ),
            LaunchableApp(
                id = "shortcut.contacts",
                label = "Contacts",
                category = "Communication",
                packageName = null,
                icon = Icons.Outlined.Contacts,
                fallbackIntent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
            ),
            LaunchableApp(
                id = "shortcut.calculator",
                label = "Calculator",
                category = "Utilities",
                packageName = null,
                icon = Icons.Outlined.Calculate,
                fallbackIntent = Intent.makeMainSelectorActivity(
                    Intent.ACTION_MAIN,
                    Intent.CATEGORY_APP_CALCULATOR
                )
            )
        )

        val discovered = mutableListOf<LaunchableApp>()
        val selfPkg = context.packageName
        try {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
            for (info in resolveInfos) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == selfPkg) continue
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isBlank()) continue
                val launchIntent = pm.getLaunchIntentForPackage(pkg) ?: continue
                discovered.add(
                    LaunchableApp(
                        id = "pkg.$pkg",
                        label = label,
                        category = inferCategory(label, pkg),
                        packageName = pkg,
                        icon = inferIconForApp(label, pkg),
                        fallbackIntent = launchIntent
                    )
                )
            }
        } catch (_: Exception) {
            // Keep core system shortcuts if PackageManager query is restricted
        }

        val existingLabels = coreShortcuts.map { it.label.lowercase() }.toSet()
        val uniqueDiscovered = discovered
            .distinctBy { it.id }
            .filter { it.label.lowercase() !in existingLabels }
            .sortedBy { it.label.lowercase() }

        return (coreShortcuts + uniqueDiscovered)
    }

    fun launchApp(context: Context, app: LaunchableApp, onFallbackNotice: (String) -> Unit) {
        try {
            val pm = context.packageManager
            val primaryIntent = if (app.packageName != null) {
                pm.getLaunchIntentForPackage(app.packageName) ?: app.fallbackIntent
            } else {
                app.fallbackIntent
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(primaryIntent)
        } catch (_: Exception) {
            try {
                val settingsFallback = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(settingsFallback)
                onFallbackNotice("Opened System Settings (${app.label} is not installed on this device)")
            } catch (_: Exception) {
                onFallbackNotice("Unable to launch ${app.label} on this device")
            }
        }
    }

    private fun inferCategory(label: String, pkg: String): String {
        val text = "$label $pkg".lowercase()
        return when {
            "dialer" in text || "phone" in text || "message" in text || "sms" in text || "chat" in text || "contact" in text -> "Communication"
            "chrome" in text || "browser" in text || "web" in text || "wiki" in text -> "Web & Reading"
            "setting" in text || "system" in text || "vending" in text -> "System"
            "calendar" in text || "doc" in text || "note" in text || "mail" in text -> "Productivity"
            else -> "Installed Apps"
        }
    }

    private fun inferIconForApp(label: String, pkg: String): ImageVector {
        val text = "$label $pkg".lowercase()
        return when {
            "phone" in text || "dial" in text -> Icons.Outlined.Call
            "message" in text || "sms" in text || "chat" in text -> Icons.Outlined.ChatBubbleOutline
            "chrome" in text || "browser" in text || "web" in text -> Icons.Outlined.Explore
            "camera" in text || "photo" in text || "gallery" in text -> Icons.Outlined.PhotoCamera
            "clock" in text || "alarm" in text -> Icons.Outlined.Alarm
            "calendar" in text -> Icons.Outlined.CalendarMonth
            "calc" in text -> Icons.Outlined.Calculate
            "contact" in text -> Icons.Outlined.Contacts
            "map" in text -> Icons.Outlined.Map
            "music" in text || "audio" in text -> Icons.Outlined.MusicNote
            "store" in text || "shop" in text || "vending" in text -> Icons.Outlined.ShoppingBag
            "setting" in text -> Icons.Outlined.Settings
            "term" in text || "dev" in text -> Icons.Outlined.Terminal
            else -> Icons.Outlined.GridView
        }
    }
}
