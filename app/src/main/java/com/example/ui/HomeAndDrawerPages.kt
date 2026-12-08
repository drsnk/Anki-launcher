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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnkiFlashcard
import com.example.data.BatteryTelemetry
import com.example.data.LaunchableApp
import com.example.data.LauncherProfile
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.paletteForMode
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MinimalistHomePage(
    profile: LauncherProfile,
    flashcards: List<AnkiFlashcard>,
    battery: BatteryTelemetry,
    allApps: List<LaunchableApp>,
    onOpenAnkiPage: () -> Unit,
    onOpenAppDrawer: () -> Unit,
    onLaunchApp: (LaunchableApp) -> Unit,
    onToggleEcoMode: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current

    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(ecoMode) {
        // Low-frequency clock refresh (every 15s, or 30s in Eco mode) for maximum battery efficiency
        val interval = if (ecoMode) 30_000L else 15_000L
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            delay(interval)
        }
    }

    val timeFormatted = remember(currentTimeMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(currentTimeMillis))
    }
    val dateFormatted = remember(currentTimeMillis) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(currentTimeMillis))
    }

    val dueCards = remember(flashcards, currentTimeMillis) {
        flashcards.filter { it.dueEpochMillis <= currentTimeMillis }
    }
    val nextDueCard = dueCards.firstOrNull() ?: flashcards.firstOrNull()
    val goalProgress = remember(profile.reviewedToday, profile.dailyGoal) {
        val goal = profile.dailyGoal.coerceAtLeast(1L)
        (profile.reviewedToday.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Minimalist Neuromorphic Timepiece & Battery Efficiency HUD
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = 24.dp,
                    elevation = 6.dp,
                    ecoMode = ecoMode
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = timeFormatted,
                            style = MaterialTheme.typography.displayLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = dateFormatted.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primary
                        )
                    }

                    // Battery Efficiency & Eco Render Pill
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .neuPressed(
                                    palette = palette,
                                    cornerRadius = 14.dp,
                                    ecoMode = ecoMode
                                )
                                .clickable(onClick = onToggleEcoMode)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("home_battery_eco_pill"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (battery.charging) {
                                    Icons.Outlined.BatteryChargingFull
                                } else {
                                    Icons.Outlined.BatterySaver
                                },
                                contentDescription = "Battery efficiency status",
                                tint = if (ecoMode) palette.primary else palette.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${battery.percentage}% · ${battery.temperatureCelsius}°C",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary
                            )
                        }

                        Text(
                            text = if (ecoMode) "ECO RENDER ON · 0W IDLE" else "${paletteForMode(profile.themeMode).mode.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ecoMode) palette.primary else palette.textMuted
                        )
                    }
                }

                // Quick Status Bar inside Clock card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalFireDepartment,
                            contentDescription = "Anki review streak",
                            tint = palette.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${profile.streakDays}d Anki Streak · ${profile.reviewedToday}/${profile.dailyGoal} today",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .neuRaised(palette = palette, cornerRadius = 10.dp, elevation = 2.dp, ecoMode = ecoMode)
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("home_theme_settings_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Customize launcher",
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Customize",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // 2. Integrated Right-Sided Anki Flashcard Quick-Review Bridge Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = 24.dp,
                    elevation = 6.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.secondary.copy(alpha = 0.55f)
                )
                .clickable(onClick = onOpenAnkiPage)
                .padding(20.dp)
                .testTag("home_anki_quick_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .neuPressed(palette = palette, cornerRadius = 10.dp, ecoMode = ecoMode),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Style,
                                contentDescription = "Anki Flashcard Review",
                                tint = palette.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "ANKI RIGHT-PAGE STUDIO",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondary
                            )
                            Text(
                                text = if (dueCards.isNotEmpty()) {
                                    "${dueCards.size} Flashcards Due Now"
                                } else {
                                    "All Caught Up · ${flashcards.size} Total Cards"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .neuPressed(
                                palette = palette,
                                cornerRadius = 12.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.secondary
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Review",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.secondary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = "Open right-side Anki page",
                                tint = palette.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                // Next Card Preview in Recessed Neuromorphic Well
                if (nextDueCard != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .neuPressed(palette = palette, cornerRadius = 16.dp, ecoMode = ecoMode)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "NEXT UP · ${nextDueCard.deckName.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary
                            )
                            Text(
                                text = nextDueCard.cardState,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                        Text(
                            text = nextDueCard.front,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Daily Goal Progress Bar
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Daily Spaced-Repetition Goal",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                        Text(
                            text = "${(goalProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .neuPressed(palette = palette, cornerRadius = 4.dp, ecoMode = ecoMode)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(goalProgress.coerceAtLeast(0.04f))
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.primary)
                        )
                    }
                }
            }
        }

        // 3. Minimalist Speed-Dial Apps Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = 24.dp,
                    elevation = 5.dp,
                    ecoMode = ecoMode
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bolt,
                        contentDescription = "Instant speed launch",
                        tint = palette.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "SPEED LAUNCH",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .neuPressed(palette = palette, cornerRadius = 10.dp, ecoMode = ecoMode)
                        .clickable(onClick = onOpenAppDrawer)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("home_open_drawer_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "All Apps (${allApps.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Scroll down to app drawer",
                            tint = palette.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            val topApps = remember(allApps) { allApps.take(6) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                topApps.chunked(2).forEach { rowApps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowApps.forEach { app ->
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .neuPressed(
                                        palette = palette,
                                        cornerRadius = 16.dp,
                                        ecoMode = ecoMode
                                    )
                                    .clickable { onLaunchApp(app) }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .testTag("speed_app_${app.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = app.icon,
                                    contentDescription = app.label,
                                    tint = palette.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (rowApps.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MinimalistAppDrawerPage(
    allApps: List<LaunchableApp>,
    pinnedIds: Set<String>,
    onLaunchApp: (LaunchableApp) -> Unit,
    onToggleDockPin: (String) -> Unit,
    onBackToHome: () -> Unit
) {
    BackHandler(onBack = onBackToHome)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val categories = remember(allApps) {
        listOf("All") + allApps.map { it.category }.distinct()
    }

    val filteredApps = remember(allApps, searchQuery, selectedCategory) {
        allApps.filter { app ->
            val matchesCategory = selectedCategory == "All" || app.category == selectedCategory
            val matchesQuery = searchQuery.isBlank() ||
                app.label.contains(searchQuery.trim(), ignoreCase = true) ||
                app.category.contains(searchQuery.trim(), ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Recessed Neuromorphic Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .neuPressed(palette = palette, cornerRadius = 18.dp, ecoMode = ecoMode)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search installed apps",
                tint = palette.primary,
                modifier = Modifier.size(20.dp)
            )
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Instant app filter (${allApps.size} apps)...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.primary),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_search_input")
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Clear search query",
                    tint = palette.textSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { searchQuery = "" }
                )
            }
        }

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { category ->
                val isSelected = category == selectedCategory
                val chipMod = if (isSelected) {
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
                    modifier = chipMod
                        .clickable { selectedCategory = category }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) palette.primary else palette.textSecondary
                    )
                }
            }
        }

        // Minimalist High-Speed App List with Vertical Dock Pin Toggle
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("drawer_app_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredApps, key = { it.id }) { app ->
                val isPinned = app.id in pinnedIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuRaised(
                            palette = palette,
                            cornerRadius = 18.dp,
                            elevation = 4.dp,
                            ecoMode = ecoMode
                        )
                        .clickable { onLaunchApp(app) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .neuPressed(palette = palette, cornerRadius = 13.dp, ecoMode = ecoMode),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = app.icon,
                                contentDescription = app.label,
                                tint = palette.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = app.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }

                    // Pin / Unpin to Vertical Dock Button
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .minimumInteractiveComponentSize()
                            .then(
                                if (isPinned) {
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
                            )
                            .clickable { onToggleDockPin(app.id) }
                            .testTag("pin_dock_${app.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = if (isPinned) "Unpin from vertical dock" else "Pin to vertical dock",
                            tint = if (isPinned) palette.primary else palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
