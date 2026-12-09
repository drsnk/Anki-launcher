package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Bedtime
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
import androidx.compose.material.icons.outlined.OpenInNew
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DockShapeStyle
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
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Streamlined, compact Home Screen Quick Settings Bar:
 * - Follows uniform theme geometry ([dockShapeStyle]: Circular Pill vs Rectangular Square).
 * - Compact button dimensions so it sits cleanly in the one-handed thumb zone without visual bulk.
 * - Tap-to-Toggle: Single tap immediately toggles or cycles the tile state in-app.
 * - Hold-to-Tweak: Holding (long-pressing) any button opens a compact, dock-side anchored tweak popover
 *   with minor settings and secondary functions for that specific tile.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeQuickSettingsSection(
    statusBarTelemetry: SystemStatusBarTelemetry,
    systemBarTiles: List<SystemStatusBarTile>,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    onQuickLaunchSystemTile: (SystemBarTileCategory) -> Unit,
    onHoldTileForTweak: (SystemBarTileCategory) -> Unit = {},
    onOpenQuickSettingsCustomizer: (selectedTileId: String?) -> Unit,
    onOpenDimWhiteLightPopover: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val is5GOnly = statusBarTelemetry.mobile5GMode == MobileData5GMode.FIVE_G_ONLY
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL

    val sectionRadius = if (isCircular) 20.dp else 6.dp
    val primaryButtonRadius = if (isCircular) 50.dp else 4.dp
    val iconWellRadius = if (isCircular) 50.dp else 3.dp
    val chipRadius = if (isCircular) 50.dp else 4.dp

    val isExtraDimOn = statusBarTelemetry.isExtraDimNightModeOn
    val extraTiles = systemBarTiles.filter {
        it.category != SystemBarTileCategory.MOBILE_5G_TOGGLE &&
            it.category != SystemBarTileCategory.PULL_NOTIFICATIONS &&
            it.category != SystemBarTileCategory.EXTRA_DIM_NIGHT_MODE
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .neuRaised(
                palette = palette,
                cornerRadius = sectionRadius,
                elevation = 3.dp,
                ecoMode = ecoMode
            )
            .padding(horizontal = 9.dp, vertical = 8.dp)
            .testTag("home_quick_settings_section"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Streamlined Primary Dual Row:
        // 1. Mobile Data 5G Only <-> Default Instant Toggle (Hold for 5G RadioInfo & Network Mode Tweaks)
        // 2. Pull Down Notifications Shade (Hold for Notification History & Shade Tweaks)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // (1) Compact 5G ONLY <-> DEFAULT Toggle Button
            val modeAccent = if (is5GOnly) palette.primary else palette.secondary
            val modeMod = if (is5GOnly) {
                Modifier.neuPressed(
                    palette = palette,
                    cornerRadius = primaryButtonRadius,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary
                )
            } else {
                Modifier.neuRaised(
                    palette = palette,
                    cornerRadius = primaryButtonRadius,
                    elevation = 2.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.secondary.copy(alpha = 0.6f)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .then(modeMod)
                    .combinedClickable(
                        onClick = { onQuickLaunchSystemTile(SystemBarTileCategory.MOBILE_5G_TOGGLE) },
                        onLongClick = { onHoldTileForTweak(SystemBarTileCategory.MOBILE_5G_TOGGLE) }
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("qs_home_5g_toggle_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .neuPressed(palette = palette, cornerRadius = iconWellRadius, ecoMode = ecoMode),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (is5GOnly) Icons.Outlined.CellTower else Icons.Outlined.SignalCellularAlt,
                        contentDescription = "Toggle mobile data between 5G Only and Default",
                        tint = modeAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Text(
                    text = if (is5GOnly) "5G ONLY" else "DEFAULT",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = modeAccent,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = if (is5GOnly) "NR" else "AUTO",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 8.5.sp,
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }

            // (2) Compact Pull Down Notifications Button
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .neuRaised(
                        palette = palette,
                        cornerRadius = primaryButtonRadius,
                        elevation = 2.dp,
                        ecoMode = ecoMode,
                        accentBorder = palette.secondary.copy(alpha = 0.55f)
                    )
                    .combinedClickable(
                        onClick = { onQuickLaunchSystemTile(SystemBarTileCategory.PULL_NOTIFICATIONS) },
                        onLongClick = { onHoldTileForTweak(SystemBarTileCategory.PULL_NOTIFICATIONS) }
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("qs_home_pull_notifications_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .neuPressed(palette = palette, cornerRadius = iconWellRadius, ecoMode = ecoMode),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = "Pull down notifications",
                        tint = palette.secondary,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Text(
                    text = "SHADE",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = palette.secondary,
                    modifier = Modifier.size(13.dp)
                )
            }

            // (3) Compact Night / Reading Mode ("EXTRA DIM") Intent-Driven Toggle Button
            val extraDimMod = if (isExtraDimOn) {
                Modifier.neuPressed(
                    palette = palette,
                    cornerRadius = primaryButtonRadius,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary
                )
            } else {
                Modifier.neuRaised(
                    palette = palette,
                    cornerRadius = primaryButtonRadius,
                    elevation = 2.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary.copy(alpha = 0.55f)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .then(extraDimMod)
                    .combinedClickable(
                        onClick = { onQuickLaunchSystemTile(SystemBarTileCategory.EXTRA_DIM_NIGHT_MODE) },
                        onLongClick = { onHoldTileForTweak(SystemBarTileCategory.EXTRA_DIM_NIGHT_MODE) }
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("qs_home_extra_dim_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .neuPressed(palette = palette, cornerRadius = iconWellRadius, ecoMode = ecoMode),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bedtime,
                        contentDescription = "Night and Reading Mode Extra Dim toggle",
                        tint = if (isExtraDimOn) palette.primary else palette.secondary,
                        modifier = Modifier.size(13.dp)
                    )
                }

                Text(
                    text = if (isExtraDimOn) "EXTRA DIM" else "NIGHT DIM",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = if (isExtraDimOn) palette.primary else palette.textPrimary,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Compact Scrollable Quick Settings Chips Row (Tap = Toggle, Hold = Minor Tweak Popover)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            extraTiles.forEach { tile ->
                val accentColor = tileAccentColor(tile.category, palette)
                val tileMod = if (tile.isActiveState) {
                    Modifier.neuPressed(
                        palette = palette,
                        cornerRadius = chipRadius,
                        ecoMode = ecoMode,
                        accentBorder = accentColor
                    )
                } else {
                    Modifier.neuRaised(
                        palette = palette,
                        cornerRadius = chipRadius,
                        elevation = 2.dp,
                        ecoMode = ecoMode,
                        accentBorder = accentColor.copy(alpha = 0.4f)
                    )
                }

                Row(
                    modifier = Modifier
                        .height(28.dp)
                        .then(tileMod)
                        .combinedClickable(
                            onClick = { onQuickLaunchSystemTile(tile.category) },
                            onLongClick = { onHoldTileForTweak(tile.category) }
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("home_qs_tile_${tile.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = tileIcon(tile.category, statusBarTelemetry),
                        contentDescription = tile.title,
                        tint = if (tile.isActiveState) accentColor else palette.textSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = tile.badgeLabel,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = if (tile.isActiveState) accentColor else palette.textPrimary
                    )
                }
            }

            // Compact Inline "+ ADD" Chip at the end of the Quick Settings strip
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .neuPressed(
                        palette = palette,
                        cornerRadius = chipRadius,
                        ecoMode = ecoMode,
                        accentBorder = palette.primary.copy(alpha = 0.45f)
                    )
                    .clickable { onOpenQuickSettingsCustomizer(null) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("qs_home_add_more_options_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Customize Quick Settings tiles",
                    tint = palette.primary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "TILES",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = palette.primary
                )
            }
        }
    }
}

/**
 * Compact Dock-Side Anchored Hold-to-Tweak Popover for any Quick Settings button.
 * Appears right beside the active thumb dock in the lower-middle thumb zone when the user holds
 * any Quick Settings tile, providing instant minor settings, sub-mode switches, sliders, and deep links.
 */
@Composable
fun QuickSettingTweakPopover(
    category: SystemBarTileCategory,
    statusBarTelemetry: SystemStatusBarTelemetry,
    enabledCategories: Set<SystemBarTileCategory>,
    dockSide: DockSide,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    onTogglePrimary: () -> Unit,
    onSelect5GMode: (MobileData5GMode) -> Unit,
    onOpen5gRadioInfo: () -> Unit,
    onSelectDimLevel: (Float) -> Unit,
    onSelectRingerState: (SystemRingerState) -> Unit,
    onOpenSystemSettingsForTile: (SystemBarTileCategory) -> Unit,
    onTogglePinInBar: (SystemBarTileCategory) -> Unit,
    onOpenAllTilesCustomizer: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val cardRadius = if (isCircular) 22.dp else 8.dp
    val buttonRadius = if (isCircular) 50.dp else 4.dp
    val accentColor = tileAccentColor(category, palette)
    val isPinned = category in enabledCategories

    val isActive = when (category) {
        SystemBarTileCategory.MOBILE_5G_TOGGLE -> statusBarTelemetry.mobile5GMode == MobileData5GMode.FIVE_G_ONLY
        SystemBarTileCategory.DIM_WHITE_LIGHT -> statusBarTelemetry.isDimWhiteLightOn
        SystemBarTileCategory.EXTRA_DIM_NIGHT_MODE -> statusBarTelemetry.isExtraDimNightModeOn
        SystemBarTileCategory.FLASHLIGHT_TORCH -> statusBarTelemetry.isTorchOn
        SystemBarTileCategory.SOUND_VOLUME_PANEL -> statusBarTelemetry.ringerState != SystemRingerState.SILENT
        SystemBarTileCategory.PULL_NOTIFICATIONS -> true
        else -> category in statusBarTelemetry.activeToggledCategories
    }

    val alignment = if (dockSide == DockSide.LEFT) Alignment.BottomStart else Alignment.BottomEnd

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(
                start = if (dockSide == DockSide.LEFT) 74.dp else 16.dp,
                end = if (dockSide == DockSide.RIGHT) 74.dp else 16.dp,
                top = 24.dp,
                bottom = 36.dp
            )
            .testTag("quick_setting_tweak_popover"),
        contentAlignment = alignment
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = cardRadius,
                    elevation = 7.dp,
                    ecoMode = ecoMode,
                    accentBorder = accentColor
                )
                .clickable(enabled = false) {}
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row: Tile Icon + Title + Instant Toggle Pill + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .neuPressed(
                                palette = palette,
                                cornerRadius = if (isCircular) 15.dp else 4.dp,
                                ecoMode = ecoMode,
                                accentBorder = accentColor
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tileIcon(category, statusBarTelemetry),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = category.defaultTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "QUICK TWEAK · TAP TO TOGGLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .neuPressed(
                            palette = palette,
                            cornerRadius = if (isCircular) 14.dp else 4.dp,
                            ecoMode = ecoMode
                        )
                        .clickable(onClick = onDismiss)
                        .testTag("qs_tweak_popover_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close quick setting tweak popover",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Category-Specific Minor Settings & Tweaks
            when (category) {
                SystemBarTileCategory.MOBILE_5G_TOGGLE -> {
                    val is5GOnly = statusBarTelemetry.mobile5GMode == MobileData5GMode.FIVE_G_ONLY
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MobileData5GMode.entries.forEach { mode ->
                            val selected = statusBarTelemetry.mobile5GMode == mode
                            val mod = if (selected) {
                                Modifier.neuPressed(
                                    palette = palette,
                                    cornerRadius = buttonRadius,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.primary
                                )
                            } else {
                                Modifier.neuRaised(
                                    palette = palette,
                                    cornerRadius = buttonRadius,
                                    elevation = 2.dp,
                                    ecoMode = ecoMode
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(mod)
                                    .clickable { onSelect5GMode(mode) }
                                    .padding(vertical = 9.dp, horizontal = 6.dp)
                                    .testTag("qs_tweak_5g_mode_${mode.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.dockBadge,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp,
                                    color = if (selected) palette.primary else palette.textSecondary
                                )
                            }
                        }
                    }

                    // Direct 5G NR-Only RadioInfo Lock Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuRaised(
                                palette = palette,
                                cornerRadius = buttonRadius,
                                elevation = 3.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.primary.copy(alpha = 0.6f)
                            )
                            .clickable(onClick = onOpen5gRadioInfo)
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("qs_tweak_open_5g_radio_info"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lock 5G NR-Only (RadioInfo)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.primary
                        )
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    // SIM & Network Operator Settings Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuPressed(
                                palette = palette,
                                cornerRadius = buttonRadius,
                                ecoMode = ecoMode
                            )
                            .clickable { onOpenSystemSettingsForTile(category) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SIM & Mobile Network Settings (${if (is5GOnly) "5G" else "Auto"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary
                        )
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                SystemBarTileCategory.DIM_WHITE_LIGHT,
                SystemBarTileCategory.EXTRA_DIM_NIGHT_MODE -> {
                    // Direct Intent Button to Launch Android's Hidden System "Extra Dim" (Reduce Bright Colors) Activity
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuRaised(
                                palette = palette,
                                cornerRadius = buttonRadius,
                                elevation = 3.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.primary.copy(alpha = 0.65f)
                            )
                            .clickable {
                                onOpenSystemSettingsForTile(SystemBarTileCategory.EXTRA_DIM_NIGHT_MODE)
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("qs_tweak_launch_system_extra_dim_btn"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Bedtime,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Launch System 'Extra Dim' (Night Mode)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    val percentageOptions = listOf(
                        0.15f to "15%",
                        0.25f to "25%",
                        0.35f to "35%",
                        0.50f to "50%",
                        0.65f to "65%"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        percentageOptions.forEach { (level, label) ->
                            val isSelected = (statusBarTelemetry.isDimWhiteLightOn || statusBarTelemetry.isExtraDimNightModeOn) &&
                                abs(statusBarTelemetry.dimWhiteLightLevel - level) < 0.04f
                            val pillMod = if (isSelected) {
                                Modifier.neuPressed(
                                    palette = palette,
                                    cornerRadius = buttonRadius,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.primary
                                )
                            } else {
                                Modifier.neuRaised(
                                    palette = palette,
                                    cornerRadius = buttonRadius,
                                    elevation = 2.dp,
                                    ecoMode = ecoMode
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(pillMod)
                                    .clickable { onSelectDimLevel(level) }
                                    .padding(vertical = 8.dp)
                                    .testTag("dim_white_popover_level_${(level * 100).toInt()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    color = if (isSelected) palette.primary else palette.textPrimary
                                )
                            }
                        }
                    }

                    // Continuous Fine-Tune Dimmer Slider (15%..70%)
                    val currentPct = (statusBarTelemetry.dimWhiteLightLevel * 100).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$currentPct%",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.primary
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(20.dp)
                                .neuPressed(palette = palette, cornerRadius = buttonRadius, ecoMode = ecoMode)
                                .pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        onSelectDimLevel(0.15f + frac * 0.55f)
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectDragGestures { change, _ ->
                                        change.consume()
                                        val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        onSelectDimLevel(0.15f + frac * 0.55f)
                                    }
                                }
                                .padding(3.dp)
                        ) {
                            val norm = ((statusBarTelemetry.dimWhiteLightLevel - 0.15f) / 0.55f).coerceIn(0.06f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(norm)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(if (isCircular) 50.dp else 3.dp))
                                    .background(palette.primary)
                            )
                        }
                    }
                }

                SystemBarTileCategory.SOUND_VOLUME_PANEL -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SystemRingerState.entries.forEach { stateOpt ->
                            val selected = statusBarTelemetry.ringerState == stateOpt
                            val mod = if (selected) {
                                Modifier.neuPressed(
                                    palette = palette,
                                    cornerRadius = buttonRadius,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.secondary
                                )
                            } else {
                                Modifier.neuRaised(
                                    palette = palette,
                                    cornerRadius = buttonRadius,
                                    elevation = 2.dp,
                                    ecoMode = ecoMode
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(mod)
                                    .clickable { onSelectRingerState(stateOpt) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                                    .testTag("qs_tweak_ringer_${stateOpt.name.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = ringerIcon(stateOpt),
                                    contentDescription = stateOpt.fullLabel,
                                    tint = if (selected) palette.secondary else palette.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stateOpt.shortLabel,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                    color = if (selected) palette.secondary else palette.textPrimary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuRaised(
                                palette = palette,
                                cornerRadius = buttonRadius,
                                elevation = 2.dp,
                                ecoMode = ecoMode
                            )
                            .clickable { onOpenSystemSettingsForTile(category) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Open Android Volume Sliders Panel",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = palette.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                else -> {
                    // Instant Toggle Switch Row + Open System Panel/Settings Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (isActive) {
                                        Modifier.neuPressed(
                                            palette = palette,
                                            cornerRadius = buttonRadius,
                                            ecoMode = ecoMode,
                                            accentBorder = accentColor
                                        )
                                    } else {
                                        Modifier.neuRaised(
                                            palette = palette,
                                            cornerRadius = buttonRadius,
                                            elevation = 2.dp,
                                            ecoMode = ecoMode
                                        )
                                    }
                                )
                                .clickable(onClick = onTogglePrimary)
                                .padding(vertical = 9.dp, horizontal = 10.dp)
                                .testTag("qs_tweak_instant_toggle_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isActive) "State: ON (Tap Off)" else "State: OFF (Tap On)",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = if (isActive) accentColor else palette.textPrimary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .neuRaised(
                                    palette = palette,
                                    cornerRadius = buttonRadius,
                                    elevation = 2.dp,
                                    ecoMode = ecoMode,
                                    accentBorder = accentColor.copy(alpha = 0.55f)
                                )
                                .clickable { onOpenSystemSettingsForTile(category) }
                                .padding(vertical = 9.dp, horizontal = 10.dp)
                                .testTag("qs_tweak_open_system_panel_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "System Panel",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Footer Row: Pin/Unpin Tile on Home Bar + Customize All Quick Settings Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .neuPressed(
                            palette = palette,
                            cornerRadius = buttonRadius,
                            ecoMode = ecoMode,
                            accentBorder = if (isPinned) palette.primary.copy(alpha = 0.5f) else palette.borderSubtle
                        )
                        .clickable { onTogglePinInBar(category) }
                        .padding(vertical = 7.dp, horizontal = 8.dp)
                        .testTag("qs_tweak_pin_toggle_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isPinned) "✓ Pinned on Home" else "+ Pin to Home Bar",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isPinned) palette.primary else palette.textSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .neuRaised(
                            palette = palette,
                            cornerRadius = buttonRadius,
                            elevation = 2.dp,
                            ecoMode = ecoMode
                        )
                        .clickable(onClick = onOpenAllTilesCustomizer)
                        .padding(vertical = 7.dp, horizontal = 10.dp)
                        .testTag("qs_tweak_all_tiles_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "All Tiles",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.secondary
                    )
                }
            }
        }
    }
}

/**
 * Floating Neuromorphic Quick Settings Hub & Customization Modal.
 * Anchored in the thumb zone beside the active dock and styled with uniform theme geometry.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotificationDockPopover(
    statusBarTelemetry: SystemStatusBarTelemetry,
    allQuickSettingsTiles: List<SystemStatusBarTile>,
    enabledCategories: Set<SystemBarTileCategory>,
    selectedTileId: String?,
    dockSide: DockSide,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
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
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val cardRadius = if (isCircular) 24.dp else 8.dp
    val buttonRadius = if (isCircular) 50.dp else 4.dp
    val rowRadius = if (isCircular) 16.dp else 6.dp

    val alignment = if (dockSide == DockSide.LEFT) Alignment.BottomStart else Alignment.BottomEnd

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(
                start = if (dockSide == DockSide.LEFT) 72.dp else 16.dp,
                end = if (dockSide == DockSide.RIGHT) 72.dp else 16.dp,
                top = 24.dp,
                bottom = 24.dp
            ),
        contentAlignment = alignment
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 410.dp)
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .neuRaised(
                    palette = palette,
                    cornerRadius = cardRadius,
                    elevation = 8.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary
                )
                .clickable(enabled = false) {}
                .padding(16.dp)
                .testTag("notification_dock_popover"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HOME QUICK SETTINGS TILES",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )
                    Text(
                        text = "${statusBarTelemetry.mobile5GMode.modeLabel} · ${enabledCategories.size} active",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .neuRaised(palette = palette, cornerRadius = buttonRadius, elevation = 2.dp, ecoMode = ecoMode)
                            .clickable(onClick = onResetDefaultTiles)
                            .testTag("qs_popover_reset_defaults_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Restore default Quick Settings tiles",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .neuPressed(palette = palette, cornerRadius = buttonRadius, ecoMode = ecoMode)
                            .clickable(onClick = onDismiss)
                            .testTag("notification_popover_close_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close Quick Settings popover",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // Primary Dual Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (is5GOnly) {
                                Modifier.neuPressed(
                                    palette = palette,
                                    cornerRadius = buttonRadius,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.primary
                                )
                            } else {
                                Modifier.neuRaised(
                                    palette = palette,
                                    cornerRadius = buttonRadius,
                                    elevation = 2.dp,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.secondary
                                )
                            }
                        )
                        .clickable { onLaunchSystemTile(SystemBarTileCategory.MOBILE_5G_TOGGLE) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("qs_popover_5g_toggle_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CellTower,
                            contentDescription = null,
                            tint = if (is5GOnly) palette.primary else palette.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (is5GOnly) "5G ONLY" else "DEFAULT",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = if (is5GOnly) palette.primary else palette.secondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .neuRaised(
                            palette = palette,
                            cornerRadius = buttonRadius,
                            elevation = 2.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.secondary
                        )
                        .clickable { onLaunchSystemTile(SystemBarTileCategory.PULL_NOTIFICATIONS) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("qs_popover_pull_notifications_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = palette.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "PULL SHADE",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = palette.secondary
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
                        cornerRadius = buttonRadius,
                        ecoMode = ecoMode,
                        accentBorder = palette.primary.copy(alpha = 0.5f)
                    )
                    .clickable(onClick = onOpen5gRadioInfo)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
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
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Open 5G NR-Only Radio Lock (RadioInfo)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }

            // Scrollable list of all Quick Settings options that can be added/removed from the Home Screen
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                allQuickSettingsTiles.forEach { tile ->
                    val isPinned = tile.category in enabledCategories
                    val isHighlighted = tile.id == selectedTileId
                    val accentColor = tileAccentColor(tile.category, palette)
                    val cardModifier = if (isHighlighted || tile.isActiveState) {
                        Modifier.neuPressed(
                            palette = palette,
                            cornerRadius = rowRadius,
                            ecoMode = ecoMode,
                            accentBorder = if (isHighlighted) accentColor else accentColor.copy(alpha = 0.45f)
                        )
                    } else {
                        Modifier.neuRaised(
                            palette = palette,
                            cornerRadius = rowRadius,
                            elevation = 2.dp,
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
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("notification_card_${tile.id}"),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .neuPressed(
                                    palette = palette,
                                    cornerRadius = if (isCircular) 15.dp else 4.dp,
                                    ecoMode = ecoMode
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tileIcon(tile.category, statusBarTelemetry),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tile.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val chipMod = if (isPinned) {
                            Modifier.neuPressed(
                                palette = palette,
                                cornerRadius = buttonRadius,
                                ecoMode = ecoMode,
                                accentBorder = palette.primary
                            )
                        } else {
                            Modifier.neuRaised(
                                palette = palette,
                                cornerRadius = buttonRadius,
                                elevation = 2.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.borderSubtle
                            )
                        }

                        Row(
                            modifier = Modifier
                                .then(chipMod)
                                .clickable { onToggleTileInDock(tile.category) }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("qs_toggle_dock_pin_${tile.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Outlined.Check else Icons.Outlined.Add,
                                contentDescription = if (isPinned) "Remove from Home Quick Settings" else "Add to Home Quick Settings",
                                tint = if (isPinned) palette.primary else palette.textSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isPinned) "HOME" else "ADD",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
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
 * Clutter-free Dim White Light percentage selector popover, anchored in the thumb zone
 * and styled with the active uniform theme geometry.
 */
@Composable
fun DimWhiteLightLevelPopover(
    currentLevel: Float,
    isDimWhiteLightOn: Boolean,
    dockSide: DockSide = DockSide.RIGHT,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    onSelectLevel: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val cardRadius = if (isCircular) 22.dp else 8.dp
    val pillRadius = if (isCircular) 50.dp else 4.dp

    val percentageOptions = listOf(
        0.15f to "15%",
        0.25f to "25%",
        0.35f to "35%",
        0.50f to "50%",
        0.65f to "65%"
    )

    val alignment = if (dockSide == DockSide.LEFT) Alignment.BottomStart else Alignment.BottomEnd

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.76f))
            .clickable(onClick = onDismiss)
            .padding(
                start = if (dockSide == DockSide.LEFT) 74.dp else 20.dp,
                end = if (dockSide == DockSide.RIGHT) 74.dp else 20.dp,
                top = 24.dp,
                bottom = 36.dp
            )
            .testTag("dim_white_light_level_popover"),
        contentAlignment = alignment
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = cardRadius,
                    elevation = 7.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary
                )
                .clickable(enabled = false) {}
                .padding(16.dp),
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
                        text = "Select reading lamp percentage",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .neuPressed(palette = palette, cornerRadius = pillRadius, ecoMode = ecoMode)
                        .clickable(onClick = onDismiss)
                        .testTag("dim_white_popover_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close Dim White Light percentage selector",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                percentageOptions.forEach { (level, label) ->
                    val isSelected = isDimWhiteLightOn && abs(currentLevel - level) < 0.04f
                    val pillMod = if (isSelected) {
                        Modifier.neuPressed(
                            palette = palette,
                            cornerRadius = pillRadius,
                            ecoMode = ecoMode,
                            accentBorder = palette.primary
                        )
                    } else {
                        Modifier.neuRaised(
                            palette = palette,
                            cornerRadius = pillRadius,
                            elevation = 2.dp,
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
                            .padding(vertical = 10.dp)
                            .testTag("dim_white_popover_level_${(level * 100).toInt()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 11.sp,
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
        SystemBarTileCategory.EXTRA_DIM_NIGHT_MODE -> Icons.Outlined.Bedtime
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
        SystemBarTileCategory.EXTRA_DIM_NIGHT_MODE -> palette.primary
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
