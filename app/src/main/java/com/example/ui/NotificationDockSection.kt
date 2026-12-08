package com.example.ui

import android.annotation.SuppressLint
import android.app.Notification
import android.content.Context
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SignalCellular4Bar
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DockSide
import com.example.data.SystemBarNotificationItem
import com.example.data.SystemNetworkType
import com.example.data.SystemRingerState
import com.example.data.SystemStatusBarTelemetry
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.NeuPalette
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised

/**
 * Top-Half Vertical System Notification Bar Replacement styled identically to the neuromorphic dock.
 * Replaces the Android top status/notification bar and strictly excludes any notifications from the launcher app itself.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VerticalNotificationDockSection(
    modifier: Modifier = Modifier,
    condensedThumbDock: Boolean,
    isListenerEnabled: Boolean,
    statusBarTelemetry: SystemStatusBarTelemetry,
    osNotifications: List<SystemBarNotificationItem>,
    onOpenNotificationPopover: (selectedKey: String?) -> Unit,
    onTriggerNotificationIntent: (SystemBarNotificationItem) -> Unit,
    onClearAllOsNotifications: () -> Unit,
    onRequestListenerAccess: () -> Unit,
    onExpandSystemShade: () -> Unit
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
        // 1. TOP HEADER: System Status Bar Replacement Capsule (Wi-Fi/Cell + Ringer + OS Notification Count)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (condensedThumbDock) 44.dp else 50.dp)
                .neuPressed(
                    palette = palette,
                    cornerRadius = if (condensedThumbDock) 14.dp else 16.dp,
                    ecoMode = ecoMode,
                    accentBorder = if (osNotifications.isNotEmpty()) {
                        palette.primary.copy(alpha = 0.6f)
                    } else {
                        null
                    }
                )
                .clickable { onOpenNotificationPopover(null) }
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
                        imageVector = networkIcon(statusBarTelemetry.networkType),
                        contentDescription = "System network state",
                        tint = if (statusBarTelemetry.networkType == SystemNetworkType.OFFLINE) {
                            palette.textMuted
                        } else {
                            palette.primary
                        },
                        modifier = Modifier.size(if (condensedThumbDock) 12.dp else 13.dp)
                    )
                    Icon(
                        imageVector = ringerIcon(statusBarTelemetry.ringerState),
                        contentDescription = "System ringer state",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(if (condensedThumbDock) 12.dp else 13.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = if (osNotifications.isNotEmpty()) {
                            Icons.Outlined.NotificationsActive
                        } else {
                            Icons.Outlined.NotificationsNone
                        },
                        contentDescription = "System notification bar count",
                        tint = if (osNotifications.isNotEmpty()) palette.secondary else palette.textMuted,
                        modifier = Modifier.size(if (condensedThumbDock) 11.dp else 12.dp)
                    )
                    Text(
                        text = osNotifications.size.toString(),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (condensedThumbDock) 9.5.sp else 10.5.sp,
                        color = if (osNotifications.isNotEmpty()) palette.textPrimary else palette.textMuted
                    )
                }
            }
        }

        // 2. MIDDLE: Scrollable Vertical Stream of External Android OS App Notifications
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(vertical = 4.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (condensedThumbDock) 5.dp else 7.dp)
        ) {
            if (!isListenerEnabled) {
                // Prompt tile to link Android Notification Listener access so OS notifications populate here
                Box(
                    modifier = Modifier
                        .size(tileSize)
                        .neuRaised(
                            palette = palette,
                            cornerRadius = tileCorner,
                            elevation = 3.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.secondary
                        )
                        .clickable(onClick = onRequestListenerAccess)
                        .testTag("notification_dock_link_os_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = "Grant Android notification bar access",
                            tint = palette.secondary,
                            modifier = Modifier.size(iconSize)
                        )
                        Text(
                            text = "LINK",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = palette.secondary
                        )
                    }
                }
            } else if (osNotifications.isEmpty()) {
                // Zero external OS notifications active
                Box(
                    modifier = Modifier
                        .size(tileSize)
                        .neuPressed(
                            palette = palette,
                            cornerRadius = tileCorner,
                            ecoMode = ecoMode
                        )
                        .clickable { onOpenNotificationPopover(null) }
                        .testTag("notification_dock_empty_state"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsNone,
                            contentDescription = "No system notifications",
                            tint = palette.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "0 OS",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.sp,
                            color = palette.textMuted
                        )
                    }
                }
            } else {
                osNotifications.forEach { item ->
                    val accentColor = osCategoryColor(item.category, palette)
                    Box(
                        modifier = Modifier
                            .size(tileSize)
                            .neuRaised(
                                palette = palette,
                                cornerRadius = tileCorner,
                                elevation = if (condensedThumbDock) 3.dp else 4.dp,
                                ecoMode = ecoMode,
                                accentBorder = accentColor.copy(alpha = 0.65f)
                            )
                            .combinedClickable(
                                onClick = { onOpenNotificationPopover(item.key) },
                                onLongClick = { onTriggerNotificationIntent(item) }
                            )
                            .testTag("notification_dock_tile_${item.packageName}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = osCategoryIcon(item.category),
                                contentDescription = "${item.appLabel}: ${item.title}",
                                tint = accentColor,
                                modifier = Modifier.size(iconSize)
                            )
                            Text(
                                text = item.shortMonogram,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (condensedThumbDock) 8.sp else 9.sp,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }

                        if (!item.isOngoing) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 3.dp, end = 3.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                    }
                }
            }
        }

        // 3. BOTTOM: System Notification Bar Clear / Shade Pull-Down Pill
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
                .combinedClickable(
                    onClick = {
                        if (osNotifications.any { it.isClearable }) {
                            onClearAllOsNotifications()
                        } else {
                            onOpenNotificationPopover(null)
                        }
                    },
                    onLongClick = onExpandSystemShade
                )
                .testTag("notification_dock_clear_or_shade_button"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (osNotifications.any { it.isClearable }) {
                    Icons.Outlined.DoneAll
                } else {
                    Icons.Outlined.KeyboardArrowDown
                },
                contentDescription = if (osNotifications.any { it.isClearable }) {
                    "Clear system notifications"
                } else {
                    "Open system notification bar drawer"
                },
                tint = if (osNotifications.isNotEmpty()) palette.primary else palette.textSecondary,
                modifier = Modifier.size(if (condensedThumbDock) 15.dp else 17.dp)
            )
        }
    }
}

/**
 * Floating Neuromorphic System Notification Bar Drawer Popover anchored beside the Top-Half Notification Dock.
 * Displays real external Android OS notifications and system status bar indicators.
 */
