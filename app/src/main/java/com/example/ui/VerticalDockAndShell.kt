package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AnkiFlashcard
import com.example.data.BatteryTelemetry
import com.example.data.DeviceLauncherHelper
import com.example.data.DockSide
import com.example.data.LaunchableApp
import com.example.data.LauncherProfile
import com.example.data.NavigationControlStyle
import com.example.data.ReviewRating
import com.example.data.SystemBarTileCategory
import com.example.data.SystemStatusBarHelper
import com.example.data.UiState
import com.example.data.WheelAction
import com.example.data.WheelGestureSlot
import com.example.data.WheelPersona
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.NeuAnkiTheme
import com.example.ui.theme.NeuPalette
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised
import com.example.ui.theme.paletteForMode
import kotlinx.coroutines.delay

@Composable
fun LauncherRootShell(
    viewModel: LauncherViewModel
) {
    val context = LocalContext.current

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val flashcardsState by viewModel.flashcardsState.collectAsStateWithLifecycle()
    val selectedDeck by viewModel.selectedDeck.collectAsStateWithLifecycle()
    val isCardFlipped by viewModel.isCardFlipped.collectAsStateWithLifecycle()
    val showHint by viewModel.showHint.collectAsStateWithLifecycle()
    val studyAheadMode by viewModel.studyAheadMode.collectAsStateWithLifecycle()
    val studyCardCursorIndex by viewModel.studyCardCursorIndex.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.statusBannerMessage.collectAsStateWithLifecycle()
    val pomodoroState by viewModel.pomodoroState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: LauncherProfile()
    val flashcards = (flashcardsState as? UiState.Success)?.data ?: emptyList()

    val palette = remember(profile.themeMode) { paletteForMode(profile.themeMode) }
    val ecoMode = profile.batteryEcoMode
    val dockSide = remember(profile.dockPosition) { DockSide.fromRaw(profile.dockPosition) }

    val allApps = remember(context) { DeviceLauncherHelper.loadLaunchableApps(context) }
    val quickLaunchItems by DeviceLauncherHelper.quickLaunchItems.collectAsStateWithLifecycle()
    val quickLaunchGridMode by DeviceLauncherHelper.quickLaunchGridMode.collectAsStateWithLifecycle()
    val recentAppIds by DeviceLauncherHelper.recentAppIds.collectAsStateWithLifecycle()
    val ankiDockOrder by DeviceLauncherHelper.ankiDockOrder.collectAsStateWithLifecycle()
    val navigationControlStyle by DeviceLauncherHelper.navigationControlStyle.collectAsStateWithLifecycle()
    val homeWheelActionMap by DeviceLauncherHelper.homeWheelActionMap.collectAsStateWithLifecycle()
    val ankiWheelActionMap by DeviceLauncherHelper.ankiWheelActionMap.collectAsStateWithLifecycle()

    val mobile5GMode by SystemStatusBarHelper.mobile5GMode.collectAsStateWithLifecycle()
    val isTorchOn by SystemStatusBarHelper.isTorchOn.collectAsStateWithLifecycle()
    val isDimWhiteLightOn by SystemStatusBarHelper.isDimWhiteLightOn.collectAsStateWithLifecycle()
    val dimWhiteLightLevel by SystemStatusBarHelper.dimWhiteLightLevel.collectAsStateWithLifecycle()
    val enabledQuickSettingCategories by SystemStatusBarHelper.enabledCategories.collectAsStateWithLifecycle()

    var baseTelemetry by remember {
        mutableStateOf(
            SystemStatusBarHelper.readStatusBarTelemetry(context, BatteryTelemetry())
        )
    }
    val statusBarTelemetry = remember(
        baseTelemetry,
        mobile5GMode,
        isTorchOn,
        isDimWhiteLightOn,
        dimWhiteLightLevel
    ) {
        baseTelemetry.copy(
            mobile5GMode = mobile5GMode,
            isTorchOn = isTorchOn,
            isDimWhiteLightOn = isDimWhiteLightOn,
            dimWhiteLightLevel = dimWhiteLightLevel
        )
    }
    val systemBarTiles = remember(statusBarTelemetry, enabledQuickSettingCategories) {
        SystemStatusBarHelper.buildEnabledQuickSettingsTiles(
            telemetry = statusBarTelemetry,
            enabledList = enabledQuickSettingCategories
        )
    }
    val allQuickSettingsTiles = remember(statusBarTelemetry) {
        SystemStatusBarHelper.buildAllQuickSettingsTiles(statusBarTelemetry)
    }

    // Zero-polling initialization + strict lifecycle gate:
    // Cancels all foreground coroutines when paused/stopped so 0% battery is used while not in use,
    // and syncs Pomodoro via monotonic timestamp math when resumed.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        SystemStatusBarHelper.ensureInitialized(context)
        DeviceLauncherHelper.ensureInitialized(context)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onAppForegrounded()
                    baseTelemetry = SystemStatusBarHelper.readStatusBarTelemetry(context, BatteryTelemetry())
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(3200L)
            viewModel.showBannerMessage(null)
        }
    }

    val sortedAllApps = remember(allApps) {
        allApps.sortedBy { it.label.trim().lowercase() }
    }

    // Available starting alphabet letters across all installed apps (sorted A..Z)
    val availableAlphabetLetters = remember(sortedAllApps) {
        val letters = sortedAllApps.map { app ->
            val first = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            if (first in 'A'..'Z') first else '#'
        }.distinct().sorted()
        letters.ifEmpty { listOf('A') }
    }

    var isAnkiStudioOpen by remember { mutableStateOf(false) }
    var isAlphabetBrowserOpen by remember { mutableStateOf(false) }
    var snappedAlphabetLetter by remember(availableAlphabetLetters) {
        mutableStateOf(availableAlphabetLetters.firstOrNull() ?: 'A')
    }
    var highlightedAppIndex by remember(sortedAllApps) { mutableStateOf(0) }
    val highlightedApp = remember(sortedAllApps, highlightedAppIndex) {
        if (sortedAllApps.isEmpty()) null
        else sortedAllApps[highlightedAppIndex.coerceIn(0, sortedAllApps.lastIndex)]
    }

    var showHomePillHoldPopover by remember { mutableStateOf(false) }
    var showWheelRadialMenu by remember { mutableStateOf(false) }
    var showSettingsModal by remember { mutableStateOf(false) }
    var showCardEditorModal by remember { mutableStateOf(false) }
    var showPackageHubModal by remember { mutableStateOf(false) }
    var showPomodoroPopover by remember { mutableStateOf(false) }
    var showNotificationPopover by remember { mutableStateOf(false) }
    var showDimWhiteLightPopover by remember { mutableStateOf(false) }
    var selectedTileId by remember { mutableStateOf<String?>(null) }
    var editingCard by remember { mutableStateOf<AnkiFlashcard?>(null) }

    val nowMillis = System.currentTimeMillis()
    val dueCardsCount = remember(flashcards, nowMillis) {
        flashcards.count { it.dueEpochMillis <= nowMillis }
    }
    val availableDecks = remember(flashcards) {
        LauncherViewModel.buildDecksAndSubdecks(flashcards)
    }

    val selectedDeckCards = remember(flashcards, selectedDeck) {
        LauncherViewModel.filterCardsForDeckOrSubdeck(flashcards, selectedDeck)
    }
    val selectedDeckDueCards = remember(selectedDeckCards, nowMillis) {
        selectedDeckCards.filter { it.dueEpochMillis <= nowMillis }.sortedBy { it.dueEpochMillis }
    }
    val activeAnkiQueue = remember(selectedDeckDueCards, selectedDeckCards, studyAheadMode) {
        if (selectedDeckDueCards.isNotEmpty() || !studyAheadMode) {
            selectedDeckDueCards
        } else {
            selectedDeckCards.sortedBy { it.dueEpochMillis }
        }
    }
    val safeAnkiCardIndex = remember(activeAnkiQueue, studyCardCursorIndex) {
        if (activeAnkiQueue.isEmpty()) 0
        else ((studyCardCursorIndex % activeAnkiQueue.size) + activeAnkiQueue.size) % activeAnkiQueue.size
    }
    val activeAnkiCard = if (activeAnkiQueue.isEmpty()) null else activeAnkiQueue[safeAnkiCardIndex]
    val ankiCardCursorBadge = remember(activeAnkiQueue, safeAnkiCardIndex) {
        if (activeAnkiQueue.isEmpty()) "0/0" else "C${safeAnkiCardIndex + 1}"
    }

    val activePersonaWheelMap = if (isAnkiStudioOpen) ankiWheelActionMap else homeWheelActionMap

    val normalizedBottomDockItems = remember(profile.dockPackages) {
        viewModel.normalizedDockItems(profile.dockPackages)
    }
    val recentApps = remember(allApps, recentAppIds) {
        val map = allApps.associateBy { it.id }
        val resolved = recentAppIds.mapNotNull { map[it] }
        if (resolved.isNotEmpty()) resolved else allApps.take(5)
    }

    // One-way downward snap per alphabet letter when swiping down on the pill-shaped Home button
    val stepOneAlphabetDown: () -> Unit = {
        isAnkiStudioOpen = false
        if (!isAlphabetBrowserOpen) {
            isAlphabetBrowserOpen = true
            snappedAlphabetLetter = availableAlphabetLetters.firstOrNull() ?: 'A'
        } else {
            val currentIdx = availableAlphabetLetters.indexOf(snappedAlphabetLetter).takeIf { it >= 0 } ?: 0
            val nextIdx = (currentIdx + 1) % availableAlphabetLetters.size
            snappedAlphabetLetter = availableAlphabetLetters[nextIdx]
        }
        val firstMatchIdx = sortedAllApps.indexOfFirst { app ->
            val ch = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            (if (ch in 'A'..'Z') ch else '#') == snappedAlphabetLetter
        }
        if (firstMatchIdx >= 0) {
            highlightedAppIndex = firstMatchIdx
        }
    }

    // Home Persona: Tactile Side Wheel rotary scroll step through installed apps
    val handleWheelScrollAppStep: (Int) -> Unit = { stepDelta ->
        if (sortedAllApps.isNotEmpty()) {
            isAnkiStudioOpen = false
            if (!isAlphabetBrowserOpen) {
                isAlphabetBrowserOpen = true
            }
            val size = sortedAllApps.size
            val nextIdx = ((highlightedAppIndex + stepDelta) % size + size) % size
            highlightedAppIndex = nextIdx
            val nextApp = sortedAllApps[nextIdx]
            val firstCh = nextApp.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            snappedAlphabetLetter = if (firstCh in 'A'..'Z') firstCh else '#'
        }
    }

    // Home Persona: Tactile Side Wheel fast A–Z alphabetical jumping
    val handleWheelClutchAlphabetStep: (Int) -> Unit = { letterDelta ->
        if (availableAlphabetLetters.isNotEmpty()) {
            isAnkiStudioOpen = false
            isAlphabetBrowserOpen = true
            val count = availableAlphabetLetters.size
            val curIdx = availableAlphabetLetters.indexOf(snappedAlphabetLetter).takeIf { it >= 0 } ?: 0
            val nextLetterIdx = ((curIdx + letterDelta) % count + count) % count
            val nextLetter = availableAlphabetLetters[nextLetterIdx]
            snappedAlphabetLetter = nextLetter
            val firstMatchIdx = sortedAllApps.indexOfFirst { app ->
                val ch = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
                (if (ch in 'A'..'Z') ch else '#') == nextLetter
            }
            if (firstMatchIdx >= 0) {
                highlightedAppIndex = firstMatchIdx
            }
        }
    }

    // Universal Back Action
    val handleWheelDoubleTapBack: () -> Unit = {
        when {
            showWheelRadialMenu -> showWheelRadialMenu = false
            showHomePillHoldPopover -> showHomePillHoldPopover = false
            showNotificationPopover -> showNotificationPopover = false
            showPomodoroPopover -> showPomodoroPopover = false
            isAlphabetBrowserOpen -> isAlphabetBrowserOpen = false
            isAnkiStudioOpen -> isAnkiStudioOpen = false
            else -> viewModel.showBannerMessage("Back · Already at Home Screen")
        }
    }

    // Return to Home Screen & reset scroll state
    val handleWheelLongPressHome: () -> Unit = {
        showWheelRadialMenu = false
        showHomePillHoldPopover = false
        isAnkiStudioOpen = false
        isAlphabetBrowserOpen = false
        highlightedAppIndex = 0
        snappedAlphabetLetter = availableAlphabetLetters.firstOrNull() ?: 'A'
    }

    // Unified Dual-Persona Wheel Action Dispatcher (supports every WheelAction + NONE)
    val executeWheelAction: (WheelAction, Int) -> Unit = { action, stepDelta ->
        when (action) {
            WheelAction.NONE -> Unit

            WheelAction.SCROLL_APPS -> handleWheelScrollAppStep(stepDelta)

            WheelAction.JUMP_ALPHABET_AZ -> handleWheelClutchAlphabetStep(stepDelta)

            WheelAction.LAUNCH_HIGHLIGHTED_APP -> {
                val target = highlightedApp
                if (target != null) {
                    DeviceLauncherHelper.launchApp(context, target) { notice ->
                        viewModel.showBannerMessage(notice)
                    }
                }
            }

            WheelAction.SCROLL_ANKI_CARDS -> {
                if (!isAnkiStudioOpen) {
                    isAlphabetBrowserOpen = false
                    isAnkiStudioOpen = true
                }
                viewModel.stepStudyCardCursor(
                    stepDelta = stepDelta,
                    dueCardsCount = selectedDeckDueCards.size,
                    totalDeckCardsCount = selectedDeckCards.size
                )
            }

            WheelAction.SCROLL_ANKI_DECKS -> {
                if (!isAnkiStudioOpen) {
                    isAlphabetBrowserOpen = false
                    isAnkiStudioOpen = true
                }
                viewModel.stepAnkiDeck(stepDelta = stepDelta, availableDecks = availableDecks)
            }

            WheelAction.FLIP_ANKI_CARD -> {
                if (!isAnkiStudioOpen) {
                    isAlphabetBrowserOpen = false
                    isAnkiStudioOpen = true
                } else {
                    viewModel.flipCard()
                }
            }

            WheelAction.REVEAL_ANKI_HINT -> {
                if (!isAnkiStudioOpen) {
                    isAlphabetBrowserOpen = false
                    isAnkiStudioOpen = true
                }
                viewModel.revealHint()
            }

            WheelAction.RATE_CARD_GOOD -> {
                if (!isAnkiStudioOpen) {
                    isAlphabetBrowserOpen = false
                    isAnkiStudioOpen = true
                } else if (activeAnkiCard != null) {
                    if (!isCardFlipped) {
                        viewModel.flipCard()
                    } else {
                        viewModel.rateFlashcard(activeAnkiCard, ReviewRating.GOOD)
                    }
                }
            }

            WheelAction.RATE_CARD_AGAIN -> {
                if (!isAnkiStudioOpen) {
                    isAlphabetBrowserOpen = false
                    isAnkiStudioOpen = true
                } else if (activeAnkiCard != null) {
                    if (!isCardFlipped) {
                        viewModel.flipCard()
                    } else {
                        viewModel.rateFlashcard(activeAnkiCard, ReviewRating.AGAIN)
                    }
                }
            }

            WheelAction.ADD_ANKI_CARD -> {
                editingCard = null
                showCardEditorModal = true
            }

            WheelAction.OPEN_ANKI_PACKAGE_HUB -> {
                showPackageHubModal = true
            }

            WheelAction.BACK_ACTION -> handleWheelDoubleTapBack()

            WheelAction.GO_HOME -> handleWheelLongPressHome()

            WheelAction.OPEN_RADIAL_MENU -> {
                showWheelRadialMenu = true
            }

            WheelAction.SWITCH_PERSONA -> {
                isAlphabetBrowserOpen = false
                isAnkiStudioOpen = !isAnkiStudioOpen
                viewModel.showBannerMessage(
                    if (isAnkiStudioOpen) "Switched to Anki Studio Persona" else "Switched to Home Persona"
                )
            }

            WheelAction.OPEN_RECENT_APPS -> {
                showHomePillHoldPopover = true
            }

            WheelAction.OPEN_QUICK_SETTINGS -> {
                selectedTileId = null
                showNotificationPopover = true
            }

            WheelAction.OPEN_LAUNCHER_SETTINGS -> {
                showSettingsModal = true
            }
        }
    }

    val handleExecuteWheelGesture: (WheelGestureSlot, Int) -> Unit = { slot, stepDelta ->
        val assignedAction = activePersonaWheelMap[slot] ?: WheelAction.NONE
        executeWheelAction(assignedAction, stepDelta)
    }

    var horizontalDragDelta by remember { mutableFloatStateOf(0f) }

    NeuAnkiTheme(palette = palette, batteryEcoMode = ecoMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .pointerInput(isAnkiStudioOpen, isAlphabetBrowserOpen) {
                    detectHorizontalDragGestures(
                        onDragStart = { horizontalDragDelta = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            horizontalDragDelta += dragAmount
                        },
                        onDragEnd = {
                            if (!isAnkiStudioOpen && !isAlphabetBrowserOpen && horizontalDragDelta < -90f) {
                                isAnkiStudioOpen = true
                            } else if (isAnkiStudioOpen && horizontalDragDelta > 90f) {
                                isAnkiStudioOpen = false
                            }
                            horizontalDragDelta = 0f
                        }
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dockSide == DockSide.LEFT) {
                    VerticalDockColumn(
                        condensedThumbDock = profile.condensedThumbDock,
                        dockSide = dockSide,
                        navigationControlStyle = navigationControlStyle,
                        isAnkiStudioOpen = isAnkiStudioOpen,
                        isAlphabetBrowserOpen = isAlphabetBrowserOpen,
                        snappedAlphabetLetter = snappedAlphabetLetter,
                        highlightedApp = highlightedApp,
                        dueCardsCount = dueCardsCount,
                        selectedDeck = selectedDeck,
                        ankiCardCursorBadge = ankiCardCursorBadge,
                        activePersonaWheelMap = activePersonaWheelMap,
                        pomodoroState = pomodoroState,
                        ankiDockOrder = ankiDockOrder,
                        bottomDockItemIds = normalizedBottomDockItems,
                        allApps = allApps,
                        onToggleAnkiStudio = { isAnkiStudioOpen = !isAnkiStudioOpen },
                        onCycleAnkiDeck = {
                            isAnkiStudioOpen = true
                            viewModel.cycleNextDeck(availableDecks)
                        },
                        onQuickFlipAnkiCard = {
                            if (!isAnkiStudioOpen) {
                                isAnkiStudioOpen = true
                            } else {
                                viewModel.flipCard()
                            }
                        },
                        onQuickAddAnkiCard = {
                            editingCard = null
                            showCardEditorModal = true
                        },
                        onOpenAnkiPackageHub = {
                            showPackageHubModal = true
                        },
                        onMoveAnkiDockButton = { buttonId, delta ->
                            DeviceLauncherHelper.moveAnkiDockButton(context, buttonId, delta)
                        },
                        onTapHomePill = {
                            isAnkiStudioOpen = false
                            isAlphabetBrowserOpen = false
                        },
                        onSwipeDownHomePillStep = stepOneAlphabetDown,
                        onHoldHomePill = {
                            showHomePillHoldPopover = true
                        },
                        onExecuteWheelGesture = handleExecuteWheelGesture,
                        onOpenPomodoroPopover = { showPomodoroPopover = !showPomodoroPopover },
                        onTogglePomodoroPlayPause = { viewModel.togglePomodoroRunning() },
                        onLaunchApp = { app ->
                            DeviceLauncherHelper.launchApp(context, app) { notice ->
                                viewModel.showBannerMessage(notice)
                            }
                        },
                        onMoveBottomDockItem = { itemId, delta ->
                            viewModel.moveAppInDock(itemId, delta)
                        },
                        onOpenSettings = { showSettingsModal = true }
                    )
                }

                // Main Content Viewport:
                // 1. Anki Review Studio (when open)
                // 2. Alphabetical Installed Apps Browser (when swiped down on Home pill or scrolled via Tactile Side Wheel)
                // 3. Minimalist Home Page with Quick Settings & 6-Column 2D Metro UI Square Quick Launch Grid
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    when {
                        isAnkiStudioOpen -> {
                            AnkiReviewPage(
                                profile = profile,
                                flashcards = flashcards,
                                selectedDeck = selectedDeck,
                                isCardFlipped = isCardFlipped,
                                showHint = showHint,
                                studyAheadMode = studyAheadMode,
                                studyCardCursorIndex = studyCardCursorIndex,
                                onSelectDeck = { viewModel.selectDeck(it) },
                                onStepCardCursor = { stepDelta ->
                                    viewModel.stepStudyCardCursor(
                                        stepDelta = stepDelta,
                                        dueCardsCount = selectedDeckDueCards.size,
                                        totalDeckCardsCount = selectedDeckCards.size
                                    )
                                },
                                onFlipCard = { viewModel.flipCard() },
                                onRevealHint = { viewModel.revealHint() },
                                onToggleStudyAhead = { viewModel.setStudyAheadMode(it) },
                                onRateCard = { card, rating -> viewModel.rateFlashcard(card, rating) },
                                onAddCardClick = {
                                    editingCard = null
                                    showCardEditorModal = true
                                },
                                onEditCardClick = { card ->
                                    editingCard = card
                                    showCardEditorModal = true
                                },
                                onDeleteCardClick = { cardId -> viewModel.deleteFlashcard(cardId) },
                                onOpenPackageHubClick = { showPackageHubModal = true },
                                onCycleCardSizeMode = { viewModel.cycleAdaptiveCardSizeMode() },
                                onRestoreStarterDecks = { viewModel.restoreStarterDecks() },
                                onBackToHome = { isAnkiStudioOpen = false }
                            )
                        }

                        isAlphabetBrowserOpen -> {
                            AlphabeticalSnapAppBrowser(
                                allApps = allApps,
                                snappedAlphabetLetter = snappedAlphabetLetter,
                                availableLetters = availableAlphabetLetters,
                                highlightedAppId = highlightedApp?.id,
                                pinnedIds = normalizedBottomDockItems.toSet(),
                                quickLaunchIds = quickLaunchItems.map { it.appId }.toSet(),
                                onSelectAlphabetLetter = { letter ->
                                    snappedAlphabetLetter = letter
                                    val firstIdx = sortedAllApps.indexOfFirst { app ->
                                        val ch = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
                                        (if (ch in 'A'..'Z') ch else '#') == letter
                                    }
                                    if (firstIdx >= 0) {
                                        highlightedAppIndex = firstIdx
                                    }
                                },
                                onLaunchApp = { app ->
                                    DeviceLauncherHelper.launchApp(context, app) { notice ->
                                        viewModel.showBannerMessage(notice)
                                    }
                                },
                                onToggleDockPin = { appId -> viewModel.toggleAppInDock(appId) },
                                onToggleQuickLaunch = { appId ->
                                    DeviceLauncherHelper.toggleAppInQuickLaunch(context, appId)
                                },
                                onBackToHome = { isAlphabetBrowserOpen = false }
                            )
                        }

                        else -> {
                            MinimalistHomePage(
                                profile = profile,
                                allApps = allApps,
                                quickLaunchItems = quickLaunchItems,
                                quickLaunchGridMode = quickLaunchGridMode,
                                statusBarTelemetry = statusBarTelemetry,
                                systemBarTiles = systemBarTiles,
                                onQuickLaunchSystemTile = { category ->
                                    SystemStatusBarHelper.launchSystemBarAction(context, category) { notice ->
                                        viewModel.showBannerMessage(notice)
                                    }
                                },
                                onOpenQuickSettingsCustomizer = { tileId ->
                                    selectedTileId = tileId
                                    showNotificationPopover = true
                                },
                                onOpenDimWhiteLightPopover = {
                                    showDimWhiteLightPopover = true
                                },
                                onLaunchApp = { app ->
                                    DeviceLauncherHelper.launchApp(context, app) { notice ->
                                        viewModel.showBannerMessage(notice)
                                    }
                                },
                                onResizeQuickLaunchApp = { appId, newSize ->
                                    DeviceLauncherHelper.resizeQuickLaunchApp(context, appId, newSize)
                                },
                                onMoveQuickLaunchApp = { appId, delta ->
                                    DeviceLauncherHelper.moveQuickLaunchApp(context, appId, delta)
                                },
                                onMoveQuickLaunchAppToIndex = { appId, targetIdx ->
                                    DeviceLauncherHelper.moveQuickLaunchAppToIndex(context, appId, targetIdx)
                                },
                                onToggleAppInQuickLaunch = { appId, defaultSize ->
                                    DeviceLauncherHelper.toggleAppInQuickLaunch(context, appId, defaultSize)
                                },
                                onRemoveAppFromQuickLaunch = { appId ->
                                    DeviceLauncherHelper.removeAppFromQuickLaunch(context, appId)
                                },
                                onSelectQuickLaunchGridMode = { mode ->
                                    DeviceLauncherHelper.setQuickLaunchGridMode(context, mode)
                                }
                            )
                        }
                    }
                }

                if (dockSide == DockSide.RIGHT) {
                    VerticalDockColumn(
                        condensedThumbDock = profile.condensedThumbDock,
                        dockSide = dockSide,
                        navigationControlStyle = navigationControlStyle,
                        isAnkiStudioOpen = isAnkiStudioOpen,
                        isAlphabetBrowserOpen = isAlphabetBrowserOpen,
                        snappedAlphabetLetter = snappedAlphabetLetter,
                        highlightedApp = highlightedApp,
                        dueCardsCount = dueCardsCount,
                        selectedDeck = selectedDeck,
                        ankiCardCursorBadge = ankiCardCursorBadge,
                        activePersonaWheelMap = activePersonaWheelMap,
                        pomodoroState = pomodoroState,
                        ankiDockOrder = ankiDockOrder,
                        bottomDockItemIds = normalizedBottomDockItems,
                        allApps = allApps,
                        onToggleAnkiStudio = { isAnkiStudioOpen = !isAnkiStudioOpen },
                        onCycleAnkiDeck = {
                            isAnkiStudioOpen = true
                            viewModel.cycleNextDeck(availableDecks)
                        },
                        onQuickFlipAnkiCard = {
                            if (!isAnkiStudioOpen) {
                                isAnkiStudioOpen = true
                            } else {
                                viewModel.flipCard()
                            }
                        },
                        onQuickAddAnkiCard = {
                            editingCard = null
                            showCardEditorModal = true
                        },
                        onOpenAnkiPackageHub = {
                            showPackageHubModal = true
                        },
                        onMoveAnkiDockButton = { buttonId, delta ->
                            DeviceLauncherHelper.moveAnkiDockButton(context, buttonId, delta)
                        },
                        onTapHomePill = {
                            isAnkiStudioOpen = false
                            isAlphabetBrowserOpen = false
                        },
                        onSwipeDownHomePillStep = stepOneAlphabetDown,
                        onHoldHomePill = {
                            showHomePillHoldPopover = true
                        },
                        onExecuteWheelGesture = handleExecuteWheelGesture,
                        onOpenPomodoroPopover = { showPomodoroPopover = !showPomodoroPopover },
                        onTogglePomodoroPlayPause = { viewModel.togglePomodoroRunning() },
                        onLaunchApp = { app ->
                            DeviceLauncherHelper.launchApp(context, app) { notice ->
                                viewModel.showBannerMessage(notice)
                            }
                        },
                        onMoveBottomDockItem = { itemId, delta ->
                            viewModel.moveAppInDock(itemId, delta)
                        },
                        onOpenSettings = { showSettingsModal = true }
                    )
                }
            }

            // Tactile Side Wheel Inward Horizontal Swipe Quick Radial / Drawer Menu
            if (showWheelRadialMenu) {
                WheelInwardRadialMenuOverlay(
                    dockSide = dockSide,
                    isAnkiStudioOpen = isAnkiStudioOpen,
                    activePersonaActionMap = activePersonaWheelMap,
                    highlightedApp = highlightedApp,
                    snappedAlphabetLetter = snappedAlphabetLetter,
                    selectedAnkiDeck = selectedDeck,
                    ankiCardCursorBadge = ankiCardCursorBadge,
                    onLaunchHighlightedApp = {
                        val target = highlightedApp
                        if (target != null) {
                            DeviceLauncherHelper.launchApp(context, target) { notice ->
                                viewModel.showBannerMessage(notice)
                            }
                        }
                    },
                    onFlipAnkiCard = {
                        viewModel.flipCard()
                    },
                    onOpenAlphabetAppDrawer = {
                        isAnkiStudioOpen = false
                        isAlphabetBrowserOpen = true
                    },
                    onOpenQuickSettingsSheet = {
                        selectedTileId = null
                        showNotificationPopover = true
                    },
                    onToggleAnkiStudioPersona = {
                        isAlphabetBrowserOpen = false
                        isAnkiStudioOpen = !isAnkiStudioOpen
                    },
                    onTriggerBackAction = handleWheelDoubleTapBack,
                    onOpenLauncherSettings = {
                        showSettingsModal = true
                    },
                    onDismiss = { showWheelRadialMenu = false }
                )
            }

            // Home Pill Hold Options Popover: Recent Apps & Launcher Settings
            if (showHomePillHoldPopover) {
                HomePillHoldOptionsPopover(
                    recentApps = recentApps,
                    dockSide = dockSide,
                    onLaunchRecentApp = { app ->
                        showHomePillHoldPopover = false
                        DeviceLauncherHelper.launchApp(context, app) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onOpenLauncherSettings = {
                        showHomePillHoldPopover = false
                        showSettingsModal = true
                    },
                    onDismiss = { showHomePillHoldPopover = false }
                )
            }

            // Floating Neuromorphic Quick Settings Hub & Customization Modal for the Home Quick Settings Section
            if (showNotificationPopover) {
                NotificationDockPopover(
                    statusBarTelemetry = statusBarTelemetry,
                    allQuickSettingsTiles = allQuickSettingsTiles,
                    enabledCategories = enabledQuickSettingCategories.toSet(),
                    selectedTileId = selectedTileId,
                    dockSide = dockSide,
                    onDismiss = { showNotificationPopover = false },
                    onLaunchSystemTile = { category ->
                        if (category != SystemBarTileCategory.MOBILE_5G_TOGGLE &&
                            category != SystemBarTileCategory.FLASHLIGHT_TORCH &&
                            category != SystemBarTileCategory.DIM_WHITE_LIGHT
                        ) {
                            showNotificationPopover = false
                        }
                        SystemStatusBarHelper.launchSystemBarAction(context, category) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onOpenDimWhiteLightPopover = {
                        showNotificationPopover = false
                        showDimWhiteLightPopover = true
                    },
                    onToggleTileInDock = { category ->
                        SystemStatusBarHelper.toggleQuickSettingTileInDock(context, category) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onOpen5gRadioInfo = {
                        showNotificationPopover = false
                        SystemStatusBarHelper.open5gNrOnlyRadioInfoScreen(context) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onResetDefaultTiles = {
                        SystemStatusBarHelper.resetDefaultQuickSettingsTiles(context) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    }
                )
            }

            // Floating Neuromorphic Pomodoro Control Popover anchored beside the vertical dock
            if (showPomodoroPopover) {
                PomodoroDockPopover(
                    state = pomodoroState,
                    dockSide = dockSide,
                    condensedThumbDock = profile.condensedThumbDock,
                    onDismiss = { showPomodoroPopover = false },
                    onTogglePlayPause = { viewModel.togglePomodoroRunning() },
                    onReset = { viewModel.resetPomodoro() },
                    onSelectPhase = { phase -> viewModel.selectPomodoroPhase(phase, autoStart = true) },
                    onAddFiveMinutes = { viewModel.addPomodoroMinutes(5) }
                )
            }

            AnimatedVisibility(
                visible = bannerMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp, start = 24.dp, end = 24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .neuRaised(
                            palette = palette,
                            cornerRadius = 16.dp,
                            elevation = 6.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.primary
                        )
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = bannerMessage.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                }
            }

            if (showSettingsModal) {
                LauncherSettingsSheet(
                    profile = profile,
                    navigationControlStyle = navigationControlStyle,
                    isAnkiPersonaCurrentlyActive = isAnkiStudioOpen,
                    homeWheelActionMap = homeWheelActionMap,
                    ankiWheelActionMap = ankiWheelActionMap,
                    onDismiss = { showSettingsModal = false },
                    onSelectNavigationControlStyle = { newStyle ->
                        DeviceLauncherHelper.setNavigationControlStyle(context, newStyle)
                        viewModel.showBannerMessage("Navigation Style: ${newStyle.label}")
                    },
                    onSelectWheelGestureAction = { persona, slot, action ->
                        DeviceLauncherHelper.setWheelGestureAction(context, persona, slot, action)
                        viewModel.showBannerMessage("${persona.shortLabel} · ${slot.shortLabel} → ${action.label}")
                    },
                    onResetWheelGestureActions = { persona ->
                        DeviceLauncherHelper.resetWheelGestureActions(context, persona)
                        viewModel.showBannerMessage("Reset ${persona.label} wheel actions to defaults")
                    },
                    onSelectDockSide = { viewModel.setDockSide(it) },
                    onToggleCondensedThumbDock = { viewModel.toggleCondensedThumbDock() },
                    onUpdateCustomThemeColors = { viewModel.setCustomThemeColors(it) },
                    onSelectCardSizeMode = { viewModel.setAdaptiveCardSizeMode(it) },
                    onOpenPackageHub = {
                        showSettingsModal = false
                        showPackageHubModal = true
                    },
                    onToggleEcoMode = { viewModel.toggleBatteryEcoMode() },
                    onUpdateDailyGoal = { viewModel.updateDailyGoal(it) },
                    onRestoreStarterDecks = { viewModel.restoreStarterDecks() }
                )
            }

            if (showPackageHubModal) {
                AnkiPackageImportExportModal(
                    availableDecks = availableDecks,
                    totalCardsCount = flashcards.size,
                    selectedDeck = selectedDeck,
                    onDismiss = { showPackageHubModal = false },
                    onImportFromUri = { uri -> viewModel.importAnkiPackageFromUri(context, uri) },
                    onExportApkgToUri = { uri, deckFilter ->
                        viewModel.exportAnkiPackageToUri(context, uri, isColpkg = false, deckFilter = deckFilter)
                    },
                    onExportColpkgToUri = { uri ->
                        viewModel.exportAnkiPackageToUri(context, uri, isColpkg = true, deckFilter = null)
                    },
                    onImportSampleVisualApkg = {
                        isAnkiStudioOpen = true
                        viewModel.importSampleVisualApkgDeck(context)
                    }
                )
            }

            if (showCardEditorModal) {
                FlashcardEditorModal(
                    initialCard = editingCard,
                    availableDecks = availableDecks,
                    onDismiss = { showCardEditorModal = false },
                    onSave = { deck, front, back, hint, tags, frontImg, backImg, sideMode, occlusionsJson ->
                        val target = editingCard
                        if (target == null) {
                            viewModel.addFlashcard(
                                deckName = deck,
                                front = front,
                                back = back,
                                hint = hint,
                                tagsRaw = tags,
                                frontImagePath = frontImg,
                                backImagePath = backImg,
                                imageSideMode = sideMode,
                                occlusionRectsJson = occlusionsJson
                            )
                        } else {
                            viewModel.updateFlashcard(
                                cardId = target.id,
                                deckName = deck,
                                front = front,
                                back = back,
                                hint = hint,
                                tagsRaw = tags,
                                frontImagePath = frontImg,
                                backImagePath = backImg,
                                imageSideMode = sideMode,
                                occlusionRectsJson = occlusionsJson
                            )
                        }
                        showCardEditorModal = false
                    }
                )
            }

            // Soft Dim White Light reading lamp screen filter ONLY (clutter-free: no persistent percentage bar!)
            if (isDimWhiteLightOn) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF6F2EA).copy(alpha = (dimWhiteLightLevel * 0.42f).coerceIn(0.06f, 0.34f)))
                        .testTag("dim_white_light_screen_veil")
                )
            }

            // Percentage settings popover appears ONLY when holding (long-pressing) the Dim White Light button
            // and closes automatically on selection
            if (showDimWhiteLightPopover) {
                DimWhiteLightLevelPopover(
                    currentLevel = dimWhiteLightLevel,
                    isDimWhiteLightOn = isDimWhiteLightOn,
                    onSelectLevel = { level ->
                        SystemStatusBarHelper.setDimWhiteLightLevel(context, level) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onDismiss = { showDimWhiteLightPopover = false }
                )
            }
        }
    }
}

