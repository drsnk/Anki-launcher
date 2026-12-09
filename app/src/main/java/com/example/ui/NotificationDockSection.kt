package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DockSide
import com.example.data.MobileData5GMode
import com.example.data.SystemBarTileCategory
import com.example.data.SystemRingerState
import com.example.data.SystemStatusBarTelemetry
import com.example.data.SystemStatusBarTile
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.NeuPalette
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised

/**
 * Home Screen Quick Settings Section (moved out of the vertical menubar/dock onto the Home Screen).
 * Features:
 * 1. Prominent Button #1: Toggle Mobile Data between 5G Only ("5G ONLY") and Default ("DEFAULT").
 * 2. Prominent Button #2: Pull Down System Notifications ("PULL SHADE").
 * 3. Custom Quick Settings tiles row + "+ More / Customize" button to add or remove options as needed.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeQuickSettingsSection(
    statusBarTelemetry: SystemStatusBarTelemetry,
    systemBarTiles: List<SystemStatusBarTile>,
    onQuickLaunchSystemTile: (SystemBarTileCategory) -> Unit,
    onOpenQuickSettingsCustomizer: (selectedTileId: String?) -> Unit,
    onOpenDimWhiteLightPopover: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val is5GOnly = statusBarTelemetry.mobile5GMode == MobileData5GMode.FIVE_G_ONLY

    val extraTiles = systemBarTiles.filter {
        it.category != SystemBarTileCategory.MOBILE_5G_TOGGLE &&
            it.category != SystemBarTileCategory.PULL_NOTIFICATIONS
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .neuRaised(
                palette = palette,
                cornerRadius = 20.dp,
                elevation = 4.dp,
                ecoMode = ecoMode
            )
            .padding(12.dp)
            .testTag("home_quick_settings_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Primary Dual Action Row:
        // 1. Mobile Data 5G Only <-> Default Toggle Button
        // 2. Pull Down Notifications Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // (1) 5G ONLY <-> DEFAULT Mobile Data Toggle Button
            val modeAccent = if (is5GOnly) palette.primary else palette.secondary
            val modeMod = if (is5GOnly) {
                Modifier.neuPressed(
                    palette = palette,
                    cornerRadius = 14.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary
                )
            } else {
                Modifier.neuRaised(
                    palette = palette,
                    cornerRadius = 14.dp,
                    elevation = 3.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.secondary.copy(alpha = 0.65f)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .then(modeMod)
                    .combinedClickable(
                        onClick = { onQuickLaunchSystemTile(SystemBarTileCategory.MOBILE_5G_TOGGLE) },
                        onLongClick = { onOpenQuickSettingsCustomizer(SystemBarTileCategory.MOBILE_5G_TOGGLE.id) }
                    )
                    .padding(horizontal = 10.dp, vertical = 9.dp)
                    .testTag("qs_home_5g_toggle_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .neuPressed(palette = palette, cornerRadius = 9.dp, ecoMode = ecoMode),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (is5GOnly) Icons.Outlined.CellTower else Icons.Outlined.SignalCellularAlt,
                        contentDescription = "Toggle mobile data between 5G Only and Default",
                        tint = modeAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (is5GOnly) "5G ONLY" else "DEFAULT",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = modeAccent,
                        maxLines = 1
                    )
                    Text(
                        text = if (is5GOnly) "NR Only" else "5G/Auto",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // (2) Pull Down Notifications Button
            Row(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .neuRaised(
                        palette = palette,
                        cornerRadius = 14.dp,
                        elevation = 3.dp,
                        ecoMode = ecoMode,
                        accentBorder = palette.secondary.copy(alpha = 0.6f)
                    )
                    .combinedClickable(
                        onClick = { onQuickLaunchSystemTile(SystemBarTileCategory.PULL_NOTIFICATIONS) },
                        onLongClick = { onOpenQuickSettingsCustomizer(SystemBarTileCategory.PULL_NOTIFICATIONS.id) }
                    )
                    .padding(horizontal = 10.dp, vertical = 9.dp)
                    .testTag("qs_home_pull_notifications_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .neuPressed(palette = palette, cornerRadius = 9.dp, ecoMode = ecoMode),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = "Pull down notifications",
                            tint = palette.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = palette.secondary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PULL SHADE",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = "Notifications",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Compact Scrollable Quick Settings Chips Row + Inline "+ Add" Button (no section name header)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            extraTiles.forEach { tile ->
                val accentColor = tileAccentColor(tile.category, palette)
                val tileMod = if (tile.isActiveState) {
                    Modifier.neuPressed(
                        palette = palette,
                        cornerRadius = 12.dp,
                        ecoMode = ecoMode,
                        accentBorder = accentColor
                    )
                } else {
                    Modifier.neuRaised(
                        palette = palette,
                        cornerRadius = 12.dp,
                        elevation = 2.dp,
                        ecoMode = ecoMode,
                        accentBorder = accentColor.copy(alpha = 0.45f)
                    )
                }

                Row(
                    modifier = Modifier
                        .then(tileMod)
                        .combinedClickable(
                            onClick = { onQuickLaunchSystemTile(tile.category) },
                            onLongClick = {
                                if (tile.category == SystemBarTileCategory.DIM_WHITE_LIGHT) {
                                    onOpenDimWhiteLightPopover()
                                } else {
                                    onOpenQuickSettingsCustomizer(tile.id)
                                }
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("home_qs_tile_${tile.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = tileIcon(tile.category, statusBarTelemetry),
                        contentDescription = tile.title,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = tile.badgeLabel,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = palette.textPrimary
                    )
                }
            }

            // Inline "+ Add / Customize" Chip at the end of the Quick Settings strip
            Row(
                modifier = Modifier
                    .neuPressed(
                        palette = palette,
                        cornerRadius = 12.dp,
                        ecoMode = ecoMode,
                        accentBorder = palette.primary.copy(alpha = 0.45f)
                    )
                    .clickable { onOpenQuickSettingsCustomizer(null) }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("qs_home_add_more_options_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = "Add more Quick Settings options",
                    tint = palette.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "ADD",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = palette.primary
                )
            }
        }
    }
}

/**
 * Floating Neuromorphic Quick Settings Hub & Customization Modal.
 * Allows:
 * 1. Toggling Mobile Data between 5G Only (NR Only) and Default (5G/4G Auto) + opening direct 5G RadioInfo selector.
 * 2. Pulling down system notifications.
 * 3. Adding or removing extra Quick Settings options onto the Home Screen Quick Settings section.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotificationDockPopover(
    statusBarTelemetry: SystemStatusBarTelemetry,
    allQuickSettingsTiles: List<SystemStatusBarTile>,
    enabledCategories: Set<SystemBarTileCategory>,
    selectedTileId: String?,
    dockSide: DockSide,
    onDismiss: () -> Unit,
    onLaunchSystemTile: (SystemBarTileCategory) -> Unit,
    onOpenDimWhiteLightPopover: () -> Unit,
    onToggleTileInDock: (SystemBarTileCategory) -> Unit,
    onOpen5gRadioInfo: () -> Unit,
    onResetDefaultTiles: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val is5GOnly = statusBarTelemetry.mobile5GMode == MobileData5GMode.FIVE_G_ONLY

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .neuRaised(
                    palette = palette,
                    cornerRadius = 24.dp,
                    elevation = 8.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary
                )
                .clickable(enabled = false) {}
                .padding(18.dp)
                .testTag("notification_dock_popover"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HOME QUICK SETTINGS OPTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )
                    Text(
                        text = "${statusBarTelemetry.mobile5GMode.modeLabel} · ${enabledCategories.size} enabled",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .neuRaised(palette = palette, cornerRadius = 10.dp, elevation = 2.dp, ecoMode = ecoMode)
                            .clickable(onClick = onResetDefaultTiles)
                            .testTag("qs_popover_reset_defaults_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Restore default Quick Settings tiles",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .neuPressed(palette = palette, cornerRadius = 10.dp, ecoMode = ecoMode)
                            .clickable(onClick = onDismiss)
                            .testTag("notification_popover_close_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close Quick Settings popover",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Primary Dual Action Row:
            // 1. Mobile Data 5G Only <-> Default Toggle + RadioInfo
            // 2. Pull Down Notifications Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. 5G ONLY <-> DEFAULT Switch Card
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .then(
                            if (is5GOnly) {
                                Modifier.neuPressed(
                                    palette = palette,
                                    cornerRadius = 14.dp,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.primary
                                )
                            } else {
                                Modifier.neuRaised(
                                    palette = palette,
                                    cornerRadius = 14.dp,
                                    elevation = 3.dp,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.secondary
                                )
                            }
                        )
                        .clickable { onLaunchSystemTile(SystemBarTileCategory.MOBILE_5G_TOGGLE) }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("qs_popover_5g_toggle_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CellTower,
                                contentDescription = null,
                                tint = if (is5GOnly) palette.primary else palette.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (is5GOnly) "5G ONLY" else "DEFAULT",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (is5GOnly) palette.primary else palette.secondary
                            )
                        }
                        Text(
                            text = if (is5GOnly) "Tap -> Default" else "Tap -> 5G Only",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }

                // 2. Pull Down Notifications Card
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .neuRaised(
                            palette = palette,
                            cornerRadius = 14.dp,
                            elevation = 3.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.secondary
                        )
                        .clickable { onLaunchSystemTile(SystemBarTileCategory.PULL_NOTIFICATIONS) }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("qs_popover_pull_notifications_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = palette.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "PULL SHADE",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = palette.secondary
                            )
                        }
                        Text(
                            text = "Expand Notifications",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            // Direct 5G NR-Only Radio Lock shortcut pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(
                        palette = palette,
                        cornerRadius = 12.dp,
                        ecoMode = ecoMode,
                        accentBorder = palette.primary.copy(alpha = 0.5f)
                    )
                    .clickable(onClick = onOpen5gRadioInfo)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("qs_popover_5g_radio_info_btn"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SignalCellularAlt,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Open 5G NR-Only Radio Lock (RadioInfo)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }

            Text(
                text = "TAP TO RUN · TAP '+ ADD / ✓ HOME' TO ADD OR REMOVE OPTIONS",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )

            // Scrollable list of all 15 Quick Settings options that can be added/removed from the Home Screen
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                allQuickSettingsTiles.forEach { tile ->
                    val isPinned = tile.category in enabledCategories
                    val isHighlighted = tile.id == selectedTileId
                    val accentColor = tileAccentColor(tile.category, palette)
                    val cardModifier = if (isHighlighted) {
                        Modifier.neuPressed(
                            palette = palette,
                            cornerRadius = 16.dp,
                            ecoMode = ecoMode,
                            accentBorder = accentColor
                        )
                    } else {
                        Modifier.neuRaised(
                            palette = palette,
                            cornerRadius = 16.dp,
                            elevation = 3.dp,
                            ecoMode = ecoMode
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(cardModifier)
                            .combinedClickable(
                                onClick = { onLaunchSystemTile(tile.category) },
                                onLongClick = {
                                    if (tile.category == SystemBarTileCategory.DIM_WHITE_LIGHT) {
                                        onOpenDimWhiteLightPopover()
                                    }
                                }
                            )
                            .padding(10.dp)
                            .testTag("notification_card_${tile.id}"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .neuPressed(
                                    palette = palette,
                                    cornerRadius = 10.dp,
                                    ecoMode = ecoMode
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tileIcon(tile.category, statusBarTelemetry),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = tile.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Toggle chip to Add or Remove this Quick Setting option on the Home Screen
                        val chipMod = if (isPinned) {
                            Modifier.neuPressed(
                                palette = palette,
                                cornerRadius = 10.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.primary
                            )
                        } else {
                            Modifier.neuRaised(
                                palette = palette,
                                cornerRadius = 10.dp,
                                elevation = 2.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.borderSubtle
                            )
                        }

                        Row(
                            modifier = Modifier
                                .then(chipMod)
                                .clickable { onToggleTileInDock(tile.category) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("qs_toggle_dock_pin_${tile.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Outlined.Check else Icons.Outlined.Add,
                                contentDescription = if (isPinned) "Remove from Home Quick Settings" else "Add to Home Quick Settings",
                                tint = if (isPinned) palette.primary else palette.textSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isPinned) "HOME" else "ADD",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (isPinned) palette.primary else palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clutter-free Dim White Light percentage selector popover.
 * Appears ONLY when the user holds (long-presses) the Dim White Light button,
 * and automatically closes as soon as a percentage is selected.
 */
