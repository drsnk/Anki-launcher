package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AdaptiveCardSizeMode
import com.example.data.AnkiFlashcard
import com.example.data.AnkiMediaAndPackageHelper
import com.example.data.DockShapeStyle
import com.example.data.ImageOcclusionMask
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
    studyCardCursorIndex: Int = 0,
    onSelectDeck: (String) -> Unit,
    onStepCardCursor: (Int) -> Unit = {},
    onFlipCard: () -> Unit,
    onRevealHint: () -> Unit,
    onToggleStudyAhead: (Boolean) -> Unit,
    onRateCard: (AnkiFlashcard, ReviewRating) -> Unit,
    onAddCardClick: () -> Unit,
    onEditCardClick: (AnkiFlashcard) -> Unit,
    onDeleteCardClick: (String) -> Unit,
    onOpenPackageHubClick: () -> Unit,
    onCycleCardSizeMode: () -> Unit,
    onRestoreStarterDecks: () -> Unit,
    onBackToHome: () -> Unit,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL
) {
    BackHandler(onBack = onBackToHome)

    val context = LocalContext.current
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val nowMillis = System.currentTimeMillis()
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val chipRadius = if (isCircular) 50.dp else 4.dp
    val cardRadius = if (isCircular) 24.dp else 6.dp
    val buttonRadius = if (isCircular) 50.dp else 6.dp
    val sizeMode = remember(profile.adaptiveCardSizeMode) {
        AdaptiveCardSizeMode.fromRaw(profile.adaptiveCardSizeMode)
    }

    val deckNames = remember(flashcards) {
        listOf(LauncherViewModel.ALL_DECKS) + LauncherViewModel.buildDecksAndSubdecks(flashcards)
    }

    val deckCards = remember(flashcards, selectedDeck) {
        LauncherViewModel.filterCardsForDeckOrSubdeck(flashcards, selectedDeck)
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

    val safeCardIndex = remember(activeQueue, studyCardCursorIndex) {
        if (activeQueue.isEmpty()) 0
        else ((studyCardCursorIndex % activeQueue.size) + activeQueue.size) % activeQueue.size
    }
    val currentCard = if (activeQueue.isEmpty()) null else activeQueue[safeCardIndex]

    val newCount = remember(deckCards) { deckCards.count { it.cardState == "NEW" } }
    val learningCount = remember(deckCards) {
        deckCards.count { it.cardState == "LEARNING" || it.cardState == "RELEARNING" }
    }
    val reviewDueCount = remember(dueCards) {
        dueCards.count { it.cardState == "REVIEW" }
    }

    val deckScrollState = rememberScrollState()
    androidx.compose.runtime.LaunchedEffect(selectedDeck, deckNames) {
        val selectedIdx = deckNames.indexOf(selectedDeck).coerceAtLeast(0)
        val approxScrollPx = (selectedIdx * 165).coerceIn(0, deckScrollState.maxValue)
        deckScrollState.animateScrollTo(approxScrollPx)
    }

    // Track fullscreen zoom inspection lightbox for the active side's image
    var inspectLightboxCard by remember { mutableStateOf<Pair<AnkiFlashcard, Boolean>?>(null) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Header Bar: Deck Selector Pills + Adaptive Size Mode + .apkg/.colpkg Hub + "+ Card"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(deckScrollState),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                deckNames.forEach { deck ->
                    val isSelected = deck == selectedDeck
                    val isSubdeck = "::" in deck
                    val displayDeckLabel = if (isSubdeck) {
                        "↳ " + deck.substringAfterLast("::")
                    } else {
                        deck
                    }
                    val chipMod = if (isSelected) {
                        Modifier.neuPressed(
                            palette = palette,
                            cornerRadius = chipRadius,
                            ecoMode = ecoMode,
                            accentBorder = palette.secondary
                        )
                    } else {
                        Modifier.neuRaised(
                            palette = palette,
                            cornerRadius = chipRadius,
                            elevation = 2.dp,
                            ecoMode = ecoMode
                        )
                    }
                    Box(
                        modifier = chipMod
                            .clickable { onSelectDeck(deck) }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("deck_chip_$deck")
                    ) {
                        Text(
                            text = displayDeckLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) palette.secondary else palette.textSecondary
                        )
                    }
                }
            }

            // Adaptive Card Size Toggle (Auto Fit / Compact / Expanded)
            Box(
                modifier = Modifier
                    .neuPressed(
                        palette = palette,
                        cornerRadius = chipRadius,
                        ecoMode = ecoMode,
                        accentBorder = palette.tertiary.copy(alpha = 0.6f)
                    )
                    .clickable(onClick = onCycleCardSizeMode)
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .testTag("anki_adaptive_size_mode_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AspectRatio,
                        contentDescription = "Cycle adaptive study card size",
                        tint = palette.tertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = sizeMode.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.tertiary
                    )
                }
            }

            // .apkg / .colpkg Package Import & Export Button
            Box(
                modifier = Modifier
                    .neuRaised(
                        palette = palette,
                        cornerRadius = chipRadius,
                        elevation = 3.dp,
                        ecoMode = ecoMode,
                        accentBorder = palette.secondary
                    )
                    .clickable(onClick = onOpenPackageHubClick)
                    .padding(horizontal = 9.dp, vertical = 7.dp)
                    .testTag("anki_open_package_hub_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderZip,
                        contentDescription = "Import or export .apkg and .colpkg",
                        tint = palette.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "PKG",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.secondary
                    )
                }
            }

            // "+ Card" Button
            Box(
                modifier = Modifier
                    .neuRaised(
                        palette = palette,
                        cornerRadius = chipRadius,
                        elevation = 3.dp,
                        ecoMode = ecoMode,
                        accentBorder = palette.primary
                    )
                    .clickable(onClick = onAddCardClick)
                    .padding(horizontal = 9.dp, vertical = 7.dp)
                    .testTag("anki_add_card_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Create new Anki flashcard",
                        tint = palette.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Card",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary
                    )
                }
            }
        }

        // 2. Spaced-Repetition Queue Metrics Bar (New / Learn / Due / Today)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .neuPressed(palette = palette, cornerRadius = chipRadius, ecoMode = ecoMode)
                .padding(horizontal = 14.dp, vertical = 8.dp),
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

        // 3. Adaptive Study Card Area or Completed State
        if (currentCard != null) {
            // Strictly resolve ONLY the image that belongs on the currently displayed side!
            val activeSideImagePath = remember(
                currentCard.id,
                currentCard.frontImagePath,
                currentCard.backImagePath,
                currentCard.imageSideMode,
                currentCard.occlusionRectsJson,
                isCardFlipped
            ) {
                currentCard.imagePathForSide(isFlipped = isCardFlipped)
            }

            val activeSideBitmap = remember(context, activeSideImagePath, palette.specKey) {
                activeSideImagePath?.let { AnkiMediaAndPackageHelper.loadCardImageBitmap(context, it, palette) }
            }

            val shouldMaskOcclusions = remember(currentCard, isCardFlipped) {
                currentCard.shouldMaskOcclusionsOnSide(isFlipped = isCardFlipped)
            }
            val shouldHighlightRevealed = remember(currentCard, isCardFlipped) {
                currentCard.shouldHighlightRevealedOcclusionsOnSide(isFlipped = isCardFlipped)
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val viewportHeight = maxHeight
                val isWideViewport = maxWidth >= 540.dp
                val ratingBarReserve = 66.dp
                val availableCardMaxHeight = (viewportHeight - ratingBarReserve).coerceAtLeast(200.dp)

                // Compute adaptive min/max card height and max image height based on AdaptiveCardSizeMode
                val cardMinHeight: Dp = when (sizeMode) {
                    AdaptiveCardSizeMode.COMPACT -> 150.dp
                    AdaptiveCardSizeMode.AUTO_FIT -> if (activeSideBitmap != null || isCardFlipped) 245.dp else 175.dp
                    AdaptiveCardSizeMode.EXPANDED -> availableCardMaxHeight
                }
                val cardMaxHeight: Dp = when (sizeMode) {
                    AdaptiveCardSizeMode.COMPACT -> (availableCardMaxHeight * 0.84f).coerceAtLeast(230.dp)
                    AdaptiveCardSizeMode.AUTO_FIT -> availableCardMaxHeight
                    AdaptiveCardSizeMode.EXPANDED -> availableCardMaxHeight
                }
                val imageMaxViewportHeight: Dp = when (sizeMode) {
                    AdaptiveCardSizeMode.COMPACT -> (availableCardMaxHeight * 0.40f).coerceIn(130.dp, 210.dp)
                    AdaptiveCardSizeMode.AUTO_FIT -> (availableCardMaxHeight * 0.50f).coerceIn(160.dp, 300.dp)
                    AdaptiveCardSizeMode.EXPANDED -> (availableCardMaxHeight * 0.58f).coerceIn(185.dp, 350.dp)
                }

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Adaptive Study Card Container (centers & wraps content in AUTO_FIT/COMPACT, fills in EXPANDED)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        val cardSizingModifier = if (sizeMode == AdaptiveCardSizeMode.EXPANDED) {
                            Modifier
                                .fillMaxWidth()
                                .height(availableCardMaxHeight)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .wrapContentHeight()
                                .heightIn(min = cardMinHeight, max = cardMaxHeight)
                        }

                        Box(
                            modifier = cardSizingModifier
                                .neuRaised(
                                    palette = palette,
                                    cornerRadius = cardRadius,
                                    elevation = 6.dp,
                                    ecoMode = ecoMode,
                                    accentBorder = if (isCardFlipped) palette.secondary else palette.primary.copy(alpha = 0.45f)
                                )
                                .clickable(onClick = onFlipCard)
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                                .testTag("anki_flashcard_surface")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Top Metadata Row (Side Badge, Deck Name, Ease Factor, Edit/Delete)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .neuPressed(
                                                    palette = palette,
                                                    cornerRadius = 8.dp,
                                                    ecoMode = ecoMode,
                                                    accentBorder = if (isCardFlipped) palette.secondary else palette.primary
                                                )
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = if (isCardFlipped) "FRONT + BACK REVEALED" else "FRONT · PROMPT",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isCardFlipped) palette.secondary else palette.primary
                                            )
                                        }

                                        Text(
                                            text = currentCard.deckName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        val easeFormatted = String.format(
                                            Locale.US,
                                            "%.1fx",
                                            currentCard.easeFactorPermille / 1000.0
                                        )
                                        Text(
                                            text = "· ${currentCard.intervalDays}d ($easeFormatted)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (activeQueue.size > 1) {
                                            Row(
                                                modifier = Modifier
                                                    .neuPressed(
                                                        palette = palette,
                                                        cornerRadius = 10.dp,
                                                        ecoMode = ecoMode,
                                                        accentBorder = palette.tertiary.copy(alpha = 0.5f)
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                                    .testTag("anki_card_cursor_badge"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = "‹",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.tertiary,
                                                    modifier = Modifier
                                                        .clickable { onStepCardCursor(-1) }
                                                        .padding(horizontal = 3.dp)
                                                )
                                                Text(
                                                    text = "${safeCardIndex + 1}/${activeQueue.size}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.tertiary
                                                )
                                                Text(
                                                    text = "›",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.tertiary,
                                                    modifier = Modifier
                                                        .clickable { onStepCardCursor(1) }
                                                        .padding(horizontal = 3.dp)
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .neuPressed(palette = palette, cornerRadius = 10.dp, ecoMode = ecoMode)
                                                .clickable { onEditCardClick(currentCard) }
                                                .testTag("anki_edit_card_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = "Edit flashcard",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .neuPressed(palette = palette, cornerRadius = 10.dp, ecoMode = ecoMode)
                                                .clickable { onDeleteCardClick(currentCard.id) }
                                                .testTag("anki_delete_card_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Delete flashcard",
                                                tint = palette.againColor,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }

                                // FRONT OF THE CARD (ALWAYS VISIBLE & NEVER COLLAPSED OR HIDDEN)
                                val frontTextStyle = when {
                                    activeSideBitmap != null || currentCard.front.length > 140 -> MaterialTheme.typography.titleLarge
                                    sizeMode == AdaptiveCardSizeMode.COMPACT -> MaterialTheme.typography.titleLarge
                                    else -> MaterialTheme.typography.headlineMedium
                                }

                                if (!isCardFlipped && isWideViewport && activeSideBitmap != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = currentCard.front,
                                                style = frontTextStyle,
                                                color = palette.textPrimary,
                                                modifier = Modifier.testTag("anki_card_front_prompt_text")
                                            )
                                            FrontMnemonicHintSection(
                                                hint = currentCard.hint,
                                                showHint = showHint,
                                                palette = palette,
                                                ecoMode = ecoMode,
                                                onRevealHint = onRevealHint
                                            )
                                        }
                                        LegibleCardImageViewport(
                                            modifier = Modifier.weight(1.15f),
                                            bitmap = activeSideBitmap,
                                            occlusionMasks = currentCard.occlusionMasks,
                                            maskOcclusions = shouldMaskOcclusions,
                                            highlightRevealed = false,
                                            maxHeightDp = imageMaxViewportHeight,
                                            sideBadgeText = if (shouldMaskOcclusions) {
                                                "OCCLUDED (${currentCard.occlusionMasks.size} HIDDEN)"
                                            } else {
                                                "FRONT IMAGE"
                                            },
                                            palette = palette,
                                            ecoMode = ecoMode,
                                            onOpenFullscreen = {
                                                inspectLightboxCard = currentCard to false
                                            }
                                        )
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        // Full Front Question Text — remains completely uncollapsed when back is revealed!
                                        Text(
                                            text = currentCard.front,
                                            style = frontTextStyle,
                                            color = palette.textPrimary,
                                            modifier = Modifier.testTag("anki_card_front_prompt_text")
                                        )

                                        // Show Front-Side image ONLY when on the Front side (!isCardFlipped)
                                        if (!isCardFlipped && activeSideBitmap != null) {
                                            LegibleCardImageViewport(
                                                modifier = Modifier.fillMaxWidth(),
                                                bitmap = activeSideBitmap,
                                                occlusionMasks = currentCard.occlusionMasks,
                                                maskOcclusions = shouldMaskOcclusions,
                                                highlightRevealed = false,
                                                maxHeightDp = imageMaxViewportHeight,
                                                sideBadgeText = if (shouldMaskOcclusions) {
                                                    "OCCLUDED (${currentCard.occlusionMasks.size} HIDDEN)"
                                                } else {
                                                    "FRONT IMAGE"
                                                },
                                                palette = palette,
                                                ecoMode = ecoMode,
                                                onOpenFullscreen = {
                                                    inspectLightboxCard = currentCard to false
                                                }
                                            )
                                        }

                                        if (!isCardFlipped) {
                                            FrontMnemonicHintSection(
                                                hint = currentCard.hint,
                                                showHint = showHint,
                                                palette = palette,
                                                ecoMode = ecoMode,
                                                onRevealHint = onRevealHint
                                            )
                                        }
                                    }
                                }

                                // BACK OF THE CARD (Revealed smoothly BELOW the uncollapsed front prompt)
                                AnimatedVisibility(
                                    visible = isCardFlipped,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("anki_card_back_revealed_section"),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        HorizontalDivider(
                                            thickness = 1.dp,
                                            color = palette.secondary.copy(alpha = 0.45f)
                                        )

                                        // Show Back-Side or Revealed-Occlusion Image ONLY on the Back side
                                        if (isCardFlipped && activeSideBitmap != null) {
                                            LegibleCardImageViewport(
                                                modifier = Modifier.fillMaxWidth(),
                                                bitmap = activeSideBitmap,
                                                occlusionMasks = currentCard.occlusionMasks,
                                                maskOcclusions = false,
                                                highlightRevealed = shouldHighlightRevealed,
                                                maxHeightDp = imageMaxViewportHeight,
                                                sideBadgeText = if (shouldHighlightRevealed) {
                                                    "OCCLUSION REVEALED (${currentCard.occlusionMasks.size})"
                                                } else {
                                                    "BACK IMAGE"
                                                },
                                                palette = palette,
                                                ecoMode = ecoMode,
                                                onOpenFullscreen = {
                                                    inspectLightboxCard = currentCard to true
                                                }
                                            )
                                        }

                                        // Back Answer Text Container
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .neuPressed(
                                                    palette = palette,
                                                    cornerRadius = 16.dp,
                                                    ecoMode = ecoMode,
                                                    accentBorder = palette.secondary.copy(alpha = 0.55f)
                                                )
                                                .padding(14.dp)
                                        ) {
                                            Text(
                                                text = currentCard.back,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = palette.textPrimary
                                            )
                                        }
                                    }
                                }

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
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (isCardFlipped) "Tap card for Front" else "Tap card for Back",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 4. Spaced-Repetition Rating Controls (Again / Hard / Good / Easy)
                    if (!isCardFlipped) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .neuRaised(
                                    palette = palette,
                                    cornerRadius = buttonRadius,
                                    elevation = 5.dp,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.primary
                                )
                                .clickable(onClick = onFlipCard)
                                .padding(vertical = 14.dp)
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
                                cornerRadius = buttonRadius,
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
                                cornerRadius = buttonRadius,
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
                                cornerRadius = buttonRadius,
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
                                cornerRadius = buttonRadius,
                                onClick = { onRateCard(currentCard, ReviewRating.EASY) },
                                tag = "rate_button_easy"
                            )
                        }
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
                        cornerRadius = 24.dp,
                        elevation = 6.dp,
                        ecoMode = ecoMode
                    )
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_anki_zen_banner_1796665723200),
                        contentDescription = "Anki deck completed zen illustration",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop
                    )

                    Icon(
                        imageVector = Icons.Outlined.CheckCircleOutline,
                        contentDescription = "Queue complete",
                        tint = palette.primary,
                        modifier = Modifier.size(30.dp)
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
                            "Import an .apkg / .colpkg archive, create a custom card, or restore the starter decks."
                        } else {
                            "You have reviewed all due cards in $selectedDeck for now. Activate Study Ahead or import a new .apkg deck."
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
                                        cornerRadius = 14.dp,
                                        elevation = 4.dp,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.primary
                                    )
                                    .clickable { onToggleStudyAhead(true) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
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
                                        modifier = Modifier.size(16.dp)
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
                                        cornerRadius = 14.dp,
                                        elevation = 4.dp,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.secondary
                                    )
                                    .clickable(onClick = onRestoreStarterDecks)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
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
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Load Starter Decks",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.secondary
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .neuPressed(
                                    palette = palette,
                                    cornerRadius = 14.dp,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.secondary
                                )
                                .clickable(onClick = onOpenPackageHubClick)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("anki_empty_import_pkg_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderZip,
                                    contentDescription = "Import .apkg or .colpkg",
                                    tint = palette.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Import .apkg",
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

    // Fullscreen High-Legibility Zoomable Image & Occlusion Lightbox
    inspectLightboxCard?.let { (card, isBackSide) ->
        val path = card.imagePathForSide(isFlipped = isBackSide)
        val bmp = remember(context, path, palette.specKey) {
            path?.let { AnkiMediaAndPackageHelper.loadCardImageBitmap(context, it, palette) }
        }
        if (bmp != null) {
            CardImageFullscreenLightbox(
                bitmap = bmp,
                cardTitle = if (isBackSide) "BACK SIDE IMAGE · ${card.deckName}" else "FRONT SIDE IMAGE · ${card.deckName}",
                occlusionMasks = card.occlusionMasks,
                initialMaskOcclusions = card.shouldMaskOcclusionsOnSide(isFlipped = isBackSide),
                highlightRevealed = card.shouldHighlightRevealedOcclusionsOnSide(isFlipped = isBackSide),
                palette = palette,
                ecoMode = ecoMode,
                onDismiss = { inspectLightboxCard = null }
            )
        } else {
            inspectLightboxCard = null
        }
    }
}

