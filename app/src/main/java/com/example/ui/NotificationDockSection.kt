package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DockSide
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
 * Top-Half Vertical System Notification & Status Bar Replacement styled identically to the neuromorphic dock.
 * Uses 100% zero-permission Android system intents and inline Settings Panels so Google Play Protect
 * passes the APK cleanly, and never emits notifications from the launcher app itself.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VerticalNotificationDockSection(
    modifier: Modifier = Modifier,
    condensedThumbDock: Boolean,
    statusBarTelemetry: SystemStatusBarTelemetry,
    systemBarTiles: List<SystemStatusBarTile>,
    onOpenStatusBarPopover: (selectedTileId: String?) -> Unit,
    onQuickLaunchSystemTile: (SystemBarTileCategory) -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current

    val tileSize = if (condensedThumbDock) 38.dp else 46.dp
    val tileCorner = if (condensedThumbDock) 12.dp else 15.dp
    val iconSize = if (condensedThumbDock) 16.dp else 19.dp

    Column(
        modifier = modifier
            .neuRaised(
                palette = palette,
                cornerRadius = if (condensedThumbDock) 22.dp else 26.dp,
                elevation = if (condensedThumbDock) 5.dp else 6.dp,
                ecoMode = ecoMode
            )
            .padding(
                vertical = if (condensedThumbDock) 7.dp else 10.dp,
                horizontal = if (condensedThumbDock) 5.dp else 7.dp
            )
            .testTag("vertical_notification_dock_section"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. TOP HEADER: System Status Bar Replacement Capsule (Wi-Fi + Ringer + Battery %)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (condensedThumbDock) 44.dp else 50.dp)
                .neuPressed(
                    palette = palette,
                    cornerRadius = if (condensedThumbDock) 14.dp else 16.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary.copy(alpha = 0.55f)
                )
                .clickable { onOpenStatusBarPopover(null) }
                .testTag("notification_dock_header_button"),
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
                        imageVector = Icons.Outlined.Wifi,
                        contentDescription = "System connectivity",
                        tint = palette.primary,
                        modifier = Modifier.size(if (condensedThumbDock) 11.dp else 12.dp)
                    )
                    Icon(
                        imageVector = ringerIcon(statusBarTelemetry.ringerState),
                        contentDescription = "System ringer state",
                        tint = palette.secondary,
                        modifier = Modifier.size(if (condensedThumbDock) 11.dp else 12.dp)
                    )
                }

                Text(
                    text = "${statusBarTelemetry.batteryPercentage}%",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (condensedThumbDock) 9.sp else 10.sp,
                    color = palette.textPrimary
                )
            }
        }

        // 2. MIDDLE: Scrollable Vertical Stream of System Notification Bar & Quick Settings Tiles
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(vertical = 4.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (condensedThumbDock) 5.dp else 7.dp)
        ) {
            systemBarTiles.forEach { tile ->
                val accentColor = tileAccentColor(tile.category, palette)
                Box(
                    modifier = Modifier
                        .size(tileSize)
                        .neuRaised(
                            palette = palette,
                            cornerRadius = tileCorner,
                            elevation = if (condensedThumbDock) 3.dp else 4.dp,
                            ecoMode = ecoMode,
                            accentBorder = accentColor.copy(alpha = 0.55f)
                        )
                        .combinedClickable(
                            onClick = { onQuickLaunchSystemTile(tile.category) },
                            onLongClick = { onOpenStatusBarPopover(tile.id) }
                        )
                        .testTag("notification_dock_tile_${tile.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tileIcon(tile.category, statusBarTelemetry),
                            contentDescription = tile.title,
                            tint = accentColor,
                            modifier = Modifier.size(iconSize)
                        )
                        Text(
                            text = tile.badgeLabel,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (condensedThumbDock) 7.5.sp else 8.5.sp,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }

        // 3. BOTTOM: System Notification History & Drawer Expand Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (condensedThumbDock) 30.dp else 36.dp)
                .neuPressed(
                    palette = palette,
                    cornerRadius = if (condensedThumbDock) 11.dp else 13.dp,
                    ecoMode = ecoMode
                )
                .clip(RoundedCornerShape(if (condensedThumbDock) 11.dp else 13.dp))
                .clickable { onOpenStatusBarPopover(null) }
                .testTag("notification_dock_clear_or_shade_button"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = "Open system status & notification bar drawer",
                tint = palette.primary,
                modifier = Modifier.size(if (condensedThumbDock) 15.dp else 17.dp)
            )
        }
    }
}