/**
 * Center-Clustered, Responsive-Size Vertical Dock Column:
 * - Clusters around the vertical **Center of the screen** (`Alignment.CenterVertically`) and uses
 *   `wrapContentHeight()` so the dock size shrinks or grows dynamically based on the number of elements
 *   in the dock, radiating outward from the screen center.
 * - Top Cluster: Dedicated Anki Studio Dock (`AnkiTopDockSection`) with hold-and-rearrange buttons.
 * - Center Base: Separate Pill-Shaped Home Button (`HomeAlphabetSnapPill`) or Dual-Persona
 *   Neumorphic Side-Edge Knurled Wheel (`KnurledSideWheel`).
 * - Bottom Cluster: Launcher Dock (`VerticalReversibleDock`) with Pomodoro & pinned app shortcuts,
 *   responsive in height to the number of elements and supporting hold-and-rearrange on demand.
 */
@Composable
private fun VerticalDockColumn(
    condensedThumbDock: Boolean,
    dockSide: DockSide,
    navigationControlStyle: NavigationControlStyle,
    isAnkiStudioOpen: Boolean,
    isAlphabetBrowserOpen: Boolean,
    snappedAlphabetLetter: Char,
    highlightedApp: LaunchableApp?,
    dueCardsCount: Int,
    selectedDeck: String,
    ankiCardCursorBadge: String,
    activePersonaWheelMap: Map<WheelGestureSlot, WheelAction>,
    pomodoroState: PomodoroState,
    ankiDockOrder: List<String>,
    bottomDockItemIds: List<String>,
    allApps: List<LaunchableApp>,
    onToggleAnkiStudio: () -> Unit,
    onCycleAnkiDeck: () -> Unit,
    onQuickFlipAnkiCard: () -> Unit,
    onQuickAddAnkiCard: () -> Unit,
    onOpenAnkiPackageHub: () -> Unit,
    onMoveAnkiDockButton: (String, Int) -> Unit,
    onTapHomePill: () -> Unit,
    onSwipeDownHomePillStep: () -> Unit,
    onHoldHomePill: () -> Unit,
    onExecuteWheelGesture: (WheelGestureSlot, Int) -> Unit,
    onOpenPomodoroPopover: () -> Unit,
    onTogglePomodoroPlayPause: () -> Unit,
    onLaunchApp: (LaunchableApp) -> Unit,
    onMoveBottomDockItem: (String, Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val columnWidth = if (condensedThumbDock) 58.dp else 66.dp
    var isDockRearrangeMode by remember { mutableStateOf(false) }
    var selectedRearrangeId by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .width(columnWidth)
            .fillMaxHeight(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (condensedThumbDock) 7.dp else 9.dp, Alignment.CenterVertically)
        ) {
            // Optional Rearrange Mode Banner Bar above the center cluster when rearranging dock buttons
            if (isDockRearrangeMode) {
                DockRearrangeControlBar(
                    condensed = condensedThumbDock,
                    onMoveUp = {
                        val id = selectedRearrangeId ?: return@DockRearrangeControlBar
                        if (id in DeviceLauncherHelper.DEFAULT_ANKI_DOCK_ORDER) {
                            onMoveAnkiDockButton(id, -1)
                        } else {
                            onMoveBottomDockItem(id, -1)
                        }
                    },
                    onMoveDown = {
                        val id = selectedRearrangeId ?: return@DockRearrangeControlBar
                        if (id in DeviceLauncherHelper.DEFAULT_ANKI_DOCK_ORDER) {
                            onMoveAnkiDockButton(id, 1)
                        } else {
                            onMoveBottomDockItem(id, 1)
                        }
                    },
                    onDone = {
                        isDockRearrangeMode = false
                        selectedRearrangeId = null
                    }
                )
            }

            // 1. TOP CLUSTER: Dedicated Anki Studio Dock (wrapContentHeight — responsive to its elements)
            AnkiTopDockSection(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                condensed = condensedThumbDock,
                isAnkiStudioOpen = isAnkiStudioOpen,
                dueCardsCount = dueCardsCount,
                selectedDeck = selectedDeck,
                orderedButtons = ankiDockOrder,
                isRearrangeMode = isDockRearrangeMode,
                selectedRearrangeId = selectedRearrangeId,
                onSelectForRearrange = { buttonId ->
                    isDockRearrangeMode = true
                    selectedRearrangeId = buttonId
                },
                onDragMoveButton = { buttonId, delta ->
                    onMoveAnkiDockButton(buttonId, delta)
                },
                onToggleAnkiStudio = onToggleAnkiStudio,
                onCycleAnkiDeck = onCycleAnkiDeck,
                onQuickFlipAnkiCard = onQuickFlipAnkiCard,
                onQuickAddAnkiCard = onQuickAddAnkiCard,
                onOpenAnkiPackageHub = onOpenAnkiPackageHub
            )

            // 2. CENTER BASE: Configurable Navigation Control Style
            // Either the Neumorphic Side-Edge Knurled Wheel OR the Classic Home Pill Button
            if (navigationControlStyle == NavigationControlStyle.TACTILE_SIDE_WHEEL) {
                KnurledSideWheel(
                    condensed = condensedThumbDock,
                    dockSide = dockSide,
                    isHomeActive = !isAnkiStudioOpen && !isAlphabetBrowserOpen,
                    isAnkiStudioOpen = isAnkiStudioOpen,
                    isAlphabetBrowserOpen = isAlphabetBrowserOpen,
                    highlightedApp = highlightedApp,
                    snappedAlphabetLetter = snappedAlphabetLetter,
                    selectedAnkiDeck = selectedDeck,
                    ankiCardCursorBadge = ankiCardCursorBadge,
                    activePersonaActionMap = activePersonaWheelMap,
                    onExecuteWheelGesture = onExecuteWheelGesture
                )
            } else {
                HomeAlphabetSnapPill(
                    condensed = condensedThumbDock,
                    isHomeActive = !isAnkiStudioOpen && !isAlphabetBrowserOpen,
                    isAlphabetBrowserOpen = isAlphabetBrowserOpen,
                    snappedAlphabetLetter = snappedAlphabetLetter,
                    onTapHome = onTapHomePill,
                    onSwipeDownAlphabetStep = onSwipeDownHomePillStep,
                    onHoldHomeOptions = onHoldHomePill
                )
            }

            // 3. BOTTOM CLUSTER: Responsive-Size Vertical Dock (Pomodoro + Pinned Apps, hold & rearrange)
            VerticalReversibleDock(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                condensedThumbDock = condensedThumbDock,
                pomodoroState = pomodoroState,
                bottomDockItemIds = bottomDockItemIds,
                allApps = allApps,
                isRearrangeMode = isDockRearrangeMode,
                selectedRearrangeId = selectedRearrangeId,
                onSelectForRearrange = { itemId ->
                    isDockRearrangeMode = true
                    selectedRearrangeId = itemId
                },
                onDragMoveItem = { itemId, delta ->
                    onMoveBottomDockItem(itemId, delta)
                },
                onOpenPomodoroPopover = onOpenPomodoroPopover,
                onTogglePomodoroPlayPause = onTogglePomodoroPlayPause,
                onLaunchApp = onLaunchApp
            )
        }

        // Very subtle Launcher Settings button tucked at the lower corner of the dock
        Box(
            modifier = Modifier
                .align(if (dockSide == DockSide.RIGHT) Alignment.BottomEnd else Alignment.BottomStart)
                .padding(bottom = 2.dp, start = 2.dp, end = 2.dp)
                .size(if (condensedThumbDock) 24.dp else 26.dp)
                .neuPressed(
                    palette = palette,
                    cornerRadius = 8.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.borderSubtle.copy(alpha = 0.25f)
                )
                .clickable(onClick = onOpenSettings)
                .testTag("dock_settings_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = "Launcher settings",
                tint = palette.textMuted.copy(alpha = 0.52f),
                modifier = Modifier.size(if (condensedThumbDock) 12.dp else 13.dp)
            )
        }
    }
}

