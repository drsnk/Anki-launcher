package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import com.example.data.AdaptiveCardSizeMode
import com.example.data.AnkiFlashcard
import com.example.data.AnkiMediaAndPackageHelper
import com.example.data.BatteryTelemetry
import com.example.data.CardImageSideMode
import com.example.data.DockSide
import com.example.data.ImageOcclusionMask
import com.example.data.LauncherProfile
import com.example.data.NavigationControlStyle
import com.example.data.WheelAction
import com.example.data.WheelGestureSlot
import com.example.data.WheelPersona
import com.example.ui.theme.ColorSwatchOption
import com.example.ui.theme.CustomThemeColors
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.ThemeColorSwatches
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class ThemeColorRole(val title: String, val badge: String) {
    BACKGROUND("Background Surface", "BG"),
    PRIMARY("Primary Accent", "PRIMARY"),
    SECONDARY("Secondary Accent", "ACCENT"),
    TEXT("Text & Ink", "TEXT")
}

@Composable
fun LauncherSettingsSheet(
    profile: LauncherProfile,
    navigationControlStyle: NavigationControlStyle = NavigationControlStyle.TACTILE_SIDE_WHEEL,
    isAnkiPersonaCurrentlyActive: Boolean = false,
    homeWheelActionMap: Map<WheelGestureSlot, WheelAction> = WheelAction.defaultHomeMappings(),
    ankiWheelActionMap: Map<WheelGestureSlot, WheelAction> = WheelAction.defaultAnkiMappings(),
    onDismiss: () -> Unit,
    onSelectNavigationControlStyle: (NavigationControlStyle) -> Unit = {},
    onSelectWheelGestureAction: (WheelPersona, WheelGestureSlot, WheelAction) -> Unit = { _, _, _ -> },
    onResetWheelGestureActions: (WheelPersona) -> Unit = {},
    onSelectDockSide: (DockSide) -> Unit,
    onToggleCondensedThumbDock: () -> Unit,
    onUpdateCustomThemeColors: (CustomThemeColors) -> Unit,
    onSelectCardSizeMode: (AdaptiveCardSizeMode) -> Unit,
    onOpenPackageHub: () -> Unit,
    onToggleEcoMode: () -> Unit,
    onUpdateDailyGoal: (Long) -> Unit,
    onRestoreStarterDecks: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val currentDock = DockSide.fromRaw(profile.dockPosition)
    val currentSizeMode = AdaptiveCardSizeMode.fromRaw(profile.adaptiveCardSizeMode)
    val customColors = remember(profile.themeMode) { CustomThemeColors.parse(profile.themeMode) }
    var activeColorRole by remember { mutableStateOf(ThemeColorRole.PRIMARY) }
    var selectedWheelPersonaTab by remember(isAnkiPersonaCurrentlyActive) {
        mutableStateOf(if (isAnkiPersonaCurrentlyActive) WheelPersona.ANKI else WheelPersona.HOME)
    }
    var expandedGestureSlot by remember { mutableStateOf<WheelGestureSlot?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .neuRaised(
                    palette = palette,
                    cornerRadius = 26.dp,
                    elevation = 8.dp,
                    ecoMode = ecoMode
                )
                .clickable(enabled = false) {}
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Launcher & Anki Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Custom theme colors & .apkg/.colpkg studio",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .neuPressed(palette = palette, cornerRadius = 12.dp, ecoMode = ecoMode)
                        .clickable(onClick = onDismiss)
                        .testTag("settings_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close launcher settings",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 1. User-Selectable Theme Color Customizer (No unwanted preset themes)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(palette = palette, cornerRadius = 18.dp, ecoMode = ecoMode)
                    .padding(14.dp)
                    .testTag("settings_custom_theme_color_picker"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SELECT THEME COLORS",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )
                    Box(
                        modifier = Modifier
                            .neuRaised(palette = palette, cornerRadius = 8.dp, elevation = 2.dp, ecoMode = ecoMode)
                            .clickable { onUpdateCustomThemeColors(CustomThemeColors.Default) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("settings_reset_theme_colors_button")
                    ) {
                        Text(
                            text = "Reset Default",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary
                        )
                    }
                }

                // Role Selector Tabs (Background, Primary, Secondary, Text)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeColorRole.entries.forEach { role ->
                        val isSelected = activeColorRole == role
                        val roleHex = when (role) {
                            ThemeColorRole.BACKGROUND -> customColors.backgroundHex
                            ThemeColorRole.PRIMARY -> customColors.primaryHex
                            ThemeColorRole.SECONDARY -> customColors.secondaryHex
                            ThemeColorRole.TEXT -> customColors.textHex
                        }
                        val roleColor = CustomThemeColors.hexToColor(roleHex)
                        val tabMod = if (isSelected) {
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
                                elevation = 2.dp,
                                ecoMode = ecoMode
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .then(tabMod)
                                .clickable { activeColorRole = role }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .testTag("theme_role_tab_${role.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(roleColor, CircleShape)
                                    .border(1.2.dp, palette.textPrimary.copy(alpha = 0.65f), CircleShape)
                            )
                            Text(
                                text = role.badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) palette.primary else palette.textSecondary
                            )
                        }
                    }
                }

                val activeSwatches: List<ColorSwatchOption> = when (activeColorRole) {
                    ThemeColorRole.BACKGROUND -> ThemeColorSwatches.backgroundSwatches
                    ThemeColorRole.PRIMARY -> ThemeColorSwatches.primarySwatches
                    ThemeColorRole.SECONDARY -> ThemeColorSwatches.secondarySwatches
                    ThemeColorRole.TEXT -> ThemeColorSwatches.textSwatches
                }
                val currentRoleHex = when (activeColorRole) {
                    ThemeColorRole.BACKGROUND -> customColors.backgroundHex
                    ThemeColorRole.PRIMARY -> customColors.primaryHex
                    ThemeColorRole.SECONDARY -> customColors.secondaryHex
                    ThemeColorRole.TEXT -> customColors.textHex
                }
                val currentRoleColor = CustomThemeColors.hexToColor(currentRoleHex)

                val applyNewHexForRole: (String) -> Unit = { newHex ->
                    val updated = when (activeColorRole) {
                        ThemeColorRole.BACKGROUND -> customColors.copy(backgroundHex = newHex)
                        ThemeColorRole.PRIMARY -> customColors.copy(primaryHex = newHex)
                        ThemeColorRole.SECONDARY -> customColors.copy(secondaryHex = newHex)
                        ThemeColorRole.TEXT -> customColors.copy(textHex = newHex)
                    }
                    onUpdateCustomThemeColors(updated)
                }

                Text(
                    text = "${activeColorRole.title} ($currentRoleHex) · Tap swatch or fine-tune R/G/B:",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )

                // Curated Color Swatches Strip for the Active Role
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeSwatches.forEach { swatch ->
                        val isMatch = currentRoleHex.equals(swatch.hex, ignoreCase = true)
                        val swatchColor = CustomThemeColors.hexToColor(swatch.hex)
                        val chipMod = if (isMatch) {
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
                                elevation = 2.dp,
                                ecoMode = ecoMode
                            )
                        }
                        Row(
                            modifier = Modifier
                                .then(chipMod)
                                .clickable { applyNewHexForRole(swatch.hex) }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("theme_swatch_${activeColorRole.name.lowercase()}_${swatch.hex.removePrefix("#")}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .background(swatchColor, CircleShape)
                                    .border(1.dp, palette.textPrimary.copy(alpha = 0.55f), CircleShape)
                            )
                            Text(
                                text = swatch.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isMatch) FontWeight.Bold else FontWeight.Normal,
                                color = if (isMatch) palette.primary else palette.textPrimary
                            )
                        }
                    }
                }

                // Fine-Tune RGB Channel Steppers for Complete Custom Color Control
                val rInt = (currentRoleColor.red * 255f).roundToInt().coerceIn(0, 255)
                val gInt = (currentRoleColor.green * 255f).roundToInt().coerceIn(0, 255)
                val bInt = (currentRoleColor.blue * 255f).roundToInt().coerceIn(0, 255)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RgbChannelAdjustRow(
                        channelLabel = "R",
                        channelValue = rInt,
                        palette = palette,
                        ecoMode = ecoMode,
                        onUpdateValue = { newR ->
                            applyNewHexForRole(String.format("#%02X%02X%02X", newR, gInt, bInt))
                        }
                    )
                    RgbChannelAdjustRow(
                        channelLabel = "G",
                        channelValue = gInt,
                        palette = palette,
                        ecoMode = ecoMode,
                        onUpdateValue = { newG ->
                            applyNewHexForRole(String.format("#%02X%02X%02X", rInt, newG, bInt))
                        }
                    )
                    RgbChannelAdjustRow(
                        channelLabel = "B",
                        channelValue = bInt,
                        palette = palette,
                        ecoMode = ecoMode,
                        onUpdateValue = { newB ->
                            applyNewHexForRole(String.format("#%02X%02X%02X", rInt, gInt, newB))
                        }
                    )
                }
            }

            // 2. Anki .apkg & .colpkg Import / Export Hub Trigger + Adaptive Study Card Sizing
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ANKI PACKAGE STUDIO (.APKG / .COLPKG) & CARD SIZING",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondary
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .neuRaised(
                            palette = palette,
                            cornerRadius = 16.dp,
                            elevation = 4.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.secondary
                        )
                        .clickable(onClick = onOpenPackageHub)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("settings_open_apkg_colpkg_hub"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderZip,
                            contentDescription = "Open .apkg and .colpkg import/export studio",
                            tint = palette.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Import / Export .apkg & .colpkg Packages",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.secondary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdaptiveCardSizeMode.entries.forEach { mode ->
                        val selected = currentSizeMode == mode
                        val mod = if (selected) {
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
                                elevation = 2.dp,
                                ecoMode = ecoMode
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .then(mod)
                                .clickable { onSelectCardSizeMode(mode) }
                                .padding(vertical = 10.dp)
                                .testTag("settings_card_size_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.primary else palette.textSecondary
                            )
                        }
                    }
                }
            }

            // 3. Navigation / Controls > Navigation Style (Classic Home Button vs Tactile Side Wheel)
            //    + Conditional Wheel Gesture Action Mapping Menu (pops up ONLY when Tactile Side Wheel is selected)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(palette = palette, cornerRadius = 18.dp, ecoMode = ecoMode)
                    .padding(14.dp)
                    .testTag("settings_navigation_controls_section"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "NAVIGATION / CONTROLS · NAVIGATION STYLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NavigationControlStyle.entries.forEach { styleOption ->
                        val selected = navigationControlStyle == styleOption
                        val mod = if (selected) {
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
                                ecoMode = ecoMode
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .then(mod)
                                .clickable { onSelectNavigationControlStyle(styleOption) }
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                                .testTag("settings_nav_style_${styleOption.code.lowercase()}"),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = styleOption.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (selected) palette.primary else palette.textPrimary
                            )
                            Text(
                                text = styleOption.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                // Conditional Wheel Gesture Action Mapping Menu:
                // Appears ONLY when Tactile Side Wheel is elected for navigation!
                AnimatedVisibility(
                    visible = navigationControlStyle == NavigationControlStyle.TACTILE_SIDE_WHEEL,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val activeMap = if (selectedWheelPersonaTab == WheelPersona.ANKI) {
                        ankiWheelActionMap
                    } else {
                        homeWheelActionMap
                    }
                    val personaAccent = if (selectedWheelPersonaTab == WheelPersona.ANKI) {
                        palette.secondary
                    } else {
                        palette.primary
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .neuRaised(
                                palette = palette,
                                cornerRadius = 16.dp,
                                elevation = 3.dp,
                                ecoMode = ecoMode,
                                accentBorder = personaAccent.copy(alpha = 0.45f)
                            )
                            .padding(12.dp)
                            .testTag("settings_wheel_gesture_action_menu"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "WHEEL GESTURE ACTION MAPPING",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = personaAccent
                                )
                                Text(
                                    text = "Assign actions or None for each wheel gesture per persona",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .neuRaised(
                                        palette = palette,
                                        cornerRadius = 8.dp,
                                        elevation = 2.dp,
                                        ecoMode = ecoMode
                                    )
                                    .clickable {
                                        onResetWheelGestureActions(selectedWheelPersonaTab)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .testTag("settings_reset_wheel_actions_button")
                            ) {
                                Text(
                                    text = "Reset Defaults",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = personaAccent
                                )
                            }
                        }

                        // Persona Switcher Tabs: [Home Persona] vs [Anki Studio Persona]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WheelPersona.entries.forEach { personaOption ->
                                val isPersonaSelected = selectedWheelPersonaTab == personaOption
                                val tabAccent = if (personaOption == WheelPersona.ANKI) palette.secondary else palette.primary
                                val tabMod = if (isPersonaSelected) {
                                    Modifier.neuPressed(
                                        palette = palette,
                                        cornerRadius = 12.dp,
                                        ecoMode = ecoMode,
                                        accentBorder = tabAccent
                                    )
                                } else {
                                    Modifier.neuRaised(
                                        palette = palette,
                                        cornerRadius = 12.dp,
                                        elevation = 2.dp,
                                        ecoMode = ecoMode
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .then(tabMod)
                                        .clickable {
                                            selectedWheelPersonaTab = personaOption
                                            expandedGestureSlot = null
                                        }
                                        .padding(horizontal = 10.dp, vertical = 9.dp)
                                        .testTag("wheel_persona_tab_${personaOption.code.lowercase()}"),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = personaOption.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isPersonaSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isPersonaSelected) tabAccent else palette.textPrimary
                                    )
                                    Text(
                                        text = personaOption.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // 6 Wheel Gesture Slots for the selected Persona (each with None option)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WheelGestureSlot.entries.forEach { slot ->
                                val assignedAction = activeMap[slot] ?: WheelAction.NONE
                                val isSlotExpanded = expandedGestureSlot == slot
                                val isNone = assignedAction == WheelAction.NONE
                                val slotChoices = remember(slot, selectedWheelPersonaTab) {
                                    slot.availableActionsFor(selectedWheelPersonaTab)
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .neuPressed(
                                            palette = palette,
                                            cornerRadius = 14.dp,
                                            ecoMode = ecoMode,
                                            accentBorder = if (isSlotExpanded) personaAccent else null
                                        )
                                        .padding(horizontal = 11.dp, vertical = 9.dp)
                                        .testTag("wheel_gesture_slot_row_${slot.code.lowercase()}"),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                expandedGestureSlot = if (isSlotExpanded) null else slot
                                            },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = slot.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = slot.description,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .neuRaised(
                                                    palette = palette,
                                                    cornerRadius = 10.dp,
                                                    elevation = 2.dp,
                                                    ecoMode = ecoMode,
                                                    accentBorder = if (isNone) {
                                                        palette.textMuted.copy(alpha = 0.45f)
                                                    } else {
                                                        personaAccent.copy(alpha = 0.7f)
                                                    }
                                                )
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                                .testTag("wheel_gesture_slot_badge_${slot.code.lowercase()}")
                                        ) {
                                            Text(
                                                text = assignedAction.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isNone) palette.textMuted else personaAccent
                                            )
                                        }
                                    }

                                    // Expandable Action Choices (Always starts with None (Disabled))
                                    AnimatedVisibility(
                                        visible = isSlotExpanded,
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "SELECT ACTION FOR ${slot.shortLabel.uppercase()} (${selectedWheelPersonaTab.shortLabel.uppercase()}):",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = personaAccent
                                            )

                                            slotChoices.forEach { candidateAction ->
                                                val isChosen = candidateAction == assignedAction
                                                val isCandidateNone = candidateAction == WheelAction.NONE
                                                val choiceMod = if (isChosen) {
                                                    Modifier.neuPressed(
                                                        palette = palette,
                                                        cornerRadius = 11.dp,
                                                        ecoMode = ecoMode,
                                                        accentBorder = if (isCandidateNone) palette.againColor else personaAccent
                                                    )
                                                } else {
                                                    Modifier.neuRaised(
                                                        palette = palette,
                                                        cornerRadius = 11.dp,
                                                        elevation = 2.dp,
                                                        ecoMode = ecoMode
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .then(choiceMod)
                                                        .clickable {
                                                            onSelectWheelGestureAction(
                                                                selectedWheelPersonaTab,
                                                                slot,
                                                                candidateAction
                                                            )
                                                            expandedGestureSlot = null
                                                        }
                                                        .padding(horizontal = 11.dp, vertical = 8.dp)
                                                        .testTag(
                                                            "wheel_action_option_${slot.code.lowercase()}_${candidateAction.code.lowercase()}"
                                                        ),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .padding(end = 8.dp)
                                                    ) {
                                                        Text(
                                                            text = candidateAction.label,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = if (isChosen) FontWeight.Bold else FontWeight.SemiBold,
                                                            color = when {
                                                                isChosen && isCandidateNone -> palette.againColor
                                                                isChosen -> personaAccent
                                                                isCandidateNone -> palette.textSecondary
                                                                else -> palette.textPrimary
                                                            }
                                                        )
                                                        Text(
                                                            text = candidateAction.description,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = palette.textMuted
                                                        )
                                                    }

                                                    Text(
                                                        text = if (isChosen) "ACTIVE" else candidateAction.shortBadge,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isChosen) personaAccent else palette.textMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Reversible Vertical Dock Reposition (Right by Default vs Left) + Condensed Thumb Dock Toggle
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "DOCK REPOSITION & THUMB ERGONOMICS",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(DockSide.RIGHT, DockSide.LEFT).forEach { side ->
                        val selected = currentDock == side
                        val mod = if (selected) {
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
                                ecoMode = ecoMode
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .then(mod)
                                .clickable { onSelectDockSide(side) }
                                .padding(vertical = 12.dp)
                                .testTag("settings_dock_${side.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (side == DockSide.RIGHT) "Right Side (Default) →" else "← Left Side",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.primary else palette.textSecondary
                            )
                        }
                    }
                }

                // Condensed Thumb-Reach Dock vs Classic Full-Height Dock Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuPressed(palette = palette, cornerRadius = 16.dp, ecoMode = ecoMode)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Text(
                            text = if (profile.condensedThumbDock) {
                                "Dual-Zone Anki + Thumb Dock"
                            } else {
                                "Expanded Dual-Zone Dock"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Top half dedicated to Anki Studio · Bottom half for Launcher & Apps",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .neuRaised(
                                palette = palette,
                                cornerRadius = 12.dp,
                                elevation = 3.dp,
                                ecoMode = ecoMode,
                                accentBorder = if (profile.condensedThumbDock) palette.primary else palette.secondary
                            )
                            .clickable(onClick = onToggleCondensedThumbDock)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("settings_condensed_thumb_dock_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (profile.condensedThumbDock) "THUMB" else "CLASSIC",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (profile.condensedThumbDock) palette.primary else palette.secondary
                        )
                    }
                }
            }

            // 4. High-Performance Battery Efficiency Toggle & Live Telemetry
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(palette = palette, cornerRadius = 18.dp, ecoMode = ecoMode)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "High-Efficiency Eco Render",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Zero-drain event-driven rendering & low-overhead bevels",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .neuRaised(
                                palette = palette,
                                cornerRadius = 12.dp,
                                elevation = 3.dp,
                                ecoMode = ecoMode,
                                accentBorder = if (profile.batteryEcoMode) palette.primary else null
                            )
                            .clickable(onClick = onToggleEcoMode)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("settings_eco_mode_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (profile.batteryEcoMode) "ECO ON" else "STANDARD",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (profile.batteryEcoMode) palette.primary else palette.textSecondary
                        )
                    }
                }
            }

            // 5. Daily Anki Spaced-Repetition Goal
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "DAILY ANKI REVIEW TARGET (${profile.dailyGoal} CARDS)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(10L, 20L, 35L, 50L).forEach { goal ->
                        val selected = profile.dailyGoal == goal
                        val mod = if (selected) {
                            Modifier.neuPressed(
                                palette = palette,
                                cornerRadius = 12.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.secondary
                            )
                        } else {
                            Modifier.neuRaised(
                                palette = palette,
                                cornerRadius = 12.dp,
                                elevation = 2.dp,
                                ecoMode = ecoMode
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .then(mod)
                                .clickable { onUpdateDailyGoal(goal) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$goal/d",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) palette.secondary else palette.textSecondary
                            )
                        }
                    }
                }
            }

            // 6. Restore Starter Decks Row
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .neuRaised(palette = palette, cornerRadius = 14.dp, elevation = 3.dp, ecoMode = ecoMode)
                    .clickable(onClick = onRestoreStarterDecks)
                    .padding(vertical = 12.dp)
                    .testTag("settings_restore_decks_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Restore starter decks",
                        tint = palette.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Restore Starter Anki Decks",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun RgbChannelAdjustRow(
    channelLabel: String,
    channelValue: Int,
    palette: com.example.ui.theme.NeuPalette,
    ecoMode: Boolean,
    onUpdateValue: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$channelLabel:${channelValue.toString().padStart(3, ' ')}",
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textPrimary,
            modifier = Modifier.widthIn(min = 42.dp)
        )
        Box(
            modifier = Modifier
                .neuRaised(palette = palette, cornerRadius = 7.dp, elevation = 2.dp, ecoMode = ecoMode)
                .clickable { onUpdateValue((channelValue - 16).coerceIn(0, 255)) }
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(text = "-16", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(palette.surface)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        onUpdateValue((ratio * 255f).roundToInt().coerceIn(0, 255))
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((channelValue / 255f).coerceIn(0.03f, 1f))
                    .height(8.dp)
                    .background(palette.primary)
            )
        }
        Box(
            modifier = Modifier
                .neuRaised(palette = palette, cornerRadius = 7.dp, elevation = 2.dp, ecoMode = ecoMode)
                .clickable { onUpdateValue((channelValue + 16).coerceIn(0, 255)) }
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(text = "+16", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }
    }
}