@Composable
private fun FrontMnemonicHintSection(
    hint: String,
    showHint: Boolean,
    palette: NeuPalette,
    ecoMode: Boolean,
    onRevealHint: () -> Unit
) {
    if (hint.isBlank()) return
    if (!showHint) {
        Row(
            modifier = Modifier
                .neuPressed(palette = palette, cornerRadius = 11.dp, ecoMode = ecoMode)
                .clickable(onClick = onRevealHint)
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .testTag("anki_reveal_hint_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Lightbulb,
                contentDescription = "Show mnemonic hint",
                tint = palette.secondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Reveal Mnemonic Hint",
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary
            )
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .neuPressed(palette = palette, cornerRadius = 12.dp, ecoMode = ecoMode)
                .padding(10.dp)
        ) {
            Text(
                text = "Hint: $hint",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondary
            )
        }
    }
}

/**
 * High-legibility aspect-ratio-preserving image viewport with exact geometric Image Occlusion
 * mask rendering, inline 1x/2x/3x zoom toggle, pinch-to-zoom, and Fullscreen Lightbox trigger.
 */
@Composable
fun LegibleCardImageViewport(
    modifier: Modifier = Modifier,
    bitmap: ImageBitmap,
    occlusionMasks: List<ImageOcclusionMask>,
    maskOcclusions: Boolean,
    highlightRevealed: Boolean,
    maxHeightDp: Dp,
    sideBadgeText: String,
    palette: NeuPalette,
    ecoMode: Boolean,
    onOpenFullscreen: () -> Unit
) {
    val imageAspect = remember(bitmap) {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        (w.toFloat() / h.toFloat()).coerceIn(0.6f, 2.4f)
    }

    var zoomScale by remember(bitmap) { mutableFloatStateOf(1f) }
    var panOffset by remember(bitmap) { mutableStateOf(Offset.Zero) }

    Column(
        modifier = modifier
            .neuPressed(
                palette = palette,
                cornerRadius = 16.dp,
                ecoMode = ecoMode,
                accentBorder = if (maskOcclusions) palette.secondary.copy(alpha = 0.65f) else palette.primary.copy(alpha = 0.45f)
            )
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Image Toolbar: Side & Occlusion Badge + 1x/2x/3x Zoom + Fullscreen Inspect
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sideBadgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (maskOcclusions) palette.secondary else palette.primary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1-Tap Inline Zoom Scale Button (1x -> 1.8x -> 2.6x -> 1x)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surface)
                        .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(8.dp))
                        .clickable {
                            zoomScale = when {
                                zoomScale < 1.4f -> 1.8f
                                zoomScale < 2.2f -> 2.6f
                                else -> 1f
                            }
                            if (zoomScale == 1f) panOffset = Offset.Zero
                        }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                        .testTag("card_image_zoom_step_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ZoomIn,
                            contentDescription = "Cycle image zoom",
                            tint = palette.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1fx", zoomScale),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary
                        )
                    }
                }

                // Fullscreen Lightbox Button for Ultra-Detailed Diagram Inspection
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surface)
                        .border(0.8.dp, palette.primary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenFullscreen)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                        .testTag("card_image_fullscreen_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fullscreen,
                            contentDescription = "Inspect image fullscreen",
                            tint = palette.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "EXPAND",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary
                        )
                    }
                }
            }
        }

        // Aspect-Ratio-Preserving Image & Geometric Occlusion Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 125.dp, max = maxHeightDp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceRecessed)
                .pointerInput(bitmap) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (zoomScale * zoom).coerceIn(1f, 4f)
                        zoomScale = newScale
                        panOffset = if (newScale > 1.02f) {
                            Offset(
                                x = (panOffset.x + pan.x).coerceIn(-350f, 350f),
                                y = (panOffset.y + pan.y).coerceIn(-250f, 250f)
                            )
                        } else {
                            Offset.Zero
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Inner Box locked to the exact aspect ratio of the bitmap so normalized
            // occlusion rectangles [0..1] map 1:1 with the pixels of the rendered image.
            Box(
                modifier = Modifier
                    .aspectRatio(imageAspect, matchHeightConstraintsFirst = false)
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panOffset.x
                        translationY = panOffset.y
                    }
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Study flashcard diagram",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                if ((maskOcclusions || highlightRevealed) && occlusionMasks.isNotEmpty()) {
                    ImageOcclusionOverlayCanvas(
                        occlusionMasks = occlusionMasks,
                        maskOcclusions = maskOcclusions,
                        highlightRevealed = highlightRevealed,
                        palette = palette
                    )
                }
            }
        }
    }
}

