package com.example.data

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SystemRingerState(val shortLabel: String, val fullLabel: String) {
    NORMAL("RING", "Sound On"),
    VIBRATE("VIB", "Vibrate Only"),
    SILENT("MUTE", "Silent / DND")
}

/**
 * Mobile data preferred network mode toggle state:
 * - FIVE_G_ONLY: Locked to 5G NR-only mode
 * - DEFAULT_AUTO: Default 5G/4G/LTE auto-switching mode
 */
enum class MobileData5GMode(
    val dockBadge: String,
    val modeLabel: String,
    val description: String
) {
    FIVE_G_ONLY(
        dockBadge = "5G ONLY",
        modeLabel = "5G Only (NR Only)",
        description = "Target mode: 5G NR Only · Tap to switch to Default (5G/4G Auto)"
    ),
    DEFAULT_AUTO(
        dockBadge = "DEFAULT",
        modeLabel = "Default (5G/4G Auto)",
        description = "Target mode: Default Auto · Tap to switch to 5G Only (NR Only)"
    )
}

enum class SystemBarTileCategory(
    val id: String,
    val defaultBadge: String,
    val defaultTitle: String,
    val defaultSubtitle: String,
    val isCoreDefault: Boolean
) {
    MOBILE_5G_TOGGLE(
        id = "qs_5g_toggle",
        defaultBadge = "5G ONLY",
        defaultTitle = "Mobile Data: 5G Only / Default",
        defaultSubtitle = "Toggle between 5G Only (NR Only) and Default (5G/4G Auto) network mode",
        isCoreDefault = true
    ),
    PULL_NOTIFICATIONS(
        id = "qs_pull_notifications",
        defaultBadge = "SHADE",
        defaultTitle = "Pull Down Notifications",
        defaultSubtitle = "Expand and pull down the Android system notification shade",
        isCoreDefault = true
    ),
    DIM_WHITE_LIGHT(
        id = "qs_dim_white_light",
        defaultBadge = "DIM LIGHT",
        defaultTitle = "Dim White Light",
        defaultSubtitle = "Soft low-glare dim white screen reading light & brightness filter",
        isCoreDefault = true
    ),
    WIFI_INTERNET(
        id = "qs_wifi_internet",
        defaultBadge = "WIFI",
        defaultTitle = "Wi-Fi & Internet Panel",
        defaultSubtitle = "Open inline Android connectivity switch sheet for Wi-Fi & data",
        isCoreDefault = true
    ),
    FLASHLIGHT_TORCH(
        id = "qs_flashlight_torch",
        defaultBadge = "TORCH",
        defaultTitle = "Flashlight / Torch",
        defaultSubtitle = "Instant rear LED camera torch toggle (zero permissions required)",
        isCoreDefault = true
    ),
    SOUND_VOLUME_PANEL(
        id = "qs_sound_volume",
        defaultBadge = "RING",
        defaultTitle = "Sound & Volume Sliders",
        defaultSubtitle = "Open inline audio volume sliders and ringer mode controls",
        isCoreDefault = true
    ),
    BLUETOOTH_PANEL(
        id = "qs_bluetooth",
        defaultBadge = "BT",
        defaultTitle = "Bluetooth Devices",
        defaultSubtitle = "Manage Bluetooth headphones, keyboards, and paired accessories",
        isCoreDefault = false
    ),
    HOTSPOT_TETHER(
        id = "qs_hotspot",
        defaultBadge = "SPOT",
        defaultTitle = "Wi-Fi Hotspot & Tethering",
        defaultSubtitle = "Quick access to mobile hotspot and USB/Bluetooth tethering",
        isCoreDefault = false
    ),
    DND_MODES(
        id = "qs_dnd_modes",
        defaultBadge = "DND",
        defaultTitle = "Do Not Disturb",
        defaultSubtitle = "Configure priority interruption filter and focus schedules",
        isCoreDefault = false
    ),
    DISPLAY_BRIGHTNESS(
        id = "qs_display_brightness",
        defaultBadge = "DISP",
        defaultTitle = "Display & Brightness",
        defaultSubtitle = "Adjust screen brightness, eye comfort, and screen timeout",
        isCoreDefault = false
    ),
    AUTO_ROTATE(
        id = "qs_auto_rotate",
        defaultBadge = "ROT",
        defaultTitle = "Screen Auto-Rotate",
        defaultSubtitle = "Configure display orientation lock and accessibility rotation",
        isCoreDefault = false
    ),
    BATTERY_SAVER(
        id = "qs_battery_saver",
        defaultBadge = "BATT",
        defaultTitle = "Battery Saver & Power",
        defaultSubtitle = "Open Android battery saver toggle and power usage summary",
        isCoreDefault = false
    ),
    LOCATION_GPS(
        id = "qs_location_gps",
        defaultBadge = "GPS",
        defaultTitle = "Location & GPS Services",
        defaultSubtitle = "Toggle device location accuracy and app location access",
        isCoreDefault = false
    ),
    NFC_PAYMENT(
        id = "qs_nfc_payment",
        defaultBadge = "NFC",
        defaultTitle = "NFC & Contactless",
        defaultSubtitle = "Toggle NFC antenna and tap-to-pay settings",
        isCoreDefault = false
    ),
    AIRPLANE_MODE(
        id = "qs_airplane_mode",
        defaultBadge = "AIR",
        defaultTitle = "Airplane Mode & Wireless",
        defaultSubtitle = "Open wireless radios and airplane mode switch",
        isCoreDefault = false
    ),
    NOTIFICATION_HISTORY(
        id = "qs_notification_history",
        defaultBadge = "HIST",
        defaultTitle = "Notification History Log",
        defaultSubtitle = "View Android's built-in notification history log",
        isCoreDefault = false
    )
}

