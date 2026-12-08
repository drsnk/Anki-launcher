package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AnkiFlashcard
import com.example.data.BatteryTelemetry
import com.example.data.DockSide
import com.example.data.LauncherProfile
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.NeuThemeMode
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised

@Composable
fun LauncherSettingsSheet(
    profile: LauncherProfile,
    battery: BatteryTelemetry,
    onDismiss: () -> Unit,
    onSelectDockSide: (DockSide) -> Unit,
    onToggleCondensedThumbDock: () -> Unit,
    onSelectTheme: (NeuThemeMode) -> Unit,
    onToggleEcoMode: () -> Unit,
    onUpdateDailyGoal: (Long) -> Unit,
    onRestoreStarterDecks: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val currentDock = DockSide.fromRaw(profile.dockPosition)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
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
                .padding(22.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        text = "100% local SQLite storage · zero cloud dependencies",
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

            // 1. Reversible Vertical Dock Reposition (Right by Default vs Left) + Condensed Thumb Dock Toggle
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
                                "Condensed One-Thumb Dock"
                            } else {
                                "Classic Full-Height Dock"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (profile.condensedThumbDock) {
                                "Compact dock anchored in lower thumb zone · toggle off for classic full-height"
                            } else {
                                "Full-height edge dock · toggle on for condensed one-handed thumb reach"
                            },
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

            // 2. Eye-Friendly Neuromorphic Color Palettes
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "EYE-FRIENDLY NEUROMORPHIC PALETTE",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary
                )
                NeuThemeMode.entries.forEach { mode ->
                    val selected = profile.themeMode == mode.name
                    val mod = if (selected) {
                        Modifier.neuPressed(
                            palette = palette,
                            cornerRadius = 16.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.primary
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
                            .then(mod)
                            .clickable { onSelectTheme(mode) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("settings_theme_${mode.name.lowercase()}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) palette.primary else palette.textPrimary
                            )
                            Text(
                                text = mode.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                        if (selected) {
                            Text(
                                text = "ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary
                            )
                        }
                    }
                }
            }

            // 3. High-Performance Battery Efficiency Toggle & Live Telemetry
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
                            text = "Battery: ${battery.percentage}% · ${battery.voltageMv}mV · ${battery.temperatureCelsius}°C",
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

            // 4. Daily Anki Spaced-Repetition Goal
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

            // 5. Restore Starter Decks Row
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
fun FlashcardEditorModal(
    initialCard: AnkiFlashcard?,
    availableDecks: List<String>,
    onDismiss: () -> Unit,
    onSave: (deckName: String, front: String, back: String, hint: String, tagsRaw: String) -> Unit
) {
    BackHandler(onBack = onDismiss)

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
    var validationError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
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
                .padding(22.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                minHeightDp = 72,
                tag = "editor_front_input"
            )

            NeuInputField(
                label = "BACK ANSWER / EXPLANATION (1–1500 chars)",
                value = back,
                onValueChange = { back = it.take(1500) },
                placeholder = "Enter full answer or mechanism...",
                minHeightDp = 92,
                tag = "editor_back_input"
            )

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
                placeholder = "neuro, memory, exam",
                tag = "editor_tags_input"
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.againColor
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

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
                            onSave(deckName, front, back, hint, tagsRaw)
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