/**
 * Floating Neuromorphic System Notification & Status Bar Drawer Popover anchored beside the Top-Half Notification Dock.
 */
@Composable
fun NotificationDockPopover(
    statusBarTelemetry: SystemStatusBarTelemetry,
    systemBarTiles: List<SystemStatusBarTile>,
    selectedTileId: String?,
    dockSide: DockSide,
    onDismiss: () -> Unit,
    onLaunchSystemTile: (SystemBarTileCategory) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(onClick = onDismiss)
            .padding(
                start = if (dockSide == DockSide.LEFT) 76.dp else 16.dp,
                end = if (dockSide == DockSide.RIGHT) 76.dp else 16.dp,
                top = 18.dp,
                bottom = 24.dp
            ),
        contentAlignment = if (dockSide == DockSide.LEFT) Alignment.TopStart else Alignment.TopEnd
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .fillMaxWidth()
                .heightIn(max = 460.dp)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SYSTEM STATUS & NOTIFICATION BAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )
                    Text(
                        text = "${statusBarTelemetry.ringerState.fullLabel} · Battery ${statusBarTelemetry.batteryPercentage}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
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
                        contentDescription = "Close status bar popover",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                systemBarTiles.forEach { tile ->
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
                            .clickable { onLaunchSystemTile(tile.category) }
                            .padding(12.dp)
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
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = tile.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .neuRaised(
                        palette = palette,
                        cornerRadius = 12.dp,
                        elevation = 2.dp,
                        ecoMode = ecoMode,
                        accentBorder = palette.secondary
                    )
                    .clickable {
                        onLaunchSystemTile(SystemBarTileCategory.NOTIFICATION_HISTORY)
                    }
                    .padding(vertical = 10.dp)
                    .testTag("notification_open_os_history_btn"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = null,
                        tint = palette.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Open Android Notification History",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.secondary
                    )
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
        SystemBarTileCategory.NOTIFICATION_HISTORY -> Icons.Outlined.History
        SystemBarTileCategory.INTERNET_PANEL -> Icons.Outlined.Wifi
        SystemBarTileCategory.SOUND_VOLUME_PANEL -> ringerIcon(telemetry.ringerState)
        SystemBarTileCategory.DND_MODES -> Icons.Outlined.DoNotDisturbOn
        SystemBarTileCategory.DISPLAY_BRIGHTNESS -> Icons.Outlined.BrightnessMedium
        SystemBarTileCategory.BATTERY_SAVER -> if (telemetry.isCharging) {
            Icons.Outlined.BatteryChargingFull
        } else {
            Icons.Outlined.BatteryStd
        }
    }
}

private fun tileAccentColor(category: SystemBarTileCategory, palette: NeuPalette): Color {
    return when (category) {
        SystemBarTileCategory.NOTIFICATION_HISTORY -> palette.secondary
        SystemBarTileCategory.INTERNET_PANEL -> palette.primary
        SystemBarTileCategory.SOUND_VOLUME_PANEL -> palette.secondary
        SystemBarTileCategory.DND_MODES -> palette.primary
        SystemBarTileCategory.DISPLAY_BRIGHTNESS -> palette.primary
        SystemBarTileCategory.BATTERY_SAVER -> palette.secondary
    }
}