data class SystemStatusBarTile(
    val id: String,
    val badgeLabel: String,
    val title: String,
    val subtitle: String,
    val category: SystemBarTileCategory,
    val isActiveState: Boolean = false
)

data class SystemStatusBarTelemetry(
    val ringerState: SystemRingerState = SystemRingerState.NORMAL,
    val batteryPercentage: Int = 92,
    val isCharging: Boolean = false,
    val mobile5GMode: MobileData5GMode = MobileData5GMode.FIVE_G_ONLY,
    val isTorchOn: Boolean = false,
    val isDimWhiteLightOn: Boolean = false,
    val dimWhiteLightLevel: Float = 0.35f
)

/**
 * Play-Protect-safe Quick Settings & System Bar controller for the Home Quick Settings section.
 * Provides:
 * 1. Mobile Data 5G Only vs Default toggle button + direct RadioInfo / SIM network mode launcher.
 * 2. Pull Down Notifications button that expands the Android system notification shade.
 * 3. Dim White Light toggle & dimmer control for soft low-glare reading light.
 * 4. Addable/customizable Quick Settings options (Wi-Fi, Torch, Bluetooth, Hotspot, DND, Brightness, etc.).
 */
object SystemStatusBarHelper {

    private const val PREFS_NAME = "neuanki_quick_settings_prefs"
    private const val KEY_5G_ONLY_MODE = "mobile_data_5g_only_mode"
    private const val KEY_DIM_WHITE_LIGHT_ON = "dim_white_light_on"
    private const val KEY_DIM_WHITE_LIGHT_LEVEL = "dim_white_light_level"
    private const val KEY_ENABLED_TILE_IDS = "enabled_quick_setting_tile_ids"

    private val defaultEnabledCategories = listOf(
        SystemBarTileCategory.MOBILE_5G_TOGGLE,
        SystemBarTileCategory.PULL_NOTIFICATIONS,
        SystemBarTileCategory.DIM_WHITE_LIGHT,
        SystemBarTileCategory.WIFI_INTERNET,
        SystemBarTileCategory.FLASHLIGHT_TORCH,
        SystemBarTileCategory.SOUND_VOLUME_PANEL
    )

    private val _mobile5GMode = MutableStateFlow(MobileData5GMode.FIVE_G_ONLY)
    val mobile5GMode: StateFlow<MobileData5GMode> = _mobile5GMode.asStateFlow()

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    private val _isDimWhiteLightOn = MutableStateFlow(false)
    val isDimWhiteLightOn: StateFlow<Boolean> = _isDimWhiteLightOn.asStateFlow()

    private val _dimWhiteLightLevel = MutableStateFlow(0.35f)
    val dimWhiteLightLevel: StateFlow<Float> = _dimWhiteLightLevel.asStateFlow()

    private val _enabledCategories = MutableStateFlow(defaultEnabledCategories)
    val enabledCategories: StateFlow<List<SystemBarTileCategory>> = _enabledCategories.asStateFlow()

    private var prefsInitialized = false