@Composable
fun NotificationDockPopover(
    isListenerEnabled: Boolean,
    statusBarTelemetry: SystemStatusBarTelemetry,
    osNotifications: List<SystemBarNotificationItem>,
    selectedNotificationKey: String?,
    dockSide: DockSide,
    onDismiss: () -> Unit,
    onTriggerNotificationIntent: (SystemBarNotificationItem) -> Unit,
    onDismissItem: (String) -> Unit,
    onClearAll: () -> Unit,
    onRequestListenerAccess: () -> Unit,
    onExpandSystemShade: () -> Unit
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
            // System Status Bar Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SYSTEM NOTIFICATION BAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )
                    Text(
                        text = "${statusBarTelemetry.networkType.name} · ${statusBarTelemetry.ringerState.name} · ${osNotifications.size} OS alerts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .neuRaised(
                                palette = palette,
                                cornerRadius = 10.dp,
                                elevation = 2.dp,
                                ecoMode = ecoMode
                            )
                            .clickable(onClick = onExpandSystemShade)
                            .testTag("notification_popover_system_shade_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Pull down native Android status bar",
                            tint = palette.primary,
                            modifier = Modifier.size(17.dp)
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
                            contentDescription = "Close notification bar popover",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // System Notification Feed
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isListenerEnabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuPressed(
                                palette = palette,
                                cornerRadius = 16.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.secondary
                            )
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = palette.secondary,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Link Android Notification Bar",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Grant Notification Access so this top dock section replaces your system notification bar with live external app notifications (excluding launcher notifications).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .neuRaised(
                                    palette = palette,
                                    cornerRadius = 12.dp,
                                    elevation = 3.dp,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.secondary
                                )
                                .clickable(onClick = onRequestListenerAccess)
                                .padding(vertical = 10.dp)
                                .testTag("notification_grant_access_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Grant Notification Access",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.secondary
                            )
                        }
                    }
                } else if (osNotifications.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuPressed(palette = palette, cornerRadius = 16.dp, ecoMode = ecoMode)
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsNone,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "No Active System Notifications",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Incoming notifications from your installed Android apps will appear directly in the top half of your dock.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    osNotifications.forEach { item ->
                        val isHighlighted = item.key == selectedNotificationKey
                        val accentColor = osCategoryColor(item.category, palette)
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

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(cardModifier)
                                .clickable { onTriggerNotificationIntent(item) }
                                .padding(12.dp)
                                .testTag("notification_card_${item.packageName}"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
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
                                            .size(26.dp)
                                            .neuPressed(
                                                palette = palette,
                                                cornerRadius = 8.dp,
                                                ecoMode = ecoMode
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = osCategoryIcon(item.category),
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.appLabel.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.formattedTime,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = palette.textMuted
                                    )
                                    if (item.isClearable) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .clickable { onDismissItem(item.key) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Dismiss OS notification",
                                                tint = palette.textMuted,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (osNotifications.any { it.isClearable }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .neuPressed(
                            palette = palette,
                            cornerRadius = 12.dp,
                            ecoMode = ecoMode
                        )
                        .clickable(onClick = onClearAll)
                        .padding(vertical = 10.dp)
                        .testTag("notification_clear_all_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Clear All System Notifications",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

private fun networkIcon(type: SystemNetworkType): ImageVector {
    return when (type) {
        SystemNetworkType.WIFI -> Icons.Outlined.Wifi
        SystemNetworkType.CELLULAR -> Icons.Outlined.SignalCellular4Bar
        SystemNetworkType.OTHER -> Icons.Outlined.Wifi
        SystemNetworkType.OFFLINE -> Icons.Outlined.WifiOff
    }
}

private fun ringerIcon(state: SystemRingerState): ImageVector {
    return when (state) {
        SystemRingerState.NORMAL -> Icons.Outlined.VolumeUp
        SystemRingerState.VIBRATE -> Icons.Outlined.Vibration
        SystemRingerState.SILENT -> Icons.Outlined.VolumeOff
    }
}

private fun osCategoryIcon(category: String?): ImageVector {
    return when (category) {
        Notification.CATEGORY_MESSAGE, Notification.CATEGORY_SOCIAL -> Icons.Outlined.ChatBubbleOutline
        Notification.CATEGORY_EMAIL -> Icons.Outlined.Email
        Notification.CATEGORY_CALL -> Icons.Outlined.Call
        Notification.CATEGORY_ALARM, Notification.CATEGORY_REMINDER -> Icons.Outlined.Alarm
        Notification.CATEGORY_EVENT -> Icons.Outlined.Event
        else -> Icons.Outlined.Notifications
    }
}

private fun osCategoryColor(category: String?, palette: NeuPalette): Color {
    return when (category) {
        Notification.CATEGORY_CALL, Notification.CATEGORY_ALARM -> palette.againColor
        Notification.CATEGORY_MESSAGE, Notification.CATEGORY_SOCIAL -> palette.secondary
        else -> palette.primary
    }
}

/**
 * Attempts to pull down the native Android OS notification panel using StatusBarManager,
 * falling back to a status notice if restricted on the device.
 */
@SuppressLint("WrongConstant")
fun expandAndroidNotificationShade(context: Context, onFallbackNotice: (String) -> Unit) {
    try {
        val statusBarService = context.getSystemService("statusbar")
        val statusBarManager = Class.forName("android.app.StatusBarManager")
        val expandMethod = statusBarManager.getMethod("expandNotificationsPanel")
        expandMethod.invoke(statusBarService)
    } catch (_: Exception) {
        onFallbackNotice("System notification bar is integrated into the top dock")
    }
}