/**
 * Compact `↑` / `↓` / `✓` control bar displayed at the top of the dock cluster whenever the user
 * holds a dock button to rearrange dock buttons on demand.
 */
@Composable
private fun DockRearrangeControlBar(
    condensed: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDone: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val btnSize = if (condensed) 26.dp else 30.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .neuPressed(
                palette = palette,
                cornerRadius = 14.dp,
                ecoMode = ecoMode,
                accentBorder = palette.primary
            )
            .padding(vertical = 4.dp, horizontal = 3.dp)
            .testTag("dock_rearrange_control_bar"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(btnSize)
                    .neuRaised(palette = palette, cornerRadius = 8.dp, elevation = 2.dp, ecoMode = ecoMode)
                    .clickable(onClick = onMoveUp)
                    .testTag("dock_rearrange_move_up"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowUp,
                    contentDescription = "Move dock button up",
                    tint = palette.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(btnSize)
                    .neuRaised(palette = palette, cornerRadius = 8.dp, elevation = 2.dp, ecoMode = ecoMode)
                    .clickable(onClick = onMoveDown)
                    .testTag("dock_rearrange_move_down"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Move dock button down",
                    tint = palette.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(palette.primary)
                .clickable(onClick = onDone)
                .padding(vertical = 3.dp)
                .testTag("dock_rearrange_done"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Finish rearranging dock",
                tint = palette.background,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/**
 * Separate Pill-Shaped Home Button:
 * - Pill shape (`RoundedCornerShape(percent = 50)`).
 * - Tap: Returns to Home Screen.
 * - One-way downward swipe: Steps through the list of all installed apps alphabetically with
 *   one-way snap per alphabet letter (`A` -> `B` -> `C` ...).
 * - Hold (long-press): Opens popover with Recent Apps and Launcher Settings.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeAlphabetSnapPill(
    condensed: Boolean,
    isHomeActive: Boolean,
    isAlphabetBrowserOpen: Boolean,
    snappedAlphabetLetter: Char,
    onTapHome: () -> Unit,
    onSwipeDownAlphabetStep: () -> Unit,
    onHoldHomeOptions: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val density = LocalDensity.current

    val pillWidth = if (condensed) 56.dp else 64.dp
    val pillHeight = if (condensed) 34.dp else 38.dp
    val stepThresholdPx = with(density) { 18.dp.toPx() }

    var downwardAccumPx by remember { mutableFloatStateOf(0f) }
    var totalDownwardDragPx by remember { mutableFloatStateOf(0f) }
    var snappedStepsInGesture by remember { mutableStateOf(0) }

    val pillMod = if (isHomeActive || isAlphabetBrowserOpen) {
        Modifier.neuRaised(
            palette = palette,
            cornerRadius = 50.dp,
            elevation = if (condensed) 5.dp else 6.dp,
            ecoMode = ecoMode,
            accentBorder = if (isAlphabetBrowserOpen) palette.secondary else palette.primary
        )
    } else {
        Modifier.neuPressed(
            palette = palette,
            cornerRadius = 50.dp,
            ecoMode = ecoMode,
            accentBorder = palette.borderSubtle
        )
    }

    Box(
        modifier = Modifier
            .size(width = pillWidth, height = pillHeight)
            .then(pillMod)
            .combinedClickable(
                onClick = onTapHome,
                onLongClick = onHoldHomeOptions
            )
            .pointerInput(stepThresholdPx) {
                detectVerticalDragGestures(
                    onDragStart = {
                        downwardAccumPx = 0f
                        totalDownwardDragPx = 0f
                        snappedStepsInGesture = 0
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        // Strictly one-way downward swipe snap per alphabet letter
                        if (dragAmount > 0f) {
                            downwardAccumPx += dragAmount
                            totalDownwardDragPx += dragAmount
                            while (downwardAccumPx >= stepThresholdPx) {
                                downwardAccumPx -= stepThresholdPx
                                snappedStepsInGesture += 1
                                onSwipeDownAlphabetStep()
                            }
                        }
                    },
                    onDragEnd = {
                        // Ensure a quick short downward flick also snaps one alphabet step
                        if (snappedStepsInGesture == 0 && totalDownwardDragPx >= stepThresholdPx * 0.42f) {
                            onSwipeDownAlphabetStep()
                        }
                        downwardAccumPx = 0f
                        totalDownwardDragPx = 0f
                        snappedStepsInGesture = 0
                    }
                )
            }
            .testTag("home_alphabet_snap_pill"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Home,
                contentDescription = "Home pill (swipe down for alphabetical apps, hold for recent apps & settings)",
                tint = if (isAlphabetBrowserOpen) palette.secondary else palette.primary,
                modifier = Modifier.size(if (condensed) 14.dp else 16.dp)
            )
            if (isAlphabetBrowserOpen) {
                Text(
                    text = "$snappedAlphabetLetter▾",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (condensed) 9.5.sp else 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = palette.secondary
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Swipe down for alphabetical apps",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(if (condensed) 12.dp else 14.dp)
                )
            }
        }
    }
}

/**
 * Popover shown when holding (long-pressing) the pill-shaped Home button:
 * Displays options for **Recent Apps** and **Launcher Settings**.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomePillHoldOptionsPopover(
    recentApps: List<LaunchableApp>,
    dockSide: DockSide,
    onLaunchRecentApp: (LaunchableApp) -> Unit,
    onOpenLauncherSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val alignment = if (dockSide == DockSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(
                start = if (dockSide == DockSide.LEFT) 74.dp else 16.dp,
                end = if (dockSide == DockSide.RIGHT) 74.dp else 16.dp,
                top = 24.dp,
                bottom = 24.dp
            ),
        contentAlignment = alignment
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = 24.dp,
                    elevation = 8.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary
                )
                .clickable(enabled = false) {}
                .padding(16.dp)
                .testTag("home_pill_hold_popover"),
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
                        imageVector = Icons.Outlined.History,
                        contentDescription = "Recent apps",
                        tint = palette.primary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "RECENT APPS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .neuPressed(palette = palette, cornerRadius = 9.dp, ecoMode = ecoMode)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close Home options",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Recent Apps Icon Grid
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                recentApps.take(6).forEach { app ->
                    Column(
                        modifier = Modifier
                            .width(74.dp)
                            .neuPressed(palette = palette, cornerRadius = 14.dp, ecoMode = ecoMode)
                            .clickable { onLaunchRecentApp(app) }
                            .padding(vertical = 8.dp, horizontal = 6.dp)
                            .testTag("recent_app_${app.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        AppIconGraphic(
                            app = app,
                            iconSize = 30.dp,
                            fallbackTint = palette.primary,
                            palette = palette
                        )
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Launcher Settings Option Button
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
                    .clickable(onClick = onOpenLauncherSettings)
                    .padding(vertical = 12.dp, horizontal = 14.dp)
                    .testTag("home_hold_open_settings_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Launcher settings",
                        tint = palette.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Launcher Settings",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

/**
 * Dedicated Anki Section in the top half of the center-clustered Vertical Dock.
 * Uses `wrapContentHeight()` and compact spacing so its size adapts to its elements,
 * and supports holding any button to rearrange the Anki dock buttons on demand.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnkiTopDockSection(
    modifier: Modifier = Modifier,
    condensed: Boolean,
    isAnkiStudioOpen: Boolean,
    dueCardsCount: Int,
    selectedDeck: String,
    orderedButtons: List<String>,
    isRearrangeMode: Boolean,
    selectedRearrangeId: String?,
    onSelectForRearrange: (String) -> Unit,
    onDragMoveButton: (String, Int) -> Unit,
    onToggleAnkiStudio: () -> Unit,
    onCycleAnkiDeck: () -> Unit,
    onQuickFlipAnkiCard: () -> Unit,
    onQuickAddAnkiCard: () -> Unit,
    onOpenAnkiPackageHub: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current

    val containerRadius = if (condensed) 20.dp else 24.dp
    val btnSize = if (condensed) 38.dp else 44.dp
    val btnRadius = if (condensed) 12.dp else 14.dp
    val spacing = if (condensed) 5.dp else 7.dp

    val deckCode = remember(selectedDeck) {
        if (selectedDeck == LauncherViewModel.ALL_DECKS) {
            "ALL"
        } else {
            selectedDeck.trim().take(3).uppercase()
        }
    }

    Column(
        modifier = modifier
            .neuRaised(
                palette = palette,
                cornerRadius = containerRadius,
                elevation = if (condensed) 5.dp else 6.dp,
                ecoMode = ecoMode,
                accentBorder = if (isAnkiStudioOpen) palette.secondary else palette.secondary.copy(alpha = 0.35f)
            )
            .padding(vertical = if (condensed) 6.dp else 8.dp, horizontal = if (condensed) 5.dp else 7.dp)
            .testTag("anki_top_dock_section"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically)
    ) {
        orderedButtons.forEach { buttonId ->
            val isSelectedForRearrange = isRearrangeMode && selectedRearrangeId == buttonId
            var dragAccumY by remember { mutableFloatStateOf(0f) }

            val dragModifier = Modifier.pointerInput(buttonId) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        dragAccumY = 0f
                        onSelectForRearrange(buttonId)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumY += dragAmount.y
                        if (dragAccumY > 36f) {
                            onDragMoveButton(buttonId, 1)
                            dragAccumY = 0f
                        } else if (dragAccumY < -36f) {
                            onDragMoveButton(buttonId, -1)
                            dragAccumY = 0f
                        }
                    }
                )
            }

            when (buttonId) {
                "ANKI_STUDIO" -> {
                    Box(
                        modifier = Modifier
                            .size(if (condensed) 42.dp else 48.dp)
                            .then(
                                if (isSelectedForRearrange || isAnkiStudioOpen) {
                                    Modifier.neuPressed(
                                        palette = palette,
                                        cornerRadius = if (condensed) 13.dp else 15.dp,
                                        ecoMode = ecoMode,
                                        accentBorder = if (isSelectedForRearrange) palette.primary else palette.secondary
                                    )
                                } else {
                                    Modifier.neuRaised(
                                        palette = palette,
                                        cornerRadius = if (condensed) 13.dp else 15.dp,
                                        elevation = 3.dp,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.secondary.copy(alpha = 0.65f)
                                    )
                                }
                            )
                            .combinedClickable(
                                onClick = {
                                    if (isRearrangeMode) onSelectForRearrange(buttonId) else onToggleAnkiStudio()
                                },
                                onLongClick = { onSelectForRearrange(buttonId) }
                            )
                            .then(dragModifier)
                            .testTag("dock_anki_studio_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Style,
                                contentDescription = "Open Anki Studio",
                                tint = palette.secondary,
                                modifier = Modifier.size(if (condensed) 16.dp else 18.dp)
                            )
                            Text(
                                text = if (dueCardsCount > 0) "$dueCardsCount DUE" else "ANKI",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (condensed) 8.sp else 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isAnkiStudioOpen) palette.secondary else palette.textPrimary
                            )
                        }
                    }
                }

                "ANKI_DECK" -> {
                    Box(
                        modifier = Modifier
                            .size(btnSize)
                            .neuPressed(
                                palette = palette,
                                cornerRadius = btnRadius,
                                ecoMode = ecoMode,
                                accentBorder = if (isSelectedForRearrange) palette.primary else palette.primary.copy(alpha = 0.45f)
                            )
                            .combinedClickable(
                                onClick = {
                                    if (isRearrangeMode) onSelectForRearrange(buttonId) else onCycleAnkiDeck()
                                },
                                onLongClick = { onSelectForRearrange(buttonId) }
                            )
                            .then(dragModifier)
                            .testTag("dock_anki_deck_cycle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = "Cycle active Anki deck",
                                tint = palette.primary,
                                modifier = Modifier.size(if (condensed) 14.dp else 16.dp)
                            )
                            Text(
                                text = deckCode,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (condensed) 8.sp else 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.primary
                            )
                        }
                    }
                }

                "ANKI_FLIP" -> {
                    Box(
                        modifier = Modifier
                            .size(btnSize)
                            .then(
                                if (isSelectedForRearrange) {
                                    Modifier.neuPressed(
                                        palette = palette,
                                        cornerRadius = btnRadius,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.primary
                                    )
                                } else {
                                    Modifier.neuRaised(
                                        palette = palette,
                                        cornerRadius = btnRadius,
                                        elevation = 3.dp,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.secondary.copy(alpha = 0.55f)
                                    )
                                }
                            )
                            .combinedClickable(
                                onClick = {
                                    if (isRearrangeMode) onSelectForRearrange(buttonId) else onQuickFlipAnkiCard()
                                },
                                onLongClick = { onSelectForRearrange(buttonId) }
                            )
                            .then(dragModifier)
                            .testTag("dock_anki_quick_flip"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.TouchApp,
                                contentDescription = "Flip Anki flashcard",
                                tint = palette.secondary,
                                modifier = Modifier.size(if (condensed) 14.dp else 16.dp)
                            )
                            Text(
                                text = "FLIP",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (condensed) 8.sp else 9.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.secondary
                            )
                        }
                    }
                }

                "ANKI_NEW" -> {
                    Box(
                        modifier = Modifier
                            .size(btnSize)
                            .then(
                                if (isSelectedForRearrange) {
                                    Modifier.neuPressed(
                                        palette = palette,
                                        cornerRadius = btnRadius,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.primary
                                    )
                                } else {
                                    Modifier.neuRaised(
                                        palette = palette,
                                        cornerRadius = btnRadius,
                                        elevation = 3.dp,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.primary.copy(alpha = 0.55f)
                                    )
                                }
                            )
                            .combinedClickable(
                                onClick = {
                                    if (isRearrangeMode) onSelectForRearrange(buttonId) else onQuickAddAnkiCard()
                                },
                                onLongClick = { onSelectForRearrange(buttonId) }
                            )
                            .then(dragModifier)
                            .testTag("dock_anki_quick_add"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Add new Anki flashcard",
                                tint = palette.primary,
                                modifier = Modifier.size(if (condensed) 14.dp else 16.dp)
                            )
                            Text(
                                text = "NEW",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (condensed) 8.sp else 9.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.primary
                            )
                        }
                    }
                }

                "ANKI_PKG" -> {
                    Box(
                        modifier = Modifier
                            .size(btnSize)
                            .neuPressed(
                                palette = palette,
                                cornerRadius = btnRadius,
                                ecoMode = ecoMode,
                                accentBorder = if (isSelectedForRearrange) palette.primary else palette.tertiary.copy(alpha = 0.6f)
                            )
                            .combinedClickable(
                                onClick = {
                                    if (isRearrangeMode) onSelectForRearrange(buttonId) else onOpenAnkiPackageHub()
                                },
                                onLongClick = { onSelectForRearrange(buttonId) }
                            )
                            .then(dragModifier)
                            .testTag("dock_anki_package_hub_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.FolderZip,
                                contentDescription = "Import or export .apkg and .colpkg",
                                tint = palette.tertiary,
                                modifier = Modifier.size(if (condensed) 14.dp else 16.dp)
                            )
                            Text(
                                text = "PKG",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (condensed) 8.sp else 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.tertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Center-Clustered, Responsive-Height Vertical Dock:
 * - Size (height) adapts dynamically to the number of elements in [bottomDockItemIds].
 * - Every element (Pomodoro timer and pinned app shortcuts) can be rearranged on demand
 *   by holding and dragging vertically or using the rearrange arrows.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VerticalReversibleDock(
    modifier: Modifier = Modifier,
    condensedThumbDock: Boolean,
    pomodoroState: PomodoroState,
    bottomDockItemIds: List<String>,
    allApps: List<LaunchableApp>,
    isRearrangeMode: Boolean,
    selectedRearrangeId: String?,
    onSelectForRearrange: (String) -> Unit,
    onDragMoveItem: (String, Int) -> Unit,
    onOpenPomodoroPopover: () -> Unit,
    onTogglePomodoroPlayPause: () -> Unit,
    onLaunchApp: (LaunchableApp) -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val appById = remember(allApps) { allApps.associateBy { it.id } }

    val dockModifier = if (condensedThumbDock) {
        modifier
            .neuRaised(
                palette = palette,
                cornerRadius = 20.dp,
                elevation = 5.dp,
                ecoMode = ecoMode
            )
            .padding(vertical = 6.dp, horizontal = 5.dp)
            .testTag("vertical_home_dock")
    } else {
        modifier
            .neuRaised(
                palette = palette,
                cornerRadius = 24.dp,
                elevation = 6.dp,
                ecoMode = ecoMode
            )
            .padding(vertical = 8.dp, horizontal = 7.dp)
            .testTag("vertical_home_dock")
    }

    val appButtonSize = if (condensedThumbDock) 38.dp else 44.dp
    val appCornerRadius = if (condensedThumbDock) 12.dp else 14.dp
    val appIconSize = if (condensedThumbDock) 21.dp else 25.dp
    val itemSpacing = if (condensedThumbDock) 5.dp else 7.dp

    Column(
        modifier = dockModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterVertically)
    ) {
        bottomDockItemIds.forEach { itemId ->
            val isSelectedForRearrange = isRearrangeMode && selectedRearrangeId == itemId
            var dragAccumY by remember { mutableFloatStateOf(0f) }

            val dragMod = Modifier.pointerInput(itemId) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        dragAccumY = 0f
                        onSelectForRearrange(itemId)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumY += dragAmount.y
                        if (dragAccumY > 36f) {
                            onDragMoveItem(itemId, 1)
                            dragAccumY = 0f
                        } else if (dragAccumY < -36f) {
                            onDragMoveItem(itemId, -1)
                            dragAccumY = 0f
                        }
                    }
                )
            }

            if (itemId == LauncherViewModel.DOCK_ITEM_POMODORO) {
                DockPomodoroTimerIcon(
                    state = pomodoroState,
                    condensed = condensedThumbDock,
                    isSelectedForRearrange = isSelectedForRearrange,
                    palette = palette,
                    ecoMode = ecoMode,
                    dragModifier = dragMod,
                    onTap = {
                        if (isRearrangeMode) {
                            onSelectForRearrange(itemId)
                        } else {
                            onOpenPomodoroPopover()
                        }
                    },
                    onLongPress = {
                        onSelectForRearrange(itemId)
                    }
                )
            } else {
                val app = appById[itemId] ?: return@forEach
                Box(
                    modifier = Modifier
                        .size(appButtonSize)
                        .then(
                            if (isSelectedForRearrange) {
                                Modifier.neuPressed(
                                    palette = palette,
                                    cornerRadius = appCornerRadius,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.primary
                                )
                            } else {
                                Modifier.neuRaised(
                                    palette = palette,
                                    cornerRadius = appCornerRadius,
                                    elevation = if (condensedThumbDock) 3.dp else 4.dp,
                                    ecoMode = ecoMode
                                )
                            }
                        )
                        .combinedClickable(
                            onClick = {
                                if (isRearrangeMode) {
                                    onSelectForRearrange(itemId)
                                } else {
                                    onLaunchApp(app)
                                }
                            },
                            onLongClick = {
                                onSelectForRearrange(itemId)
                            }
                        )
                        .then(dragMod)
                        .testTag("dock_app_${app.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    AppIconGraphic(
                        app = app,
                        iconSize = appIconSize,
                        fallbackTint = palette.textPrimary,
                        palette = palette
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockPomodoroTimerIcon(
    state: PomodoroState,
    condensed: Boolean,
    isSelectedForRearrange: Boolean,
    palette: NeuPalette,
    ecoMode: Boolean,
    dragModifier: Modifier,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val baseAccentColor = when (state.phase) {
        PomodoroPhase.FOCUS, PomodoroPhase.DEEP_WORK -> palette.secondary
        PomodoroPhase.SHORT_BREAK, PomodoroPhase.LONG_BREAK -> palette.primary
    }
    val dynamicBorderColor = if (state.isRunning && state.progressFraction in 0.01f..0.15f) {
        palette.againColor
    } else {
        baseAccentColor
    }

    val animatedProgress by animateFloatAsState(
        targetValue = state.progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (ecoMode) 0 else 350),
        label = "pomodoroBorderProgress"
    )

    val buttonSize = if (condensed) 42.dp else 48.dp
    val cornerRadius = if (condensed) 13.dp else 15.dp
    val containerMod = if (state.isRunning || isSelectedForRearrange) {
        Modifier.neuPressed(
            palette = palette,
            cornerRadius = cornerRadius,
            ecoMode = ecoMode,
            accentBorder = if (isSelectedForRearrange) palette.primary else Color.Transparent
        )
    } else {
        Modifier.neuRaised(
            palette = palette,
            cornerRadius = cornerRadius,
            elevation = 3.dp,
            ecoMode = ecoMode,
            accentBorder = Color.Transparent
        )
    }

    Box(
        modifier = Modifier
            .size(buttonSize)
            .then(containerMod)
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            )
            .then(dragModifier)
            .testTag("dock_pomodoro_timer_icon"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = if (state.isRunning) 2.6.dp.toPx() else 2.2.dp.toPx()
            val inset = strokePx / 2f
            val w = size.width
            val h = size.height
            val r = (cornerRadius.toPx() - inset).coerceAtLeast(2f)

            val fullBorderPath = Path().apply {
                moveTo(w / 2f, inset)
                lineTo(w - inset - r, inset)
                arcTo(
                    rect = Rect(w - inset - 2f * r, inset, w - inset, inset + 2f * r),
                    startAngleDegrees = -90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(w - inset, h - inset - r)
                arcTo(
                    rect = Rect(w - inset - 2f * r, h - inset - 2f * r, w - inset, h - inset),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(inset + r, h - inset)
                arcTo(
                    rect = Rect(inset, h - inset - 2f * r, inset + 2f * r, h - inset),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(inset, inset + r)
                arcTo(
                    rect = Rect(inset, inset, inset + 2f * r, inset + 2f * r),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(w / 2f, inset)
            }

            drawPath(
                path = fullBorderPath,
                color = palette.borderSubtle.copy(alpha = 0.7f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            if (animatedProgress > 0.001f) {
                val pathMeasure = PathMeasure()
                pathMeasure.setPath(fullBorderPath, false)
                val activeBorderPath = Path()
                pathMeasure.getSegment(
                    startDistance = 0f,
                    stopDistance = pathMeasure.length * animatedProgress,
                    destination = activeBorderPath,
                    startWithMoveTo = true
                )
                drawPath(
                    path = activeBorderPath,
                    color = if (state.isRunning) dynamicBorderColor else dynamicBorderColor.copy(alpha = 0.8f),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = if (state.isRunning) Icons.Outlined.Pause else Icons.Outlined.Timer,
                    contentDescription = "Pomodoro timer",
                    tint = dynamicBorderColor,
                    modifier = Modifier.size(if (condensed) 10.dp else 11.dp)
                )
                if (!condensed) {
                    Text(
                        text = state.phase.shortLabel.take(3),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = palette.textSecondary
                    )
                }
            }
            Text(
                text = state.formattedTime,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (condensed) 9.sp else 10.5.sp,
                color = if (state.isRunning) dynamicBorderColor else palette.textPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PomodoroDockPopover(
    state: PomodoroState,
    dockSide: DockSide,
    condensedThumbDock: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onReset: () -> Unit,
    onSelectPhase: (PomodoroPhase) -> Unit,
    onAddFiveMinutes: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val accentColor = when (state.phase) {
        PomodoroPhase.FOCUS, PomodoroPhase.DEEP_WORK -> palette.secondary
        PomodoroPhase.SHORT_BREAK, PomodoroPhase.LONG_BREAK -> palette.primary
    }

    val popoverAlignment = when {
        condensedThumbDock && dockSide == DockSide.LEFT -> Alignment.BottomStart
        condensedThumbDock && dockSide == DockSide.RIGHT -> Alignment.BottomEnd
        dockSide == DockSide.LEFT -> Alignment.TopStart
        else -> Alignment.TopEnd
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(
                start = if (dockSide == DockSide.LEFT) 76.dp else 16.dp,
                end = if (dockSide == DockSide.RIGHT) 76.dp else 16.dp,
                top = 36.dp,
                bottom = 24.dp
            ),
        contentAlignment = popoverAlignment
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = 24.dp,
                    elevation = 8.dp,
                    ecoMode = ecoMode,
                    accentBorder = accentColor
                )
                .clickable(enabled = false) {}
                .padding(18.dp)
                .testTag("pomodoro_dock_popover"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "POMODORO FOCUS",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                    Text(
                        text = "${state.phase.fullLabel} · ${state.completedFocusSessions} cycles today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .neuPressed(palette = palette, cornerRadius = 10.dp, ecoMode = ecoMode)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close Pomodoro panel",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(136.dp)
                    .neuPressed(
                        palette = palette,
                        cornerRadius = 68.dp,
                        ecoMode = ecoMode
                    )
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 6.dp.toPx()
                    drawArc(
                        color = palette.borderSubtle,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = 360f * state.progressFraction,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.formattedTime,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (state.isRunning) "RUNNING" else "PAUSED",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .minimumInteractiveComponentSize()
                        .neuRaised(
                            palette = palette,
                            cornerRadius = 14.dp,
                            elevation = 4.dp,
                            ecoMode = ecoMode,
                            accentBorder = accentColor
                        )
                        .clickable(onClick = onTogglePlayPause)
                        .padding(vertical = 10.dp)
                        .testTag("pomodoro_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (state.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (state.isRunning) "Pause timer" else "Start timer",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (state.isRunning) "Pause" else "Start",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .neuRaised(palette = palette, cornerRadius = 14.dp, elevation = 3.dp, ecoMode = ecoMode)
                        .clickable(onClick = onAddFiveMinutes)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("pomodoro_add_5m_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+5m",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .minimumInteractiveComponentSize()
                        .neuPressed(palette = palette, cornerRadius = 14.dp, ecoMode = ecoMode)
                        .clickable(onClick = onReset)
                        .testTag("pomodoro_reset_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Reset Pomodoro timer",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PomodoroPhase.entries.forEach { phase ->
                    val selected = state.phase == phase
                    val mod = if (selected) {
                        Modifier.neuPressed(
                            palette = palette,
                            cornerRadius = 10.dp,
                            ecoMode = ecoMode,
                            accentBorder = accentColor
                        )
                    } else {
                        Modifier.neuRaised(
                            palette = palette,
                            cornerRadius = 10.dp,
                            elevation = 2.dp,
                            ecoMode = ecoMode
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .then(mod)
                            .clickable { onSelectPhase(phase) }
                            .padding(vertical = 8.dp)
                            .testTag("pomodoro_phase_${phase.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${phase.defaultMinutes}m",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) accentColor else palette.textPrimary
                            )
                            Text(
                                text = phase.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = palette.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