/**
 * Full `.apkg` (Anki Deck Package) & `.colpkg` (Anki Collection Package) Import and Export Studio Modal.
 */
@Composable
fun AnkiPackageImportExportModal(
    availableDecks: List<String>,
    totalCardsCount: Int,
    selectedDeck: String,
    onDismiss: () -> Unit,
    onImportFromUri: (Uri) -> Unit,
    onExportApkgToUri: (Uri, String?) -> Unit,
    onExportColpkgToUri: (Uri) -> Unit,
    onImportSampleVisualApkg: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current

    val exportDeckOptions = remember(availableDecks) {
        listOf(LauncherViewModel.ALL_DECKS) + availableDecks.filter { it != LauncherViewModel.ALL_DECKS }
    }
    var exportTargetDeck by remember(selectedDeck, exportDeckOptions) {
        mutableStateOf(if (selectedDeck in exportDeckOptions) selectedDeck else LauncherViewModel.ALL_DECKS)
    }

    val openPackageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportFromUri(uri)
            onDismiss()
        }
    }

    val createApkgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) {
            onExportApkgToUri(uri, exportTargetDeck)
            onDismiss()
        }
    }

    val createColpkgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) {
            onExportColpkgToUri(uri)
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .neuRaised(
                    palette = palette,
                    cornerRadius = 26.dp,
                    elevation = 8.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.secondary
                )
                .clickable(enabled = false) {}
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
                .testTag("anki_package_import_export_modal"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ".APKG & .COLPKG STUDIO",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary
                    )
                    Text(
                        text = "Anki Package Import & Export",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .neuPressed(palette = palette, cornerRadius = 12.dp, ecoMode = ecoMode)
                        .clickable(onClick = onDismiss)
                        .testTag("package_modal_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close package studio",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 1. IMPORT SECTION (.apkg / .colpkg)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(palette = palette, cornerRadius = 18.dp, ecoMode = ecoMode)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "IMPORT ANKI DECK (.APKG) OR COLLECTION (.COLPKG)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary
                )
                Text(
                    text = "Parses Anki SQLite (collection.anki2 / anki21), media JSON, side-specific images, and Image Occlusion masks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .neuRaised(
                            palette = palette,
                            cornerRadius = 14.dp,
                            elevation = 4.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.primary
                        )
                        .clickable {
                            openPackageLauncher.launch(arrayOf("*/*", "application/zip", "application/octet-stream"))
                        }
                        .padding(vertical = 12.dp)
                        .testTag("import_apkg_colpkg_file_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = "Select .apkg or .colpkg file",
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Select .apkg or .colpkg File from Device",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.primary
                        )
                    }
                }

                // 1-Tap Sample Visual + Occlusion .apkg Package Import
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .neuRaised(
                            palette = palette,
                            cornerRadius = 14.dp,
                            elevation = 3.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.secondary.copy(alpha = 0.6f)
                        )
                        .clickable {
                            onImportSampleVisualApkg()
                            onDismiss()
                        }
                        .padding(vertical = 10.dp)
                        .testTag("import_sample_visual_apkg_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderZip,
                            contentDescription = "Import sample visual .apkg deck",
                            tint = palette.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Import Sample Visual + Occlusion .apkg Deck",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.secondary
                        )
                    }
                }
            }

            // 2. EXPORT .APKG DECK PACKAGE SECTION
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(palette = palette, cornerRadius = 18.dp, ecoMode = ecoMode)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "EXPORT DECK PACKAGE (.APKG)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondary
                )

                // Deck Filter Selector for .apkg export
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    exportDeckOptions.forEach { deck ->
                        val selected = exportTargetDeck == deck
                        Box(
                            modifier = Modifier
                                .then(
                                    if (selected) {
                                        Modifier.neuPressed(
                                            palette = palette,
                                            cornerRadius = 10.dp,
                                            ecoMode = ecoMode,
                                            accentBorder = palette.secondary
                                        )
                                    } else {
                                        Modifier.neuRaised(
                                            palette = palette,
                                            cornerRadius = 10.dp,
                                            elevation = 2.dp,
                                            ecoMode = ecoMode
                                        )
                                    }
                                )
                                .clickable { exportTargetDeck = deck }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = deck,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.secondary else palette.textSecondary
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .neuRaised(
                            palette = palette,
                            cornerRadius = 14.dp,
                            elevation = 4.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.secondary
                        )
                        .clickable {
                            val cleanSlug = exportTargetDeck
                                .lowercase()
                                .replace(Regex("[^a-z0-9]+"), "_")
                                .trim('_')
                                .ifBlank { "deck" }
                            createApkgLauncher.launch("neudeck_${cleanSlug}.apkg")
                        }
                        .padding(vertical = 12.dp)
                        .testTag("export_apkg_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileUpload,
                            contentDescription = "Export .apkg deck package",
                            tint = palette.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Export \"$exportTargetDeck\" as .apkg",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.secondary
                        )
                    }
                }
            }

            // 3. EXPORT .COLPKG FULL COLLECTION PACKAGE SECTION
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(palette = palette, cornerRadius = 18.dp, ecoMode = ecoMode)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "EXPORT FULL COLLECTION BACKUP (.COLPKG)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.tertiary
                )
                Text(
                    text = "Bundles all $totalCardsCount flashcards, SM-2 intervals, high-res media, occlusion rects, and launcher profile settings into a single .colpkg archive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .neuRaised(
                            palette = palette,
                            cornerRadius = 14.dp,
                            elevation = 4.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.tertiary
                        )
                        .clickable {
                            createColpkgLauncher.launch("neuanki_collection_backup.colpkg")
                        }
                        .padding(vertical = 12.dp)
                        .testTag("export_colpkg_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderZip,
                            contentDescription = "Export .colpkg collection package",
                            tint = palette.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Export Complete Collection (.colpkg)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.tertiary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FlashcardEditorModal(
    initialCard: AnkiFlashcard?,
    availableDecks: List<String>,
    onDismiss: () -> Unit,
    onSave: (
        deckName: String,
        front: String,
        back: String,
        hint: String,
        tagsRaw: String,
        frontImagePath: String,
        backImagePath: String,
        imageSideMode: String,
        occlusionRectsJson: String
    ) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current

    var deckName by remember(initialCard) {
        mutableStateOf(initialCard?.deckName ?: availableDecks.firstOrNull() ?: "Neuroscience Core")
    }
    var front by remember(initialCard) { mutableStateOf(initialCard?.front.orEmpty()) }
    var back by remember(initialCard) { mutableStateOf(initialCard?.back.orEmpty()) }
    var hint by remember(initialCard) { mutableStateOf(initialCard?.hint.orEmpty()) }
    var tagsRaw by remember(initialCard) {
        mutableStateOf(initialCard?.tags?.joinToString(", ").orEmpty())
    }
    var frontImagePath by remember(initialCard) { mutableStateOf(initialCard?.frontImagePath.orEmpty()) }
    var backImagePath by remember(initialCard) { mutableStateOf(initialCard?.backImagePath.orEmpty()) }
    var imageSideMode by remember(initialCard) {
        mutableStateOf(
            CardImageSideMode.fromRaw(initialCard?.imageSideMode)
        )
    }

    val occlusionMasks = remember(initialCard) {
        mutableStateListOf<ImageOcclusionMask>().apply {
            addAll(initialCard?.occlusionMasks.orEmpty())
        }
    }

    var validationError by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Pickers for Front Image and Back Image
    val frontPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                AnkiMediaAndPackageHelper.copyPickedImageToAnkiMedia(context, uri, "front")
                    .onSuccess { savedPath ->
                        frontImagePath = savedPath
                    }
                    .onFailure { err ->
                        validationError = err.localizedMessage ?: "Could not load selected front image"
                    }
            }
        }
    }

    val backPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                AnkiMediaAndPackageHelper.copyPickedImageToAnkiMedia(context, uri, "back")
                    .onSuccess { savedPath ->
                        backImagePath = savedPath
                    }
                    .onFailure { err ->
                        validationError = err.localizedMessage ?: "Could not load selected back image"
                    }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .neuRaised(
                    palette = palette,
                    cornerRadius = 26.dp,
                    elevation = 8.dp,
                    ecoMode = ecoMode
                )
                .clickable(enabled = false) {}
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialCard == null) "New Anki Flashcard" else "Edit Anki Flashcard",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .neuPressed(palette = palette, cornerRadius = 12.dp, ecoMode = ecoMode)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Cancel card editing",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (availableDecks.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableDecks.forEach { existingDeck ->
                        val selected = deckName == existingDeck
                        Box(
                            modifier = Modifier
                                .then(
                                    if (selected) {
                                        Modifier.neuPressed(
                                            palette = palette,
                                            cornerRadius = 10.dp,
                                            ecoMode = ecoMode,
                                            accentBorder = palette.secondary
                                        )
                                    } else {
                                        Modifier.neuRaised(
                                            palette = palette,
                                            cornerRadius = 10.dp,
                                            elevation = 2.dp,
                                            ecoMode = ecoMode
                                        )
                                    }
                                )
                                .clickable { deckName = existingDeck }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = existingDeck,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.secondary else palette.textSecondary
                            )
                        }
                    }
                }
            }

            NeuInputField(
                label = "DECK NAME (1–60 chars)",
                value = deckName,
                onValueChange = { deckName = it.take(60) },
                placeholder = "e.g., Neuroscience Core",
                tag = "editor_deck_input"
            )

            NeuInputField(
                label = "FRONT PROMPT / QUESTION (1–500 chars)",
                value = front,
                onValueChange = { front = it.take(500) },
                placeholder = "Enter question or active recall prompt...",
                minHeightDp = 64,
                tag = "editor_front_input"
            )

            NeuInputField(
                label = "BACK ANSWER / EXPLANATION (1–1500 chars)",
                value = back,
                onValueChange = { back = it.take(1500) },
                placeholder = "Enter full answer or mechanism...",
                minHeightDp = 82,
                tag = "editor_back_input"
            )

            // SIDE-SPECIFIC CARD IMAGES & IMAGE OCCLUSION STUDIO
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(palette = palette, cornerRadius = 16.dp, ecoMode = ecoMode)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "SIDE-SPECIFIC IMAGES & IMAGE OCCLUSION",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary
                )

                // Image Side Placement Mode Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardImageSideMode.entries.forEach { mode ->
                        val selected = imageSideMode == mode
                        Box(
                            modifier = Modifier
                                .then(
                                    if (selected) {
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
                                            ecoMode = ecoMode
                                        )
                                    }
                                )
                                .clickable { imageSideMode = mode }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("editor_side_mode_${mode.name.lowercase()}")
                        ) {
                            Text(
                                text = mode.shortTag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) palette.primary else palette.textSecondary
                            )
                        }
                    }
                }

                // Front Image & Back Image Picker Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Front Side Image Picker
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .neuRaised(
                                palette = palette,
                                cornerRadius = 12.dp,
                                elevation = 3.dp,
                                ecoMode = ecoMode,
                                accentBorder = if (frontImagePath.isNotBlank()) palette.primary else null
                            )
                            .clickable {
                                frontPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .testTag("editor_pick_front_image_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = "Pick Front Image",
                                    tint = palette.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (frontImagePath.isNotBlank()) "Front Img ✓" else "Front Image",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (frontImagePath.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Remove front image",
                                    tint = palette.againColor,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { frontImagePath = "" }
                                )
                            }
                        }
                    }

                    // Back Side Image Picker
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .neuRaised(
                                palette = palette,
                                cornerRadius = 12.dp,
                                elevation = 3.dp,
                                ecoMode = ecoMode,
                                accentBorder = if (backImagePath.isNotBlank()) palette.secondary else null
                            )
                            .clickable {
                                backPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .testTag("editor_pick_back_image_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = "Pick Back Image",
                                    tint = palette.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (backImagePath.isNotBlank()) "Back Img ✓" else "Back Image",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (backImagePath.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Remove back image",
                                    tint = palette.againColor,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { backImagePath = "" }
                                )
                            }
                        }
                    }
                }

                // Built-in High-Resolution Diagram Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnkiMediaAndPackageHelper.builtinDiagramPresets.forEach { (presetId, presetLabel) ->
                        val isFrontPreset = frontImagePath == presetId
                        Box(
                            modifier = Modifier
                                .neuRaised(
                                    palette = palette,
                                    cornerRadius = 9.dp,
                                    elevation = 2.dp,
                                    ecoMode = ecoMode,
                                    accentBorder = if (isFrontPreset) palette.secondary else null
                                )
                                .clickable {
                                    frontImagePath = presetId
                                    if (imageSideMode == CardImageSideMode.OCCLUDED_FRONT_REVEALED_BACK) {
                                        backImagePath = presetId
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "+ $presetLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isFrontPreset) palette.secondary else palette.textSecondary
                            )
                        }
                    }
                }

                // Interactive Visual Image Occlusion Mask Drawer when an image is attached
                val occlusionSourcePath = frontImagePath.ifBlank { backImagePath }
                val occlusionPreviewBitmap = remember(context, occlusionSourcePath, palette.specKey) {
                    occlusionSourcePath.takeIf { it.isNotBlank() }?.let {
                        AnkiMediaAndPackageHelper.loadCardImageBitmap(context, it, palette)
                    }
                }

                if (occlusionPreviewBitmap != null) {
                    val aspect = remember(occlusionPreviewBitmap) {
                        val w = occlusionPreviewBitmap.width.coerceAtLeast(1)
                        val h = occlusionPreviewBitmap.height.coerceAtLeast(1)
                        (w.toFloat() / h.toFloat()).coerceIn(0.6f, 2.4f)
                    }
                    var dragStartNorm by remember { mutableStateOf<Offset?>(null) }
                    var dragCurrentNorm by remember { mutableStateOf<Offset?>(null) }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TAP OR DRAG ON IMAGE TO ADD OCCLUSION MASKS (${occlusionMasks.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.surface)
                                        .clickable {
                                            val idx = occlusionMasks.size + 1
                                            val offsetStep = ((idx - 1) % 3) * 0.24f
                                            occlusionMasks.add(
                                                ImageOcclusionMask(
                                                    id = "mask_${UUID.randomUUID().toString().take(5)}",
                                                    normX = (0.18f + offsetStep).coerceAtMost(0.68f),
                                                    normY = (0.28f + ((idx - 1) % 2) * 0.22f).coerceAtMost(0.72f),
                                                    normW = 0.26f,
                                                    normH = 0.18f,
                                                    label = "#$idx ?",
                                                    isTarget = true
                                                )
                                            )
                                            imageSideMode = CardImageSideMode.OCCLUDED_FRONT_REVEALED_BACK
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("editor_add_occlusion_box_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = "Add occlusion box",
                                            tint = palette.secondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Add Box",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.secondary
                                        )
                                    }
                                }

                                if (occlusionMasks.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.surface)
                                            .clickable { occlusionMasks.clear() }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                            .testTag("editor_clear_occlusion_boxes_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Clear occlusion boxes",
                                                tint = palette.againColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Clear",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.againColor
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Interactive Image Occlusion Drawing Canvas
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(aspect)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surfaceRecessed)
                                .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .pointerInput(occlusionPreviewBitmap) {
                                    detectTapGestures { tapOffset ->
                                        val w = size.width.coerceAtLeast(1).toFloat()
                                        val h = size.height.coerceAtLeast(1).toFloat()
                                        val normX = (tapOffset.x / w - 0.13f).coerceIn(0.02f, 0.72f)
                                        val normY = (tapOffset.y / h - 0.09f).coerceIn(0.02f, 0.80f)
                                        val nextNum = occlusionMasks.size + 1
                                        occlusionMasks.add(
                                            ImageOcclusionMask(
                                                id = "tap_${UUID.randomUUID().toString().take(5)}",
                                                normX = normX,
                                                normY = normY,
                                                normW = 0.26f,
                                                normH = 0.18f,
                                                label = "#$nextNum ?",
                                                isTarget = true
                                            )
                                        )
                                        imageSideMode = CardImageSideMode.OCCLUDED_FRONT_REVEALED_BACK
                                    }
                                }
                                .pointerInput(occlusionPreviewBitmap) {
                                    detectDragGestures(
                                        onDragStart = { startOffset ->
                                            val w = size.width.coerceAtLeast(1).toFloat()
                                            val h = size.height.coerceAtLeast(1).toFloat()
                                            val norm = Offset(
                                                (startOffset.x / w).coerceIn(0f, 1f),
                                                (startOffset.y / h).coerceIn(0f, 1f)
                                            )
                                            dragStartNorm = norm
                                            dragCurrentNorm = norm
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val w = size.width.coerceAtLeast(1).toFloat()
                                            val h = size.height.coerceAtLeast(1).toFloat()
                                            dragCurrentNorm = Offset(
                                                (change.position.x / w).coerceIn(0f, 1f),
                                                (change.position.y / h).coerceIn(0f, 1f)
                                            )
                                        },
                                        onDragEnd = {
                                            val start = dragStartNorm
                                            val end = dragCurrentNorm
                                            if (start != null && end != null) {
                                                val left = min(start.x, end.x).coerceIn(0f, 0.92f)
                                                val top = min(start.y, end.y).coerceIn(0f, 0.92f)
                                                val widthNorm = max(0.10f, abs(end.x - start.x)).coerceAtMost(1f - left)
                                                val heightNorm = max(0.08f, abs(end.y - start.y)).coerceAtMost(1f - top)
                                                val nextNum = occlusionMasks.size + 1
                                                occlusionMasks.add(
                                                    ImageOcclusionMask(
                                                        id = "drag_${UUID.randomUUID().toString().take(5)}",
                                                        normX = left,
                                                        normY = top,
                                                        normW = widthNorm,
                                                        normH = heightNorm,
                                                        label = "#$nextNum ?",
                                                        isTarget = true
                                                    )
                                                )
                                                imageSideMode = CardImageSideMode.OCCLUDED_FRONT_REVEALED_BACK
                                            }
                                            dragStartNorm = null
                                            dragCurrentNorm = null
                                        },
                                        onDragCancel = {
                                            dragStartNorm = null
                                            dragCurrentNorm = null
                                        }
                                    )
                                }
                        ) {
                            Image(
                                bitmap = occlusionPreviewBitmap,
                                contentDescription = "Interactive occlusion editor preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )

                            val previewMasks = buildList {
                                addAll(occlusionMasks)
                                val s = dragStartNorm
                                val e = dragCurrentNorm
                                if (s != null && e != null) {
                                    add(
                                        ImageOcclusionMask(
                                            id = "preview_drag",
                                            normX = min(s.x, e.x),
                                            normY = min(s.y, e.y),
                                            normW = max(0.06f, abs(e.x - s.x)),
                                            normH = max(0.06f, abs(e.y - s.y)),
                                            label = "NEW",
                                            isTarget = true
                                        )
                                    )
                                }
                            }

                            if (previewMasks.isNotEmpty()) {
                                ImageOcclusionOverlayCanvas(
                                    occlusionMasks = previewMasks,
                                    maskOcclusions = true,
                                    highlightRevealed = false,
                                    palette = palette
                                )
                            }
                        }
                    }
                }
            }

            NeuInputField(
                label = "OPTIONAL MNEMONIC HINT",
                value = hint,
                onValueChange = { hint = it.take(300) },
                placeholder = "Short cue shown before flipping...",
                tag = "editor_hint_input"
            )

            NeuInputField(
                label = "TAGS (comma-separated, up to 5)",
                value = tagsRaw,
                onValueChange = { tagsRaw = it },
                placeholder = "neuro, occlusion, exam",
                tag = "editor_tags_input"
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.againColor
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .neuRaised(
                        palette = palette,
                        cornerRadius = 16.dp,
                        elevation = 5.dp,
                        ecoMode = ecoMode,
                        accentBorder = palette.primary
                    )
                    .clickable {
                        if (front.isBlank() || back.isBlank()) {
                            validationError = "Both Front question and Back answer are required."
                        } else {
                            val effectiveBackImg = if (
                                imageSideMode == CardImageSideMode.OCCLUDED_FRONT_REVEALED_BACK &&
                                backImagePath.isBlank()
                            ) {
                                frontImagePath
                            } else {
                                backImagePath
                            }
                            onSave(
                                deckName,
                                front,
                                back,
                                hint,
                                tagsRaw,
                                frontImagePath,
                                effectiveBackImg,
                                imageSideMode.name,
                                ImageOcclusionMask.serializeList(occlusionMasks.toList())
                            )
                        }
                    }
                    .padding(vertical = 14.dp)
                    .testTag("editor_save_card_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (initialCard == null) "Save to Anki Deck" else "Update Flashcard",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.primary
                )
            }
        }
    }
}

@Composable
private fun NeuInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    minHeightDp: Int = 46,
    tag: String
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(minHeightDp.dp)
                .neuPressed(palette = palette, cornerRadius = 14.dp, ecoMode = ecoMode)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.TopStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                cursorBrush = SolidColor(palette.primary),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(tag)
            )
        }
    }
}