@Composable
fun ImageOcclusionOverlayCanvas(
    occlusionMasks: List<ImageOcclusionMask>,
    maskOcclusions: Boolean,
    highlightRevealed: Boolean,
    palette: NeuPalette
) {
    val labelColorInt = remember(palette.background) {
        val r = (palette.background.red * 255).toInt().coerceIn(0, 255)
        val g = (palette.background.green * 255).toInt().coerceIn(0, 255)
        val b = (palette.background.blue * 255).toInt().coerceIn(0, 255)
        android.graphics.Color.rgb(r, g, b)
    }
    val labelTextPaint = remember(labelColorInt) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColorInt
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(
                android.graphics.Typeface.MONOSPACE,
                android.graphics.Typeface.BOLD
            )
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val canvasW = size.width
        val canvasH = size.height
        val cornerPx = 8.dp.toPx()

        occlusionMasks.forEachIndexed { idx, mask ->
            val left = (mask.normX * canvasW).coerceIn(0f, canvasW)
            val top = (mask.normY * canvasH).coerceIn(0f, canvasH)
            val rectW = (mask.normW * canvasW).coerceIn(12f, canvasW - left)
            val rectH = (mask.normH * canvasH).coerceIn(12f, canvasH - top)

            if (maskOcclusions) {
                // Opaque Front-Side Occlusion Mask hiding the underlying diagram region
                val fillColor = if (mask.isTarget) palette.secondary else palette.primary
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(left, top),
                    size = Size(rectW, rectH),
                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                )
                drawRoundRect(
                    color = palette.background,
                    topLeft = Offset(left, top),
                    size = Size(rectW, rectH),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = 2.dp.toPx())
                )

                val label = mask.label.ifBlank { "#${idx + 1} ?" }
                labelTextPaint.textSize = (rectH * 0.36f).coerceIn(22f, 38f)
                val textY = top + rectH / 2f - (labelTextPaint.descent() + labelTextPaint.ascent()) / 2f
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    left + rectW / 2f,
                    textY,
                    labelTextPaint
                )
            } else if (highlightRevealed) {
                // Back-Side Revealed Callout Frame: translucent tint + dashed accent border
                drawRoundRect(
                    color = palette.goodColor.copy(alpha = 0.14f),
                    topLeft = Offset(left, top),
                    size = Size(rectW, rectH),
                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                )
                drawRoundRect(
                    color = palette.secondary,
                    topLeft = Offset(left, top),
                    size = Size(rectW, rectH),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                )
            }
        }
    }
}