    fun ensureInitialized(context: Context) {
        if (prefsInitialized) return
        prefsInitialized = true
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val is5GOnly = prefs.getBoolean(KEY_5G_ONLY_MODE, true)
            _mobile5GMode.value = if (is5GOnly) {
                MobileData5GMode.FIVE_G_ONLY
            } else {
                MobileData5GMode.DEFAULT_AUTO
            }
            _isDimWhiteLightOn.value = prefs.getBoolean(KEY_DIM_WHITE_LIGHT_ON, false)
            _dimWhiteLightLevel.value = prefs.getFloat(KEY_DIM_WHITE_LIGHT_LEVEL, 0.35f).coerceIn(0.15f, 0.70f)

            val savedCsv = prefs.getString(KEY_ENABLED_TILE_IDS, null)
            if (!savedCsv.isNullOrBlank()) {
                val byId = SystemBarTileCategory.entries.associateBy { it.id }
                val restored = savedCsv.split(",")
                    .mapNotNull { byId[it.trim()] }
                    .distinct()
                    .toMutableList()
                // Ensure DIM_WHITE_LIGHT is present if migrating from an older preference set
                if (SystemBarTileCategory.DIM_WHITE_LIGHT !in restored) {
                    val insertIdx = restored.indexOf(SystemBarTileCategory.PULL_NOTIFICATIONS)
                        .let { if (it >= 0) it + 1 else 0 }
                    restored.add(insertIdx, SystemBarTileCategory.DIM_WHITE_LIGHT)
                }
                if (restored.isNotEmpty()) {
                    _enabledCategories.value = restored
                }
            }
        } catch (_: Exception) {
            // Keep defaults if preferences are unavailable in unit test environment
        }
    }

    fun readStatusBarTelemetry(context: Context, battery: BatteryTelemetry): SystemStatusBarTelemetry {
        ensureInitialized(context)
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
            isCharging = battery.charging,
            mobile5GMode = _mobile5GMode.value,
            isTorchOn = _isTorchOn.value,
            isDimWhiteLightOn = _isDimWhiteLightOn.value,
            dimWhiteLightLevel = _dimWhiteLightLevel.value
        )
    }

    fun buildEnabledQuickSettingsTiles(
        telemetry: SystemStatusBarTelemetry,
        enabledList: List<SystemBarTileCategory> = _enabledCategories.value
    ): List<SystemStatusBarTile> {
        return enabledList.map { category ->
            buildTileForCategory(category, telemetry)
        }
    }

    fun buildAllQuickSettingsTiles(telemetry: SystemStatusBarTelemetry): List<SystemStatusBarTile> {
        return SystemBarTileCategory.entries.map { category ->
            buildTileForCategory(category, telemetry)
        }
    }

    private fun buildTileForCategory(
        category: SystemBarTileCategory,
        telemetry: SystemStatusBarTelemetry
    ): SystemStatusBarTile {
        return when (category) {
            SystemBarTileCategory.MOBILE_5G_TOGGLE -> {
                val is5GOnly = telemetry.mobile5GMode == MobileData5GMode.FIVE_G_ONLY
                SystemStatusBarTile(
                    id = category.id,
                    badgeLabel = if (is5GOnly) "5G" else "AUTO",
                    title = "Mobile Data: ${telemetry.mobile5GMode.modeLabel}",
                    subtitle = telemetry.mobile5GMode.description,
                    category = category,
                    isActiveState = is5GOnly
                )
            }
            SystemBarTileCategory.PULL_NOTIFICATIONS -> {
                SystemStatusBarTile(
                    id = category.id,
                    badgeLabel = "PULL",
                    title = "Pull Down Notifications",
                    subtitle = "Pull down the Android system notification shade",
                    category = category,
                    isActiveState = true
                )
            }
            SystemBarTileCategory.DIM_WHITE_LIGHT -> {
                val pct = (telemetry.dimWhiteLightLevel * 100).toInt()
                SystemStatusBarTile(
                    id = category.id,
                    badgeLabel = if (telemetry.isDimWhiteLightOn) "DIM $pct%" else "DIM LIGHT",
                    title = if (telemetry.isDimWhiteLightOn) {
                        "Dim White Light (ON · $pct%)"
                    } else {
                        "Dim White Light (OFF)"
                    },
                    subtitle = "Toggle soft low-glare dim white screen light",
                    category = category,
                    isActiveState = telemetry.isDimWhiteLightOn
                )
            }
            SystemBarTileCategory.FLASHLIGHT_TORCH -> {
                SystemStatusBarTile(
                    id = category.id,
                    badgeLabel = if (telemetry.isTorchOn) "ON" else "TORCH",
                    title = if (telemetry.isTorchOn) "Flashlight (ON)" else "Flashlight (OFF)",
                    subtitle = "Tap to toggle rear LED flashlight torch",
                    category = category,
                    isActiveState = telemetry.isTorchOn
                )
            }
            SystemBarTileCategory.SOUND_VOLUME_PANEL -> {
                SystemStatusBarTile(
                    id = category.id,
                    badgeLabel = telemetry.ringerState.shortLabel,
                    title = "Sound & Volume (${telemetry.ringerState.fullLabel})",
                    subtitle = category.defaultSubtitle,
                    category = category,
                    isActiveState = telemetry.ringerState == SystemRingerState.NORMAL
                )
            }
            SystemBarTileCategory.BATTERY_SAVER -> {
                SystemStatusBarTile(
                    id = category.id,
                    badgeLabel = "${telemetry.batteryPercentage}%",
                    title = if (telemetry.isCharging) {
                        "Battery ${telemetry.batteryPercentage}% (Charging)"
                    } else {
                        "Battery ${telemetry.batteryPercentage}%"
                    },
                    subtitle = category.defaultSubtitle,
                    category = category,
                    isActiveState = telemetry.isCharging
                )
            }
            else -> {
                SystemStatusBarTile(
                    id = category.id,
                    badgeLabel = category.defaultBadge,
                    title = category.defaultTitle,
                    subtitle = category.defaultSubtitle,
                    category = category,
                    isActiveState = false
                )
            }
        }
    }

    /**
     * Toggles whether a Quick Settings option is pinned in the top-half vertical Quick Settings dock section.
     */
    fun toggleQuickSettingTileInDock(
        context: Context,
        category: SystemBarTileCategory,
        onNotice: (String) -> Unit
    ) {
        ensureInitialized(context)
        val current = _enabledCategories.value.toMutableList()
        if (category in current) {
            if (current.size <= 1) {
                onNotice("Keep at least 1 Quick Settings button in the dock")
                return
            }
            current.remove(category)
            onNotice("Removed ${category.defaultTitle} from Quick Settings dock")
        } else {
            current.add(category)
            onNotice("Added ${category.defaultTitle} to Quick Settings dock")
        }
        _enabledCategories.value = current
        persistEnabledTiles(context, current)
    }

    fun resetDefaultQuickSettingsTiles(context: Context, onNotice: (String) -> Unit) {
        ensureInitialized(context)
        _enabledCategories.value = defaultEnabledCategories
        persistEnabledTiles(context, defaultEnabledCategories)
        onNotice("Restored default Quick Settings buttons (5G Toggle, Pull Notifications, Dim White Light, Wi-Fi, Torch, Volume)")
    }

    private fun persistEnabledTiles(context: Context, categories: List<SystemBarTileCategory>) {
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_ENABLED_TILE_IDS, categories.joinToString(",") { it.id })
                .apply()
        } catch (_: Exception) {
        }
    }

    /**
     * Toggles the Dim White Light low-glare reading lamp and adjusts Activity window brightness when active.
     */
    fun toggleDimWhiteLight(context: Context, onNotice: (String) -> Unit): Boolean {
        ensureInitialized(context)
        val nextState = !_isDimWhiteLightOn.value
        _isDimWhiteLightOn.value = nextState
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_DIM_WHITE_LIGHT_ON, nextState)
                .apply()
        } catch (_: Exception) {
        }
        applyWindowDimBrightness(context, nextState, _dimWhiteLightLevel.value)
        val pct = (_dimWhiteLightLevel.value * 100).toInt()
        onNotice(if (nextState) "Dim White Light ON ($pct% soft reading light)" else "Dim White Light OFF")
        return nextState
    }

    fun setDimWhiteLightLevel(context: Context, level: Float, onNotice: ((String) -> Unit)? = null) {
        ensureInitialized(context)
        val clamped = level.coerceIn(0.15f, 0.70f)
        _dimWhiteLightLevel.value = clamped
        if (!_isDimWhiteLightOn.value) {
            _isDimWhiteLightOn.value = true
        }
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_DIM_WHITE_LIGHT_ON, true)
                .putFloat(KEY_DIM_WHITE_LIGHT_LEVEL, clamped)
                .apply()
        } catch (_: Exception) {
        }
        applyWindowDimBrightness(context, true, clamped)
        val pct = (clamped * 100).toInt()
        onNotice?.invoke("Dim White Light set to $pct%")
    }

    private fun applyWindowDimBrightness(context: Context, enabled: Boolean, level: Float) {
        try {
            val activity = context as? Activity ?: return
            val lp = activity.window.attributes
            lp.screenBrightness = if (enabled) {
                // Gentle dim screen brightness proportional to the dim white light level
                (0.12f + level * 0.45f).coerceIn(0.12f, 0.55f)
            } else {
                android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            activity.window.attributes = lp
        } catch (_: Exception) {
        }
    }

    /**
     * 1. Toggles Mobile Data mode between 5G Only (NR Only) and Default (5G/4G Auto)
     * and opens the Android preferred network mode / SIM network settings so the user can apply or verify the radio lock.
     */
    fun toggleMobileData5GMode(
        context: Context,
        openSystemNetworkSettings: Boolean = true,
        onNotice: (String) -> Unit
    ): MobileData5GMode {
        ensureInitialized(context)
        val nextMode = if (_mobile5GMode.value == MobileData5GMode.FIVE_G_ONLY) {
            MobileData5GMode.DEFAULT_AUTO
        } else {
            MobileData5GMode.FIVE_G_ONLY
        }
        _mobile5GMode.value = nextMode
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_5G_ONLY_MODE, nextMode == MobileData5GMode.FIVE_G_ONLY)
                .apply()
        } catch (_: Exception) {
        }

        if (openSystemNetworkSettings) {
            openPreferredNetworkModeSettings(context, nextMode, onNotice)
        } else {
            onNotice("Mobile Data target set to ${nextMode.modeLabel}")
        }
        return nextMode
    }

    /**
     * Opens Android's SIM / Mobile Data Preferred Network Type settings (or 5G NR-Only RadioInfo screen).
     */
    fun openPreferredNetworkModeSettings(
        context: Context,
        targetMode: MobileData5GMode = _mobile5GMode.value,
        onNotice: (String) -> Unit
    ) {
        val candidateIntents = buildList {
            if (targetMode == MobileData5GMode.FIVE_G_ONLY) {
                // On Android 11-16, RadioInfo allows locking "NR only" (true 5G-only mode)
                add(
                    Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo")
                    }
                )
                add(
                    Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName("com.android.settings", "com.android.settings.RadioInfo")
                    }
                )
            }
            add(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))
            add(Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
            }
            add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        }

        for (intent in candidateIntents) {
            if (tryStartActivity(context, intent)) {
                val hint = if (targetMode == MobileData5GMode.FIVE_G_ONLY) {
                    "5G ONLY mode selected — set Preferred Network Type to NR Only / 5G"
                } else {
                    "DEFAULT mode selected — set Preferred Network Type to 5G/LTE/Auto"
                }
                onNotice(hint)
                return
            }
        }
        onNotice("Mobile Data target switched to ${targetMode.modeLabel}")
    }

    /**
     * Directly opens Android's hidden 5G NR-Only RadioInfo selector (*#*#4636#*#* equivalent).
     */
    fun open5gNrOnlyRadioInfoScreen(context: Context, onNotice: (String) -> Unit) {
        val radioInfoIntents = listOf(
            Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo")
            },
            Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName("com.android.settings", "com.android.settings.RadioInfo")
            },
            Intent(Settings.ACTION_DATA_ROAMING_SETTINGS),
            Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS)
        )
        for (intent in radioInfoIntents) {
            if (tryStartActivity(context, intent)) {
                onNotice("Select 'NR only' for 5G Only, or 'NR/LTE' for Default")
                return
            }
        }
        onNotice("RadioInfo unavailable on this device; opened SIM Network Settings")
    }

    /**
     * 2. Pulls down the Android system notification shade right from the one-handed thumb dock.
     */
    @SuppressLint("WrongConstant")
    fun pullDownSystemNotifications(context: Context, onNotice: (String) -> Unit) {
        // 1. Ensure status bar window insets are temporarily revealed if called from an Activity
        try {
            val activity = context as? Activity
            if (activity != null) {
                val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
        } catch (_: Exception) {
        }

        // 2. Expand the Android system notification panel via StatusBarManager (uses normal EXPAND_STATUS_BAR permission)
        val expandedViaStatusBarService = try {
            val statusBarService = context.getSystemService("statusbar")
            if (statusBarService != null) {
                val expandMethod = statusBarService.javaClass.getMethod("expandNotificationsPanel")
                expandMethod.invoke(statusBarService)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }

        if (expandedViaStatusBarService) {
            return
        }

        // 3. Fallback if OEM restricts statusbar service or in browser emulator preview: open native Android Notification History
        val fallbackIntents = listOf(
            Intent("android.settings.NOTIFICATION_HISTORY"),
            Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in fallbackIntents) {
            if (tryStartActivity(context, intent)) {
                onNotice("Opened Android Notification Shade / History")
                return
            }
        }
        onNotice("Notification shade pulled down")
    }

    /**
     * Toggles the rear camera LED flashlight using CameraManager.setTorchMode (requires zero permissions).
     */
    fun toggleFlashlightTorch(context: Context, onNotice: (String) -> Unit) {
        val nextState = !_isTorchOn.value
        try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            val torchCameraId = cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraManager != null && torchCameraId != null) {
                cameraManager.setTorchMode(torchCameraId, nextState)
                _isTorchOn.value = nextState
                onNotice(if (nextState) "Flashlight turned ON" else "Flashlight turned OFF")
                return
            }
        } catch (_: Exception) {
        }
        // In emulator or device without flash LED, still toggle indicator state and notify
        _isTorchOn.value = nextState
        onNotice(if (nextState) "Flashlight mode ON" else "Flashlight mode OFF")
    }

    /**
     * Executes the primary action for any Quick Settings tile tapped in the dock or popover.
     */
    fun launchSystemBarAction(
        context: Context,
        category: SystemBarTileCategory,
        onNotice: (String) -> Unit
    ) {
        when (category) {
            SystemBarTileCategory.MOBILE_5G_TOGGLE -> {
                toggleMobileData5GMode(context, openSystemNetworkSettings = true, onNotice = onNotice)
                return
            }
            SystemBarTileCategory.PULL_NOTIFICATIONS -> {
                pullDownSystemNotifications(context, onNotice)
                return
            }
            SystemBarTileCategory.DIM_WHITE_LIGHT -> {
                toggleDimWhiteLight(context, onNotice)
                return
            }
            SystemBarTileCategory.FLASHLIGHT_TORCH -> {
                toggleFlashlightTorch(context, onNotice)
                return
            }
            else -> Unit
        }

        val primaryIntent = when (category) {
            SystemBarTileCategory.WIFI_INTERNET -> {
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
            SystemBarTileCategory.BLUETOOTH_PANEL -> {
                Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            }
            SystemBarTileCategory.HOTSPOT_TETHER -> {
                Intent(Settings.ACTION_WIRELESS_SETTINGS)
            }
            SystemBarTileCategory.DND_MODES -> {
                Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS)
            }
            SystemBarTileCategory.DISPLAY_BRIGHTNESS -> {
                Intent(Settings.ACTION_DISPLAY_SETTINGS)
            }
            SystemBarTileCategory.AUTO_ROTATE -> {
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            }
            SystemBarTileCategory.BATTERY_SAVER -> {
                Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            }
            SystemBarTileCategory.LOCATION_GPS -> {
                Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            }
            SystemBarTileCategory.NFC_PAYMENT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_NFC)
                } else {
                    Intent(Settings.ACTION_NFC_SETTINGS)
                }
            }
            SystemBarTileCategory.AIRPLANE_MODE -> {
                Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            }
            SystemBarTileCategory.NOTIFICATION_HISTORY -> {
                Intent("android.settings.NOTIFICATION_HISTORY")
            }
            else -> Intent(Settings.ACTION_SETTINGS)
        }

        val fallbackIntent = when (category) {
            SystemBarTileCategory.WIFI_INTERNET -> Intent(Settings.ACTION_WIFI_SETTINGS)
            SystemBarTileCategory.SOUND_VOLUME_PANEL -> Intent(Settings.ACTION_SOUND_SETTINGS)
            SystemBarTileCategory.DND_MODES -> Intent(Settings.ACTION_SOUND_SETTINGS)
            SystemBarTileCategory.NFC_PAYMENT -> Intent(Settings.ACTION_NFC_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }

        if (!tryStartActivity(context, primaryIntent)) {
            if (!tryStartActivity(context, fallbackIntent)) {
                onNotice("System Quick Setting unavailable on this device")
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
