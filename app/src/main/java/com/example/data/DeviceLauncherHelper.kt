package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Process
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object DeviceLauncherHelper {

    private const val PREFS_NAME = "neu_anki_launcher_layout_prefs"
    private const val KEY_QUICK_LAUNCH_ITEMS = "quick_launch_items_metro_v2"
    private const val KEY_QUICK_LAUNCH_GRID_MODE = "quick_launch_grid_mode_v1"
    private const val KEY_RECENT_APP_IDS = "recent_app_ids_v1"
    private const val KEY_ANKI_DOCK_ORDER = "anki_dock_order_v1"
    private const val KEY_NAVIGATION_CONTROL_STYLE = "navigation_control_style_v1"
    private const val KEY_HOME_WHEEL_ACTION_MAP = "home_wheel_action_map_v1"
    private const val KEY_ANKI_WHEEL_ACTION_MAP = "anki_wheel_action_map_v1"

    val DEFAULT_ANKI_DOCK_ORDER = listOf(
        "ANKI_STUDIO",
        "ANKI_DECK",
        "ANKI_FLIP",
        "ANKI_NEW",
        "ANKI_PKG"
    )

    // Populated 6-column Metro UI default layout:
    // Row 0..1: [Phone 2x2 (cols 0..1)] [Browser 2x2 (cols 2..3)] [Calculator 1x1 (col 4, row 0)] [Wi-Fi 1x1 (col 5, row 0)]
    //           + [Calendar 1x1 (col 4, row 1)] [Settings 1x1 (col 5, row 1)] stacked flush right beside Browser 2x2!
    // Row 2..4: [Messages 3x3 (cols 0..2)] + [Clock 2x2 (cols 3..4, rows 2..3)] + [Contacts 1x1 (col 5, row 2)] [Battery 1x1 (col 5, row 3)]
    private val defaultQuickLaunchSeed = listOf(
        QuickLaunchAppItem("shortcut.phone", QuickLaunchIconSize.MEDIUM),
        QuickLaunchAppItem("shortcut.browser", QuickLaunchIconSize.MEDIUM),
        QuickLaunchAppItem("shortcut.calculator", QuickLaunchIconSize.SMALL),
        QuickLaunchAppItem("shortcut.wifi", QuickLaunchIconSize.SMALL),
        QuickLaunchAppItem("shortcut.calendar", QuickLaunchIconSize.SMALL),
        QuickLaunchAppItem("shortcut.settings", QuickLaunchIconSize.SMALL),
        QuickLaunchAppItem("shortcut.messages", QuickLaunchIconSize.XLARGE),
        QuickLaunchAppItem("shortcut.clock", QuickLaunchIconSize.MEDIUM),
        QuickLaunchAppItem("shortcut.contacts", QuickLaunchIconSize.SMALL),
        QuickLaunchAppItem("shortcut.battery", QuickLaunchIconSize.SMALL)
    )

    private val defaultRecentSeed = listOf(
        "shortcut.phone",
        "shortcut.browser",
        "shortcut.messages",
        "shortcut.clock",
        "shortcut.settings"
    )

    private val _quickLaunchItems = MutableStateFlow(defaultQuickLaunchSeed)
    val quickLaunchItems: StateFlow<List<QuickLaunchAppItem>> = _quickLaunchItems.asStateFlow()

    private val _quickLaunchGridMode = MutableStateFlow(QuickLaunchGridMode.ADAPTIVE_BENTO)
    val quickLaunchGridMode: StateFlow<QuickLaunchGridMode> = _quickLaunchGridMode.asStateFlow()

    private val _recentAppIds = MutableStateFlow(defaultRecentSeed)
    val recentAppIds: StateFlow<List<String>> = _recentAppIds.asStateFlow()

    private val _ankiDockOrder = MutableStateFlow(DEFAULT_ANKI_DOCK_ORDER)
    val ankiDockOrder: StateFlow<List<String>> = _ankiDockOrder.asStateFlow()

    private val _navigationControlStyle = MutableStateFlow(NavigationControlStyle.TACTILE_SIDE_WHEEL)
    val navigationControlStyle: StateFlow<NavigationControlStyle> = _navigationControlStyle.asStateFlow()

    private val _homeWheelActionMap = MutableStateFlow(WheelAction.defaultHomeMappings())
    val homeWheelActionMap: StateFlow<Map<WheelGestureSlot, WheelAction>> = _homeWheelActionMap.asStateFlow()

    private val _ankiWheelActionMap = MutableStateFlow(WheelAction.defaultAnkiMappings())
    val ankiWheelActionMap: StateFlow<Map<WheelGestureSlot, WheelAction>> = _ankiWheelActionMap.asStateFlow()

    @Volatile
    private var prefsInitialized = false

    @Volatile
    private var cachedLaunchableApps: List<LaunchableApp>? = null

    fun ensureInitialized(context: Context) {
        if (prefsInitialized) return
        synchronized(this) {
            if (prefsInitialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

            val rawItems = prefs.getString(KEY_QUICK_LAUNCH_ITEMS, null)
            if (!rawItems.isNullOrBlank()) {
                val parsed = rawItems.split(";")
                    .mapNotNull { entry ->
                        val parts = entry.split(":")
                        val appId = parts.getOrNull(0)?.trim().orEmpty()
                        if (appId.isBlank()) null
                        else QuickLaunchAppItem(
                            appId = appId,
                            size = QuickLaunchIconSize.fromCode(parts.getOrNull(1))
                        )
                    }
                if (parsed.isNotEmpty()) {
                    _quickLaunchItems.value = parsed
                }
            }

            val rawGridMode = prefs.getString(KEY_QUICK_LAUNCH_GRID_MODE, null)
            if (!rawGridMode.isNullOrBlank()) {
                _quickLaunchGridMode.value = QuickLaunchGridMode.fromCode(rawGridMode)
            }

            val rawRecents = prefs.getString(KEY_RECENT_APP_IDS, null)
            if (!rawRecents.isNullOrBlank()) {
                val parsedRecents = rawRecents.split(";").map { it.trim() }.filter { it.isNotEmpty() }
                if (parsedRecents.isNotEmpty()) {
                    _recentAppIds.value = parsedRecents
                }
            }

            val rawAnkiOrder = prefs.getString(KEY_ANKI_DOCK_ORDER, null)
            if (!rawAnkiOrder.isNullOrBlank()) {
                val parsedOrder = rawAnkiOrder.split(";").map { it.trim() }.filter { it in DEFAULT_ANKI_DOCK_ORDER }
                val completeOrder = (parsedOrder + DEFAULT_ANKI_DOCK_ORDER).distinct()
                _ankiDockOrder.value = completeOrder
            }

            val rawNavStyle = prefs.getString(KEY_NAVIGATION_CONTROL_STYLE, null)
            if (!rawNavStyle.isNullOrBlank()) {
                _navigationControlStyle.value = NavigationControlStyle.fromCode(rawNavStyle)
            }

            val rawHomeMap = prefs.getString(KEY_HOME_WHEEL_ACTION_MAP, null)
            if (!rawHomeMap.isNullOrBlank()) {
                _homeWheelActionMap.value = parseWheelActionMap(
                    raw = rawHomeMap,
                    fallback = WheelAction.defaultHomeMappings()
                )
            }

            val rawAnkiMap = prefs.getString(KEY_ANKI_WHEEL_ACTION_MAP, null)
            if (!rawAnkiMap.isNullOrBlank()) {
                _ankiWheelActionMap.value = parseWheelActionMap(
                    raw = rawAnkiMap,
                    fallback = WheelAction.defaultAnkiMappings()
                )
            }

            prefsInitialized = true
        }
    }

    private fun parseWheelActionMap(
        raw: String,
        fallback: Map<WheelGestureSlot, WheelAction>
    ): Map<WheelGestureSlot, WheelAction> {
        val result = fallback.toMutableMap()
        raw.split(";").forEach { entry ->
            val parts = entry.split(":")
            val slot = WheelGestureSlot.fromCode(parts.getOrNull(0)?.trim())
            val action = WheelAction.fromCode(parts.getOrNull(1)?.trim())
            if (slot != null && action != null) {
                result[slot] = action
            }
        }
        return result
    }

    private fun serializeWheelActionMap(map: Map<WheelGestureSlot, WheelAction>): String {
        return WheelGestureSlot.entries.joinToString(";") { slot ->
            val action = map[slot] ?: WheelAction.NONE
            "${slot.code}:${action.code}"
        }
    }

    fun setWheelGestureAction(
        context: Context,
        persona: WheelPersona,
        slot: WheelGestureSlot,
        action: WheelAction
    ) {
        when (persona) {
            WheelPersona.HOME -> {
                val updated = _homeWheelActionMap.value.toMutableMap().apply { put(slot, action) }
                _homeWheelActionMap.value = updated
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_HOME_WHEEL_ACTION_MAP, serializeWheelActionMap(updated))
                    .apply()
            }
            WheelPersona.ANKI -> {
                val updated = _ankiWheelActionMap.value.toMutableMap().apply { put(slot, action) }
                _ankiWheelActionMap.value = updated
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_ANKI_WHEEL_ACTION_MAP, serializeWheelActionMap(updated))
                    .apply()
            }
        }
    }

    fun resetWheelGestureActions(context: Context, persona: WheelPersona) {
        when (persona) {
            WheelPersona.HOME -> {
                val defaults = WheelAction.defaultHomeMappings()
                _homeWheelActionMap.value = defaults
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_HOME_WHEEL_ACTION_MAP, serializeWheelActionMap(defaults))
                    .apply()
            }
            WheelPersona.ANKI -> {
                val defaults = WheelAction.defaultAnkiMappings()
                _ankiWheelActionMap.value = defaults
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_ANKI_WHEEL_ACTION_MAP, serializeWheelActionMap(defaults))
                    .apply()
            }
        }
    }

    fun setNavigationControlStyle(context: Context, style: NavigationControlStyle) {
        _navigationControlStyle.value = style
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NAVIGATION_CONTROL_STYLE, style.code)
            .apply()
    }

    private fun saveQuickLaunchItems(context: Context, items: List<QuickLaunchAppItem>) {
        _quickLaunchItems.value = items
        val serialized = items.joinToString(";") { "${it.appId}:${it.size.code}" }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUICK_LAUNCH_ITEMS, serialized)
            .apply()
    }

    fun setQuickLaunchGridMode(context: Context, mode: QuickLaunchGridMode) {
        _quickLaunchGridMode.value = mode
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUICK_LAUNCH_GRID_MODE, mode.code)
            .apply()
    }

    fun resizeQuickLaunchApp(context: Context, appId: String, newSize: QuickLaunchIconSize) {
        val updated = _quickLaunchItems.value.map { item ->
            if (item.appId == appId) item.copy(size = newSize) else item
        }
        saveQuickLaunchItems(context, updated)
    }

    fun cycleQuickLaunchAppSize(context: Context, appId: String) {
        val sizes = QuickLaunchIconSize.entries
        val updated = _quickLaunchItems.value.map { item ->
            if (item.appId == appId) {
                val nextSize = sizes[(item.size.ordinal + 1) % sizes.size]
                item.copy(size = nextSize)
            } else {
                item
            }
        }
        saveQuickLaunchItems(context, updated)
    }

    fun moveQuickLaunchApp(context: Context, appId: String, delta: Int) {
        val current = _quickLaunchItems.value.toMutableList()
        val index = current.indexOfFirst { it.appId == appId }
        if (index < 0) return
        val targetIndex = (index + delta).coerceIn(0, current.lastIndex)
        if (targetIndex == index) return
        val item = current.removeAt(index)
        current.add(targetIndex, item)
        saveQuickLaunchItems(context, current)
    }

    fun moveQuickLaunchAppToIndex(context: Context, appId: String, targetIndex: Int) {
        val current = _quickLaunchItems.value.toMutableList()
        val fromIndex = current.indexOfFirst { it.appId == appId }
        if (fromIndex < 0) return
        val clampedTarget = targetIndex.coerceIn(0, current.lastIndex)
        if (fromIndex == clampedTarget) return
        val item = current.removeAt(fromIndex)
        current.add(clampedTarget, item)
        saveQuickLaunchItems(context, current)
    }

    fun swapQuickLaunchApps(context: Context, fromIndex: Int, toIndex: Int) {
        val current = _quickLaunchItems.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        saveQuickLaunchItems(context, current)
    }

    fun toggleAppInQuickLaunch(
        context: Context,
        appId: String,
        defaultSize: QuickLaunchIconSize = QuickLaunchIconSize.MEDIUM
    ) {
        val current = _quickLaunchItems.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.appId == appId }
        if (existingIdx >= 0) {
            if (current.size > 1) {
                current.removeAt(existingIdx)
            }
        } else {
            current.add(QuickLaunchAppItem(appId = appId, size = defaultSize))
        }
        saveQuickLaunchItems(context, current)
    }

    fun removeAppFromQuickLaunch(context: Context, appId: String) {
        val current = _quickLaunchItems.value.toMutableList()
        if (current.size <= 1) return
        val updated = current.filterNot { it.appId == appId }
        if (updated.isNotEmpty()) {
            saveQuickLaunchItems(context, updated)
        }
    }

    fun moveAnkiDockButton(context: Context, buttonId: String, delta: Int) {
        val current = _ankiDockOrder.value.toMutableList()
        val idx = current.indexOf(buttonId)
        if (idx < 0) return
        val targetIdx = (idx + delta).coerceIn(0, current.lastIndex)
        if (targetIdx == idx) return
        val item = current.removeAt(idx)
        current.add(targetIdx, item)
        _ankiDockOrder.value = current
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ANKI_DOCK_ORDER, current.joinToString(";"))
            .apply()
    }

    fun recordRecentAppLaunch(context: Context, appId: String) {
        val updated = (listOf(appId) + _recentAppIds.value.filterNot { it == appId }).take(8)
        _recentAppIds.value = updated
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECENT_APP_IDS, updated.joinToString(";"))
            .apply()
    }

    fun readBatteryTelemetry(context: Context): BatteryTelemetry {
        return BatteryTelemetry()
    }

    fun loadLaunchableApps(context: Context, forceRefresh: Boolean = false): List<LaunchableApp> {
        ensureInitialized(context)
        val existingCache = cachedLaunchableApps
        if (!forceRefresh && existingCache != null) {
            return existingCache
        }

        val pm = context.packageManager
        val selfPkg = context.packageName
        val discoveredByPackage = linkedMapOf<String, LaunchableApp>()

        // 1. Query LauncherApps (modern Android launcher API that returns badged/adaptive icons reliably)
        try {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            val activityList = launcherApps?.getActivityList(null, Process.myUserHandle()).orEmpty()
            for (activityInfo in activityList) {
                val component = activityInfo.componentName ?: continue
                val pkg = component.packageName
                if (pkg == selfPkg) continue
                val label = activityInfo.label?.toString()?.trim().orEmpty()
                if (label.isBlank()) continue

                val iconDrawable = try {
                    activityInfo.getIcon(0)
                } catch (_: Exception) {
                    null
                } ?: try {
                    pm.getApplicationIcon(pkg)
                } catch (_: Exception) {
                    null
                }

                val launchIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    this.component = component
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                }

                discoveredByPackage[pkg] = LaunchableApp(
                    id = "pkg.$pkg",
                    label = label,
                    category = inferCategory(label, pkg),
                    packageName = pkg,
                    icon = inferIconForApp(label, pkg),
                    fallbackIntent = launchIntent,
                    iconBitmap = drawableToImageBitmap(iconDrawable)
                )
            }
        } catch (_: Exception) {
            // Fall through to PackageManager queryIntentActivities
        }

        // 2. Also query PackageManager.queryIntentActivities to catch any apps not returned by LauncherApps
        try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
            for (info in resolveInfos) {
                val actInfo = info.activityInfo ?: continue
                val pkg = actInfo.packageName ?: continue
                if (pkg == selfPkg) continue
                val existing = discoveredByPackage[pkg]
                if (existing != null && existing.iconBitmap != null) continue

                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isBlank()) continue

                val iconDrawable = try {
                    info.loadIcon(pm)
                } catch (_: Exception) {
                    null
                } ?: try {
                    pm.getApplicationIcon(pkg)
                } catch (_: Exception) {
                    null
                }

                val launchIntent = pm.getLaunchIntentForPackage(pkg) ?: Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = ComponentName(pkg, actInfo.name)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }

                discoveredByPackage[pkg] = LaunchableApp(
                    id = "pkg.$pkg",
                    label = label,
                    category = inferCategory(label, pkg),
                    packageName = pkg,
                    icon = inferIconForApp(label, pkg),
                    fallbackIntent = launchIntent,
                    iconBitmap = drawableToImageBitmap(iconDrawable)
                )
            }
        } catch (_: Exception) {
            // Keep core shortcuts if PackageManager query is restricted
        }

        // 3. Build core shortcuts and resolve their real system app icons via PackageManager
        val rawCoreShortcuts = listOf(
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

        val discoveredList = discoveredByPackage.values.toList()
        val coreShortcuts = rawCoreShortcuts.map { shortcut ->
            val resolvedIcon = resolveShortcutIconBitmap(pm, shortcut, discoveredList)
            shortcut.copy(iconBitmap = resolvedIcon)
        }

        val existingLabels = coreShortcuts.map { it.label.lowercase() }.toSet()
        val uniqueDiscovered = discoveredList
            .distinctBy { it.id }
            .filter { it.label.lowercase() !in existingLabels }
            .sortedBy { it.label.lowercase() }

        val finalApps = coreShortcuts + uniqueDiscovered
        cachedLaunchableApps = finalApps
        return finalApps
    }

    private fun resolveShortcutIconBitmap(
        pm: PackageManager,
        shortcut: LaunchableApp,
        discoveredApps: List<LaunchableApp>
    ): ImageBitmap? {
        // First check if a discovered launcher app matches this core shortcut
        val matchingDiscovered = discoveredApps.firstOrNull { app ->
            val text = "${app.label} ${app.packageName.orEmpty()}".lowercase()
            when (shortcut.id) {
                "shortcut.phone" -> "dialer" in text || "phone" in text || "telecom" in text
                "shortcut.browser" -> "chrome" in text || "browser" in text || "firefox" in text || "webview" in text
                "shortcut.messages" -> "mms" in text || "message" in text || "messaging" in text
                "shortcut.clock" -> "deskclock" in text || "clock" in text || "alarm" in text
                "shortcut.settings" -> app.packageName == "com.android.settings" || app.label.equals("Settings", ignoreCase = true)
                "shortcut.calendar" -> "calendar" in text
                "shortcut.contacts" -> "contacts" in text
                "shortcut.calculator" -> "calculator" in text || "calc" in text
                else -> false
            }
        }
        if (matchingDiscovered?.iconBitmap != null) {
            return matchingDiscovered.iconBitmap
        }

        // Next try resolving the fallback intent's default activity icon via PackageManager
        return try {
            val resolved = pm.resolveActivity(shortcut.fallbackIntent, 0)
            val drawable = resolved?.loadIcon(pm)
            drawableToImageBitmap(drawable)
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToImageBitmap(drawable: Drawable?, targetSizePx: Int = 112): ImageBitmap? {
        if (drawable == null) return null
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
                return drawable.bitmap.asImageBitmap()
            }
            val width = drawable.intrinsicWidth.takeIf { it in 1..256 } ?: targetSizePx
            val height = drawable.intrinsicHeight.takeIf { it in 1..256 } ?: targetSizePx
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    fun launchApp(context: Context, app: LaunchableApp, onFallbackNotice: (String) -> Unit) {
        recordRecentAppLaunch(context, app.id)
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