/**
 * Fullscreen High-Resolution Zoom & Pan Lightbox so dense anatomy/system diagrams are 100% legible.
 * Also includes a peek toggle for Image Occlusion masks when inspecting.
 */
@Composable
private fun CardImageFullscreenLightbox(
    bitmap: ImageBitmap,
    cardTitle: String,
    occlusionMasks: List<ImageOcclusionMask>,
    initialMaskOcclusions: Boolean,
    highlightRevealed: Boolean,
    palette: NeuPalette,
    ecoMode: Boolean,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var zoomScale by remember { mutableFloatStateOf(1.4f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var maskVisible by remember(initialMaskOcclusions) { mutableStateOf(initialMaskOcclusions) }

    val imageAspect = remember(bitmap) {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        (w.toFloat() / h.toFloat()).coerceIn(0.5f, 2.5f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.90f))
            .padding(14.dp)
            .testTag("card_image_fullscreen_lightbox")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Controls Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuRaised(palette = palette, cornerRadius = 16.dp, elevation = 4.dp, ecoMode = ecoMode)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cardTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Pinch or tap zoom buttons to inspect fine labels (${bitmap.width}×${bitmap.height}px)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (occlusionMasks.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .neuPressed(
                                    palette = palette,
                                    cornerRadius = 10.dp,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.secondary
                                )
                                .clickable { maskVisible = !maskVisible }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (maskVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Toggle occlusion mask",
                                    tint = palette.secondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (maskVisible) "MASK ON" else "PEEK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondary
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .neuPressed(palette = palette, cornerRadius = 10.dp, ecoMode = ecoMode)
                            .clickable(onClick = onDismiss)
                            .testTag("lightbox_close_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close fullscreen image",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Center Interactive Zoom Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surfaceRecessed)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (zoomScale * zoom).coerceIn(1f, 5f)
                            zoomScale = newScale
                            panOffset = if (newScale > 1.02f) {
                                Offset(
                                    x = (panOffset.x + pan.x).coerceIn(-800f, 800f),
                                    y = (panOffset.y + pan.y).coerceIn(-600f, 600f)
                                )
                            } else {
                                Offset.Zero
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(imageAspect)
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                ) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Fullscreen high-resolution card diagram",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    if ((maskVisible || highlightRevealed) && occlusionMasks.isNotEmpty()) {
                        ImageOcclusionOverlayCanvas(
                            occlusionMasks = occlusionMasks,
                            maskOcclusions = maskVisible,
                            highlightRevealed = !maskVisible && highlightRevealed,
                            palette = palette
                        )
                    }
                }
            }

            // Bottom Zoom Preset Strip (1.0x / 1.5x / 2.5x / 3.5x / Reset Pan)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuRaised(palette = palette, cornerRadius = 16.dp, elevation = 4.dp, ecoMode = ecoMode)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(1.0f, 1.5f, 2.5f, 3.5f).forEach { preset ->
                    val selected = kotlin.math.abs(zoomScale - preset) < 0.2f
                    Box(
                        modifier = Modifier
                            .weight(1f)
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
                            .clickable {
                                zoomScale = preset
                                if (preset == 1.0f) panOffset = Offset.Zero
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${preset}x",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) palette.primary else palette.textSecondary
                        )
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
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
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
    cornerRadius: Dp = 16.dp,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .neuRaised(
                palette = palette,
                cornerRadius = cornerRadius,
                elevation = 4.dp,
                ecoMode = ecoMode,
                accentBorder = accentColor
            )
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 6.dp)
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
