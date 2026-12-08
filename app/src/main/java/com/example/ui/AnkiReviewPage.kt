package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AnkiFlashcard
import com.example.data.LauncherProfile
import com.example.data.ReviewRating
import com.example.data.Sm2Scheduler
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.NeuPalette
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised
import java.util.Locale

@Composable
fun AnkiReviewPage(
    profile: LauncherProfile,
    flashcards: List<AnkiFlashcard>,
    selectedDeck: String,
    isCardFlipped: Boolean,
    showHint: Boolean,
    studyAheadMode: Boolean,
    onSelectDeck: (String) -> Unit,
    onFlipCard: () -> Unit,
    onRevealHint: () -> Unit,
    onToggleStudyAhead: (Boolean) -> Unit,
    onRateCard: (AnkiFlashcard, ReviewRating) -> Unit,
    onAddCardClick: () -> Unit,
    onEditCardClick: (AnkiFlashcard) -> Unit,
    onDeleteCardClick: (String) -> Unit,
    onRestoreStarterDecks: () -> Unit,
    onBackToHome: () -> Unit
) {
    BackHandler(onBack = onBackToHome)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val nowMillis = System.currentTimeMillis()

    val deckNames = remember(flashcards) {
        listOf(LauncherViewModel.ALL_DECKS) + flashcards.map { it.deckName }.distinct().sorted()
    }

    val deckCards = remember(flashcards, selectedDeck) {
        if (selectedDeck == LauncherViewModel.ALL_DECKS) {
            flashcards
        } else {
            flashcards.filter { it.deckName == selectedDeck }
        }
    }

    val dueCards = remember(deckCards, nowMillis) {
        deckCards.filter { it.dueEpochMillis <= nowMillis }.sortedBy { it.dueEpochMillis }
    }

    val activeQueue = remember(dueCards, deckCards, studyAheadMode) {
        if (dueCards.isNotEmpty() || !studyAheadMode) {
            dueCards
        } else {
            deckCards.sortedBy { it.dueEpochMillis }
        }
    }

    val currentCard = activeQueue.firstOrNull()

    val newCount = remember(deckCards) { deckCards.count { it.cardState == "NEW" } }
    val learningCount = remember(deckCards) {
        deckCards.count { it.cardState == "LEARNING" || it.cardState == "RELEARNING" }
    }
    val reviewDueCount = remember(dueCards) {
        dueCards.count { it.cardState == "REVIEW" }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Header Bar: Deck Selector Pills + "+ New Card" Neuromorphic Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                deckNames.forEach { deck ->
                    val isSelected = deck == selectedDeck
                    val chipMod = if (isSelected) {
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
                        modifier = chipMod
                            .clickable { onSelectDeck(deck) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("deck_chip_$deck")
                    ) {
                        Text(
                            text = deck,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) palette.secondary else palette.textSecondary
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .neuRaised(
                        palette = palette,
                        cornerRadius = 14.dp,
                        elevation = 4.dp,
                        ecoMode = ecoMode,
                        accentBorder = palette.primary
                    )
                    .clickable(onClick = onAddCardClick)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("anki_add_card_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Create new Anki flashcard",
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Card",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primary
                    )
                }
            }
        }

        // 2. Spaced-Repetition Queue Metrics Bar (New / Learn / Due / Today)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .neuPressed(palette = palette, cornerRadius = 16.dp, ecoMode = ecoMode)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            QueueCountBadge(label = "NEW", count = newCount, color = palette.tertiary)
            QueueCountBadge(label = "LEARN", count = learningCount, color = palette.hardColor)
            QueueCountBadge(label = "DUE", count = reviewDueCount, color = palette.goodColor)
            QueueCountBadge(
                label = "TODAY",
                count = profile.reviewedToday.toInt(),
                color = palette.secondary
            )
        }

        // 3. Main Interactive Flashcard Area or Completed State
        if (currentCard != null) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Tactile Neuromorphic Flashcard Container
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .neuRaised(
                            palette = palette,
                            cornerRadius = 26.dp,
                            elevation = 7.dp,
                            ecoMode = ecoMode,
                            accentBorder = if (isCardFlipped) palette.primary else null
                        )
                        .clickable(onClick = onFlipCard)
                        .padding(22.dp)
                        .testTag("anki_flashcard_surface")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top Metadata Row (Deck name, Ease Factor, Edit/Delete)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .neuPressed(palette = palette, cornerRadius = 8.dp, ecoMode = ecoMode)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = currentCard.deckName.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.secondary
                                    )
                                }
                                val easeFormatted = String.format(
                                    Locale.US,
                                    "%.2fx",
                                    currentCard.easeFactorPermille / 1000.0
                                )
                                Text(
                                    text = "${currentCard.cardState} · EF $easeFormatted · ${currentCard.intervalDays}d",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .neuPressed(palette = palette, cornerRadius = 10.dp, ecoMode = ecoMode)
                                        .clickable { onEditCardClick(currentCard) }
                                        .testTag("anki_edit_card_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit flashcard",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .neuPressed(palette = palette, cornerRadius = 10.dp, ecoMode = ecoMode)
                                        .clickable { onDeleteCardClick(currentCard.id) }
                                        .testTag("anki_delete_card_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete flashcard",
                                        tint = palette.againColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Question (Front) & Answer (Back) Content
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "PROMPT",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary
                            )
                            Text(
                                text = currentCard.front,
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.textPrimary
                            )

                            if (currentCard.hint.isNotBlank() && !isCardFlipped) {
                                if (!showHint) {
                                    Row(
                                        modifier = Modifier
                                            .neuPressed(palette = palette, cornerRadius = 12.dp, ecoMode = ecoMode)
                                            .clickable(onClick = onRevealHint)
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("anki_reveal_hint_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lightbulb,
                                            contentDescription = "Show mnemonic hint",
                                            tint = palette.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Reveal Mnemonic Hint",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.secondary
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .neuPressed(palette = palette, cornerRadius = 14.dp, ecoMode = ecoMode)
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            text = "Hint: ${currentCard.hint}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.secondary
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = isCardFlipped) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                                    Text(
                                        text = "ANSWER",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.secondary
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .neuPressed(palette = palette, cornerRadius = 18.dp, ecoMode = ecoMode)
                                            .padding(16.dp)
                                    ) {
                                        Text(
                                            text = currentCard.back,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Bottom Tags & Flip Prompt
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                currentCard.tags.take(3).forEach { tag ->
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.TouchApp,
                                    contentDescription = null,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isCardFlipped) "Tap to hide answer" else "Tap card to reveal answer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }

                // 4. Spaced-Repetition Rating Controls (Again / Hard / Good / Easy)
                if (!isCardFlipped) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .neuRaised(
                                palette = palette,
                                cornerRadius = 20.dp,
                                elevation = 5.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.primary
                            )
                            .clickable(onClick = onFlipCard)
                            .padding(vertical = 16.dp)
                            .testTag("anki_show_answer_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "SHOW ANSWER",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.primary
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Sm2RatingButton(
                            modifier = Modifier.weight(1f),
                            rating = ReviewRating.AGAIN,
                            intervalLabel = Sm2Scheduler.previewIntervalLabel(currentCard, ReviewRating.AGAIN),
                            accentColor = palette.againColor,
                            palette = palette,
                            ecoMode = ecoMode,
                            onClick = { onRateCard(currentCard, ReviewRating.AGAIN) },
                            tag = "rate_button_again"
                        )
                        Sm2RatingButton(
                            modifier = Modifier.weight(1f),
                            rating = ReviewRating.HARD,
                            intervalLabel = Sm2Scheduler.previewIntervalLabel(currentCard, ReviewRating.HARD),
                            accentColor = palette.hardColor,
                            palette = palette,
                            ecoMode = ecoMode,
                            onClick = { onRateCard(currentCard, ReviewRating.HARD) },
                            tag = "rate_button_hard"
                        )
                        Sm2RatingButton(
                            modifier = Modifier.weight(1f),
                            rating = ReviewRating.GOOD,
                            intervalLabel = Sm2Scheduler.previewIntervalLabel(currentCard, ReviewRating.GOOD),
                            accentColor = palette.goodColor,
                            palette = palette,
                            ecoMode = ecoMode,
                            onClick = { onRateCard(currentCard, ReviewRating.GOOD) },
                            tag = "rate_button_good"
                        )
                        Sm2RatingButton(
                            modifier = Modifier.weight(1f),
                            rating = ReviewRating.EASY,
                            intervalLabel = Sm2Scheduler.previewIntervalLabel(currentCard, ReviewRating.EASY),
                            accentColor = palette.easyColor,
                            palette = palette,
                            ecoMode = ecoMode,
                            onClick = { onRateCard(currentCard, ReviewRating.EASY) },
                            tag = "rate_button_easy"
                        )
                    }
                }
            }
        } else {
            // All Due Cards Reviewed / Empty Deck State with Generated Art Banner
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .neuRaised(
                        palette = palette,
                        cornerRadius = 26.dp,
                        elevation = 6.dp,
                        ecoMode = ecoMode
                    )
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_anki_zen_banner_1796665723200),
                        contentDescription = "Anki deck completed zen illustration",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clip(RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.Crop
                    )

                    Icon(
                        imageVector = Icons.Outlined.CheckCircleOutline,
                        contentDescription = "Queue complete",
                        tint = palette.primary,
                        modifier = Modifier.size(32.dp)
                    )

                    Text(
                        text = if (deckCards.isEmpty()) {
                            "No Cards in This Deck Yet"
                        } else {
                            "Spaced-Repetition Queue Complete!"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = if (deckCards.isEmpty()) {
                            "Create a custom flashcard or restore the curated starter Anki decks."
                        } else {
                            "You have reviewed all due cards in $selectedDeck for now. Activate Study Ahead to practice upcoming cards early."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (deckCards.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .neuRaised(
                                        palette = palette,
                                        cornerRadius = 16.dp,
                                        elevation = 4.dp,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.primary
                                    )
                                    .clickable { onToggleStudyAhead(true) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("anki_study_ahead_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FastForward,
                                        contentDescription = "Study ahead",
                                        tint = palette.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Study Ahead (${deckCards.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.primary
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .neuRaised(
                                        palette = palette,
                                        cornerRadius = 16.dp,
                                        elevation = 4.dp,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.secondary
                                    )
                                    .clickable(onClick = onRestoreStarterDecks)
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("anki_restore_starter_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Restore starter decks",
                                        tint = palette.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Load Starter Decks",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.secondary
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

@Composable
private fun QueueCountBadge(
    label: String,
    count: Int,
    color: Color
) {
    val palette = LocalNeuPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun Sm2RatingButton(
    modifier: Modifier,
    rating: ReviewRating,
    intervalLabel: String,
    accentColor: Color,
    palette: NeuPalette,
    ecoMode: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .neuRaised(
                palette = palette,
                cornerRadius = 16.dp,
                elevation = 4.dp,
                ecoMode = ecoMode,
                accentBorder = accentColor
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = intervalLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Text(
                text = rating.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}