@Composable
fun DimWhiteLightLevelPopover(
    currentLevel: Float,
    isDimWhiteLightOn: Boolean,
    onSelectLevel: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val percentageOptions = listOf(
        0.15f to "15%",
        0.25f to "25%",
        0.35f to "35%",
        0.50f to "50%",
        0.65f to "65%"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.76f))
            .clickable(onClick = onDismiss)
            .padding(24.dp)
            .testTag("dim_white_light_level_popover"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = 22.dp,
                    elevation = 7.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary
                )
                .clickable(enabled = false) {}
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DIM WHITE LIGHT LEVEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )
                    Text(
                        text = "Select brightness percentage",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .neuPressed(palette = palette, cornerRadius = 10.dp, ecoMode = ecoMode)
                        .clickable(onClick = onDismiss)
                        .testTag("dim_white_popover_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close Dim White Light percentage selector",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                percentageOptions.forEach { (level, label) ->
                    val isSelected = isDimWhiteLightOn && kotlin.math.abs(currentLevel - level) < 0.04f
                    val pillMod = if (isSelected) {
                        Modifier.neuPressed(
                            palette = palette,
                            cornerRadius = 12.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.primary
                        )
                    } else {
                        Modifier.neuRaised(
                            palette = palette,
                            cornerRadius = 12.dp,
                            elevation = 3.dp,
                            ecoMode = ecoMode
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .then(pillMod)
                            .clickable {
                                onSelectLevel(level)
                                onDismiss()
                            }
                            .padding(vertical = 11.dp)
                            .testTag("dim_white_popover_level_${(level * 100).toInt()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            color = if (isSelected) palette.primary else palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}

private fun ringerIcon(state: SystemRingerState): ImageVector {
    return when (state) {
        SystemRingerState.NORMAL -> Icons.Outlined.VolumeUp
        SystemRingerState.VIBRATE -> Icons.Outlined.Vibration
        SystemRingerState.SILENT -> Icons.Outlined.VolumeOff
    }
}

private fun tileIcon(
    category: SystemBarTileCategory,
    telemetry: SystemStatusBarTelemetry
): ImageVector {
    return when (category) {
        SystemBarTileCategory.MOBILE_5G_TOGGLE -> {
            if (telemetry.mobile5GMode == MobileData5GMode.FIVE_G_ONLY) {
                Icons.Outlined.CellTower
            } else {
                Icons.Outlined.SignalCellularAlt
            }
        }
        SystemBarTileCategory.PULL_NOTIFICATIONS -> Icons.Outlined.NotificationsActive
        SystemBarTileCategory.DIM_WHITE_LIGHT -> Icons.Outlined.BrightnessMedium
        SystemBarTileCategory.WIFI_INTERNET -> Icons.Outlined.Wifi
        SystemBarTileCategory.FLASHLIGHT_TORCH -> {
            if (telemetry.isTorchOn) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff
        }
        SystemBarTileCategory.SOUND_VOLUME_PANEL -> ringerIcon(telemetry.ringerState)
        SystemBarTileCategory.BLUETOOTH_PANEL -> Icons.Outlined.Bluetooth
        SystemBarTileCategory.HOTSPOT_TETHER -> Icons.Outlined.WifiTethering
        SystemBarTileCategory.DND_MODES -> Icons.Outlined.DoNotDisturbOn
        SystemBarTileCategory.DISPLAY_BRIGHTNESS -> Icons.Outlined.BrightnessMedium
        SystemBarTileCategory.AUTO_ROTATE -> Icons.Outlined.ScreenRotation
        SystemBarTileCategory.BATTERY_SAVER -> if (telemetry.isCharging) {
            Icons.Outlined.BatteryChargingFull
        } else {
            Icons.Outlined.BatteryStd
        }
        SystemBarTileCategory.LOCATION_GPS -> Icons.Outlined.LocationOn
        SystemBarTileCategory.NFC_PAYMENT -> Icons.Outlined.Nfc
        SystemBarTileCategory.AIRPLANE_MODE -> Icons.Outlined.AirplanemodeActive
        SystemBarTileCategory.NOTIFICATION_HISTORY -> Icons.Outlined.History
    }
}

private fun tileAccentColor(category: SystemBarTileCategory, palette: NeuPalette): Color {
    return when (category) {
        SystemBarTileCategory.MOBILE_5G_TOGGLE -> palette.primary
        SystemBarTileCategory.PULL_NOTIFICATIONS -> palette.secondary
        SystemBarTileCategory.DIM_WHITE_LIGHT -> palette.primary
        SystemBarTileCategory.WIFI_INTERNET -> palette.primary
        SystemBarTileCategory.FLASHLIGHT_TORCH -> palette.secondary
        SystemBarTileCategory.SOUND_VOLUME_PANEL -> palette.secondary
        SystemBarTileCategory.BLUETOOTH_PANEL -> palette.primary
        SystemBarTileCategory.HOTSPOT_TETHER -> palette.secondary
        SystemBarTileCategory.DND_MODES -> palette.primary
        SystemBarTileCategory.DISPLAY_BRIGHTNESS -> palette.primary
        SystemBarTileCategory.AUTO_ROTATE -> palette.secondary
        SystemBarTileCategory.BATTERY_SAVER -> palette.secondary
        SystemBarTileCategory.LOCATION_GPS -> palette.primary
        SystemBarTileCategory.NFC_PAYMENT -> palette.secondary
        SystemBarTileCategory.AIRPLANE_MODE -> palette.primary
        SystemBarTileCategory.NOTIFICATION_HISTORY -> palette.secondary
    }
}
