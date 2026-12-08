package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AnkiFlashcard
import com.example.data.DeviceLauncherHelper
import com.example.data.DockSide
import com.example.data.LaunchableApp
import com.example.data.LauncherProfile
import com.example.data.SystemBarNotificationItem
import com.example.data.SystemNotificationHub
import com.example.data.SystemStatusBarTelemetry
import com.example.data.UiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.NeuAnkiTheme
import com.example.ui.theme.NeuPalette
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised
import com.example.ui.theme.paletteForMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun LauncherRootShell(
    viewModel: LauncherViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val flashcardsState by viewModel.flashcardsState.collectAsStateWithLifecycle()
    val selectedDeck by viewModel.selectedDeck.collectAsStateWithLifecycle()
    val isCardFlipped by viewModel.isCardFlipped.collectAsStateWithLifecycle()
    val showHint by viewModel.showHint.collectAsStateWithLifecycle()
    val studyAheadMode by viewModel.studyAheadMode.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.statusBannerMessage.collectAsStateWithLifecycle()
    val pomodoroState by viewModel.pomodoroState.collectAsStateWithLifecycle()
    val osNotifications by SystemNotificationHub.activeOsNotifications.collectAsStateWithLifecycle()
    val isListenerEnabled by SystemNotificationHub.isListenerEnabled.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: LauncherProfile()
    val flashcards = (flashcardsState as? UiState.Success)?.data ?: emptyList()

    val palette = remember(profile.themeMode) { paletteForMode(profile.themeMode) }
    val ecoMode = profile.batteryEcoMode
    val dockSide = remember(profile.dockPosition) { DockSide.fromRaw(profile.dockPosition) }

    val allApps = remember(context) { DeviceLauncherHelper.loadLaunchableApps(context) }
    var batteryTelemetry by remember {
        mutableStateOf(DeviceLauncherHelper.readBatteryTelemetry(context))
    }
    var statusBarTelemetry by remember {
        mutableStateOf(SystemNotificationHub.readSystemStatusBarTelemetry(context))
    }

    LaunchedEffect(Unit) {
        SystemNotificationHub.refreshPermissionState(context)
        batteryTelemetry = DeviceLauncherHelper.readBatteryTelemetry(context)
        statusBarTelemetry = SystemNotificationHub.readSystemStatusBarTelemetry(context)
        while (true) {
            delay(15_000L)
            statusBarTelemetry = SystemNotificationHub.readSystemStatusBarTelemetry(context)
            SystemNotificationHub.refreshFromService()
        }
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(3200L)
            viewModel.showBannerMessage(null)
        }
    }

    // 3 Vertically Aligned Pages:
    // Page 0: Minimalist Home + Quick Anki Preview + Battery Efficiency Monitor
    // Page 1: Integrated Anki Spaced-Repetition Review Studio (also reachable by right-side swipe from Home!)
    // Page 2: Ultra-Fast Minimalist App Speed-Drawer
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val continuousPageProgress by remember {
        derivedStateOf {
            (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 2f)
        }
    }

    var showSettingsModal by remember { mutableStateOf(false) }
    var showCardEditorModal by remember { mutableStateOf(false) }
    var showPomodoroPopover by remember { mutableStateOf(false) }
    var showNotificationPopover by remember { mutableStateOf(false) }
    var selectedNotificationKey by remember { mutableStateOf<String?>(null) }
    var editingCard by remember { mutableStateOf<AnkiFlashcard?>(null) }

    val nowMillis = System.currentTimeMillis()
    val dueCardsCount = remember(flashcards, nowMillis) {
        flashcards.count { it.dueEpochMillis <= nowMillis }
    }

    var horizontalDragDelta by remember { mutableFloatStateOf(0f) }

    NeuAnkiTheme(palette = palette, batteryEcoMode = ecoMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .pointerInput(pagerState.currentPage) {
                    detectHorizontalDragGestures(
                        onDragStart = { horizontalDragDelta = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            horizontalDragDelta += dragAmount
                        },
                        onDragEnd = {
                            if (pagerState.currentPage == 0 && horizontalDragDelta < -90f) {
                                scope.launch { pagerState.animateScrollToPage(1) }
                            } else if (pagerState.currentPage == 1 && horizontalDragDelta > 90f) {
                                scope.launch { pagerState.animateScrollToPage(0) }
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
                verticalAlignment = Alignment.Top
            ) {
                if (dockSide == DockSide.LEFT) {
                    VerticalDockColumn(
                        condensedThumbDock = profile.condensedThumbDock,
                        currentPage = pagerState.currentPage,
                        pageProgress = continuousPageProgress,
                        dueCardsCount = dueCardsCount,
                        pomodoroState = pomodoroState,
                        isListenerEnabled = isListenerEnabled,
                        statusBarTelemetry = statusBarTelemetry,
                        osNotifications = osNotifications,
                        pinnedApps = resolvePinnedApps(allApps, profile.dockPackages),
                        onSelectPage = { page -> scope.launch { pagerState.animateScrollToPage(page) } },
                        onOpenPomodoroPopover = { showPomodoroPopover = !showPomodoroPopover },
                        onTogglePomodoroPlayPause = { viewModel.togglePomodoroRunning() },
                        onOpenNotificationPopover = { notifKey ->
                            selectedNotificationKey = notifKey
                            showNotificationPopover = true
                        },
                        onTriggerNotificationIntent = { item ->
                            SystemNotificationHub.triggerNotificationIntent(context, item) { notice ->
                                viewModel.showBannerMessage(notice)
                            }
                        },
                        onClearAllOsNotifications = {
                            SystemNotificationHub.clearAllClearableOsNotifications()
                        },
                        onRequestListenerAccess = {
                            SystemNotificationHub.openNotificationListenerSettings(context) { notice ->
                                viewModel.showBannerMessage(notice)
                            }
                        },
                        onExpandSystemShade = {
                            expandAndroidNotificationShade(context) {
                                showNotificationPopover = true
                            }
                        },
                        onQuickFlipAnkiCard = { viewModel.flipCard() },
                        onQuickAddAnkiCard = {
                            editingCard = null
                            showCardEditorModal = true
                        },
                        onLaunchApp = { app ->
                            DeviceLauncherHelper.launchApp(context, app) { notice ->
                                viewModel.showBannerMessage(notice)
                            }
                        },
                        onOpenSettings = { showSettingsModal = true }
                    )
                }

                // Single full-height vertically aligned pager
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("vertical_launcher_pager"),
                    pageSpacing = 14.dp
                ) { pageIndex ->
                    when (pageIndex) {
                        0 -> MinimalistHomePage(
                            profile = profile,
                            flashcards = flashcards,
                            battery = batteryTelemetry,
                            allApps = allApps,
                            onOpenAnkiPage = {
                                scope.launch { pagerState.animateScrollToPage(1) }
                            },
                            onOpenAppDrawer = {
                                scope.launch { pagerState.animateScrollToPage(2) }
                            },
                            onLaunchApp = { app ->
                                DeviceLauncherHelper.launchApp(context, app) { notice ->
                                    viewModel.showBannerMessage(notice)
                                }
                            },
                            onToggleEcoMode = { viewModel.toggleBatteryEcoMode() },
                            onOpenSettings = { showSettingsModal = true }
                        )

                        1 -> AnkiReviewPage(
                            profile = profile,
                            flashcards = flashcards,
                            selectedDeck = selectedDeck,
                            isCardFlipped = isCardFlipped,
                            showHint = showHint,
                            studyAheadMode = studyAheadMode,
                            onSelectDeck = { viewModel.selectDeck(it) },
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
                            onRestoreStarterDecks = { viewModel.restoreStarterDecks() },
                            onBackToHome = {
                                scope.launch { pagerState.animateScrollToPage(0) }
                            }
                        )

                        2 -> MinimalistAppDrawerPage(
                            allApps = allApps,
                            pinnedIds = profile.dockPackages.toSet(),
                            onLaunchApp = { app ->
                                DeviceLauncherHelper.launchApp(context, app) { notice ->
                                    viewModel.showBannerMessage(notice)
                                }
                            },
                            onToggleDockPin = { appId -> viewModel.toggleAppInDock(appId) },
                            onBackToHome = {
                                scope.launch { pagerState.animateScrollToPage(0) }
                            }
                        )
                    }
                }

                if (dockSide == DockSide.RIGHT) {
                    VerticalDockColumn(
                        condensedThumbDock = profile.condensedThumbDock,
                        currentPage = pagerState.currentPage,
                        pageProgress = continuousPageProgress,
                        dueCardsCount = dueCardsCount,
                        pomodoroState = pomodoroState,
                        isListenerEnabled = isListenerEnabled,
                        statusBarTelemetry = statusBarTelemetry,
                        osNotifications = osNotifications,
                        pinnedApps = resolvePinnedApps(allApps, profile.dockPackages),
                        onSelectPage = { page -> scope.launch { pagerState.animateScrollToPage(page) } },
                        onOpenPomodoroPopover = { showPomodoroPopover = !showPomodoroPopover },
                        onTogglePomodoroPlayPause = { viewModel.togglePomodoroRunning() },
                        onOpenNotificationPopover = { notifKey ->
                            selectedNotificationKey = notifKey
                            showNotificationPopover = true
                        },
                        onTriggerNotificationIntent = { item ->
                            SystemNotificationHub.triggerNotificationIntent(context, item) { notice ->
                                viewModel.showBannerMessage(notice)
                            }
                        },
                        onClearAllOsNotifications = {
                            SystemNotificationHub.clearAllClearableOsNotifications()
                        },
                        onRequestListenerAccess = {
                            SystemNotificationHub.openNotificationListenerSettings(context) { notice ->
                                viewModel.showBannerMessage(notice)
                            }
                        },
                        onExpandSystemShade = {
                            expandAndroidNotificationShade(context) {
                                showNotificationPopover = true
                            }
                        },
                        onQuickFlipAnkiCard = { viewModel.flipCard() },
                        onQuickAddAnkiCard = {
                            editingCard = null
                            showCardEditorModal = true
                        },
                        onLaunchApp = { app ->
                            DeviceLauncherHelper.launchApp(context, app) { notice ->
                                viewModel.showBannerMessage(notice)
                            }
                        },
                        onOpenSettings = { showSettingsModal = true }
                    )
                }
            }

            // Floating Neuromorphic System Notification Bar Drawer Popover anchored beside the top-half notification dock
            if (showNotificationPopover) {
                NotificationDockPopover(
                    isListenerEnabled = isListenerEnabled,
                    statusBarTelemetry = statusBarTelemetry,
                    osNotifications = osNotifications,
                    selectedNotificationKey = selectedNotificationKey,
                    dockSide = dockSide,
                    onDismiss = { showNotificationPopover = false },
                    onTriggerNotificationIntent = { item ->
                        showNotificationPopover = false
                        SystemNotificationHub.triggerNotificationIntent(context, item) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onDismissItem = { key -> SystemNotificationHub.dismissOsNotification(key) },
                    onClearAll = { SystemNotificationHub.clearAllClearableOsNotifications() },
                    onRequestListenerAccess = {
                        SystemNotificationHub.openNotificationListenerSettings(context) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onExpandSystemShade = {
                        expandAndroidNotificationShade(context) { notice ->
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
                    battery = batteryTelemetry,
                    onDismiss = { showSettingsModal = false },
                    onSelectDockSide = { viewModel.setDockSide(it) },
                    onToggleCondensedThumbDock = { viewModel.toggleCondensedThumbDock() },
                    onSelectTheme = { viewModel.setThemeMode(it) },
                    onToggleEcoMode = { viewModel.toggleBatteryEcoMode() },
                    onUpdateDailyGoal = { viewModel.updateDailyGoal(it) },
                    onRestoreStarterDecks = { viewModel.restoreStarterDecks() }
                )
            }

            if (showCardEditorModal) {
                val existingDecks = remember(flashcards) {
                    flashcards.map { it.deckName }.distinct().sorted()
                }
                FlashcardEditorModal(
                    initialCard = editingCard,
                    availableDecks = existingDecks,
                    onDismiss = { showCardEditorModal = false },
                    onSave = { deck, front, back, hint, tags ->
                        val target = editingCard
                        if (target == null) {
                            viewModel.addFlashcard(deck, front, back, hint, tags)
                        } else {
                            viewModel.updateFlashcard(target.id, deck, front, back, hint, tags)
                        }
                        showCardEditorModal = false
                    }
                )
            }
        }
    }
}

private fun resolvePinnedApps(
    allApps: List<LaunchableApp>,
    dockPackageIds: List<String>
): List<LaunchableApp> {
    val map = allApps.associateBy { it.id }
    val resolved = dockPackageIds.mapNotNull { map[it] }
    return if (resolved.isNotEmpty()) resolved else allApps.take(5)
}

/**
 * Full-height dock edge column:
 * - Top Half (50%): VerticalNotificationDockSection (replaces the Android system notification/status bar;
 *   shows only external OS notifications and system status indicators, with zero launcher app notifications)
 * - Bottom Half (50%): VerticalReversibleDock (condensed one-thumb navigation, Pomodoro & app dock)
 */
@Composable
private fun VerticalDockColumn(
    condensedThumbDock: Boolean,
    currentPage: Int,
    pageProgress: Float,
    dueCardsCount: Int,
    pomodoroState: PomodoroState,
    isListenerEnabled: Boolean,
    statusBarTelemetry: SystemStatusBarTelemetry,
    osNotifications: List<SystemBarNotificationItem>,
    pinnedApps: List<LaunchableApp>,
    onSelectPage: (Int) -> Unit,
    onOpenPomodoroPopover: () -> Unit,
    onTogglePomodoroPlayPause: () -> Unit,
    onOpenNotificationPopover: (String?) -> Unit,
    onTriggerNotificationIntent: (SystemBarNotificationItem) -> Unit,
    onClearAllOsNotifications: () -> Unit,
    onRequestListenerAccess: () -> Unit,
    onExpandSystemShade: () -> Unit,
    onQuickFlipAnkiCard: () -> Unit,
    onQuickAddAnkiCard: () -> Unit,
    onLaunchApp: (LaunchableApp) -> Unit,
    onOpenSettings: () -> Unit
) {
    val columnWidth = if (condensedThumbDock) 58.dp else 66.dp

    Column(
        modifier = Modifier
            .width(columnWidth)
            .fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (condensedThumbDock) {
            // Top half (50%) of the dock screen space: System Notification Bar Replacement
            VerticalNotificationDockSection(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                condensedThumbDock = true,
                isListenerEnabled = isListenerEnabled,
                statusBarTelemetry = statusBarTelemetry,
                osNotifications = osNotifications,
                onOpenNotificationPopover = onOpenNotificationPopover,
                onTriggerNotificationIntent = onTriggerNotificationIntent,
                onClearAllOsNotifications = onClearAllOsNotifications,
                onRequestListenerAccess = onRequestListenerAccess,
                onExpandSystemShade = onExpandSystemShade
            )
        }

        // Bottom half (50% in condensed thumb mode, or 100% in classic mode): Vertical Home Dock
        VerticalReversibleDock(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            condensedThumbDock = condensedThumbDock,
            currentPage = currentPage,
            pageProgress = pageProgress,
            dueCardsCount = dueCardsCount,
            pomodoroState = pomodoroState,
            pinnedApps = pinnedApps,
            onSelectPage = onSelectPage,
            onOpenPomodoroPopover = onOpenPomodoroPopover,
            onTogglePomodoroPlayPause = onTogglePomodoroPlayPause,
            onQuickFlipAnkiCard = onQuickFlipAnkiCard,
            onQuickAddAnkiCard = onQuickAddAnkiCard,
            onLaunchApp = onLaunchApp,
            onOpenSettings = onOpenSettings
        )
    }
}

@Composable
fun VerticalReversibleDock(
    modifier: Modifier = Modifier,
    condensedThumbDock: Boolean,
    currentPage: Int,
    pageProgress: Float,
    dueCardsCount: Int,
    pomodoroState: PomodoroState,
    pinnedApps: List<LaunchableApp>,
    onSelectPage: (Int) -> Unit,
    onOpenPomodoroPopover: () -> Unit,
    onTogglePomodoroPlayPause: () -> Unit,
    onQuickFlipAnkiCard: () -> Unit,
    onQuickAddAnkiCard: () -> Unit,
    onLaunchApp: (LaunchableApp) -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current

    val dockModifier = if (condensedThumbDock) {
        modifier
            .neuRaised(
                palette = palette,
                cornerRadius = 22.dp,
                elevation = 5.dp,
                ecoMode = ecoMode
            )
            .padding(vertical = 7.dp, horizontal = 5.dp)
            .testTag("vertical_home_dock")
    } else {
        modifier
            .neuRaised(
                palette = palette,
                cornerRadius = 26.dp,
                elevation = 6.dp,
                ecoMode = ecoMode
            )
            .padding(vertical = 10.dp, horizontal = 7.dp)
            .testTag("vertical_home_dock")
    }

    val appButtonSize = if (condensedThumbDock) 38.dp else 46.dp
    val appCornerRadius = if (condensedThumbDock) 12.dp else 15.dp
    val appIconSize = if (condensedThumbDock) 18.dp else 21.dp

    Column(
        modifier = dockModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. TOP: Tactile Neuromorphic Vertical Slider Track ("The Spine") + Baked-In Pomodoro Timer Icon
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (condensedThumbDock) 5.dp else 8.dp)
        ) {
            VerticalSpineNavigationTrack(
                currentPage = currentPage,
                pageProgress = pageProgress,
                dueCardsCount = dueCardsCount,
                condensed = condensedThumbDock,
                palette = palette,
                ecoMode = ecoMode,
                onSelectPage = onSelectPage
            )

            // Small Neuromorphic Pomodoro Timer Dial baked directly into the Vertical Dock
            DockPomodoroTimerIcon(
                state = pomodoroState,
                condensed = condensedThumbDock,
                palette = palette,
                ecoMode = ecoMode,
                onTap = onOpenPomodoroPopover,
                onLongPress = onTogglePomodoroPlayPause
            )
        }

        // 2. MIDDLE: Contextual One-Handed Anki Capsule + Pinned App Shortcuts
        val middleModifier = Modifier
            .weight(1f, fill = false)
            .padding(vertical = if (condensedThumbDock) 4.dp else 6.dp)
            .verticalScroll(rememberScrollState())

        Column(
            modifier = middleModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (condensedThumbDock) 5.dp else 8.dp)
        ) {
            AnimatedVisibility(
                visible = currentPage == 1,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuPressed(
                            palette = palette,
                            cornerRadius = if (condensedThumbDock) 14.dp else 18.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.secondary.copy(alpha = 0.5f)
                        )
                        .padding(vertical = if (condensedThumbDock) 4.dp else 6.dp, horizontal = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (condensedThumbDock) 4.dp else 6.dp)
                ) {
                    val quickBtnSize = if (condensedThumbDock) 36.dp else 44.dp
                    Box(
                        modifier = Modifier
                            .size(quickBtnSize)
                            .neuRaised(
                                palette = palette,
                                cornerRadius = if (condensedThumbDock) 11.dp else 13.dp,
                                elevation = 3.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.secondary
                            )
                            .clickable(onClick = onQuickFlipAnkiCard)
                            .testTag("dock_anki_quick_flip"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.TouchApp,
                                contentDescription = "One-handed flip card",
                                tint = palette.secondary,
                                modifier = Modifier.size(if (condensedThumbDock) 15.dp else 16.dp)
                            )
                            if (!condensedThumbDock) {
                                Text(
                                    text = "FLIP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondary
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(quickBtnSize)
                            .neuRaised(
                                palette = palette,
                                cornerRadius = if (condensedThumbDock) 11.dp else 13.dp,
                                elevation = 3.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.primary
                            )
                            .clickable(onClick = onQuickAddAnkiCard)
                            .testTag("dock_anki_quick_add"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Quick add flashcard",
                                tint = palette.primary,
                                modifier = Modifier.size(if (condensedThumbDock) 15.dp else 16.dp)
                            )
                            if (!condensedThumbDock) {
                                Text(
                                    text = "NEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary
                                )
                            }
                        }
                    }
                }
            }

            pinnedApps.forEach { app ->
                Box(
                    modifier = Modifier
                        .size(appButtonSize)
                        .neuRaised(
                            palette = palette,
                            cornerRadius = appCornerRadius,
                            elevation = if (condensedThumbDock) 3.dp else 4.dp,
                            ecoMode = ecoMode
                        )
                        .clickable { onLaunchApp(app) }
                        .testTag("dock_app_${app.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = app.icon,
                        contentDescription = app.label,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(appIconSize)
                    )
                }
            }
        }

        // 3. BOTTOM: Launcher Settings Action Button (Dock reposition is inside Settings)
        Box(
            modifier = Modifier
                .size(appButtonSize)
                .neuPressed(
                    palette = palette,
                    cornerRadius = appCornerRadius,
                    ecoMode = ecoMode
                )
                .clickable(onClick = onOpenSettings)
                .testTag("dock_settings_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = "Launcher & dock settings",
                tint = palette.textSecondary,
                modifier = Modifier.size(if (condensedThumbDock) 17.dp else 20.dp)
            )
        }
    }
}

/**
 * Compact Neuromorphic Pomodoro Timer Icon baked directly into the Vertical Dock.
 * The button's rounded-rectangle border dynamically indicates the time remaining around its perimeter,
 * paired with a phase badge and live MM:SS countdown inside.
 * Tap to open the Pomodoro preset & control popover; long-press to instant Play/Pause.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockPomodoroTimerIcon(
    state: PomodoroState,
    condensed: Boolean,
    palette: NeuPalette,
    ecoMode: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val baseAccentColor = when (state.phase) {
        PomodoroPhase.FOCUS, PomodoroPhase.DEEP_WORK -> palette.secondary
        PomodoroPhase.SHORT_BREAK, PomodoroPhase.LONG_BREAK -> palette.primary
    }
    // Dynamically shift border color to urgent amber/coral when under 15% time left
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

    val buttonSize = if (condensed) 44.dp else 50.dp
    val cornerRadius = if (condensed) 14.dp else 16.dp
    val containerMod = if (state.isRunning) {
        Modifier.neuPressed(
            palette = palette,
            cornerRadius = cornerRadius,
            ecoMode = ecoMode,
            accentBorder = Color.Transparent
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
            .testTag("dock_pomodoro_timer_icon"),
        contentAlignment = Alignment.Center
    ) {
        // Dynamic button border that traces the rounded-rectangle perimeter according to time left
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = if (state.isRunning) 2.6.dp.toPx() else 2.2.dp.toPx()
            val inset = strokePx / 2f
            val w = size.width
            val h = size.height
            val r = (cornerRadius.toPx() - inset).coerceAtLeast(2f)

            val fullBorderPath = Path().apply {
                // Start at top-center and trace clockwise around the button border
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

            // Subtle recessed perimeter track for elapsed time
            drawPath(
                path = fullBorderPath,
                color = palette.borderSubtle.copy(alpha = 0.7f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Active border segment representing remaining time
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
                fontSize = if (condensed) 9.5.sp else 11.sp,
                color = if (state.isRunning) dynamicBorderColor else palette.textPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Floating Neuromorphic Pomodoro Control Popover anchored beside the Vertical Dock.
 */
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
            .background(Color.Black.copy(alpha = 0.45f))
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

            // Recessed Neuromorphic Countdown Dial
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

            // Primary Controls: Play/Pause, +5m, Reset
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

            // Phase Presets (25m Focus / 5m Break / 15m Rest / 50m Deep)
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

@Composable
private fun VerticalSpineNavigationTrack(
    currentPage: Int,
    pageProgress: Float,
    dueCardsCount: Int,
    condensed: Boolean,
    palette: NeuPalette,
    ecoMode: Boolean,
    onSelectPage: (Int) -> Unit
) {
    val density = LocalDensity.current
    val stepHeightDp = if (condensed) 32.dp else 46.dp
    val trackWidthDp = if (condensed) 46.dp else 52.dp
    val thumbWidthDp = if (condensed) 38.dp else 44.dp
    val trackPaddingDp = if (condensed) 4.dp else 4.dp
    val stepHeightPx = with(density) { stepHeightDp.toPx() }
    var dragAccumPx by remember { mutableFloatStateOf(0f) }

    val activeAccent = if (currentPage == 1) palette.secondary else palette.primary

    Box(
        modifier = Modifier
            .width(trackWidthDp)
            .height(stepHeightDp * 3 + trackPaddingDp * 2)
            .neuPressed(
                palette = palette,
                cornerRadius = if (condensed) 16.dp else 20.dp,
                ecoMode = ecoMode
            )
            .padding(trackPaddingDp)
            .pointerInput(currentPage, stepHeightPx) {
                detectVerticalDragGestures(
                    onDragStart = {
                        dragAccumPx = currentPage * stepHeightPx
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumPx = (dragAccumPx + dragAmount).coerceIn(0f, stepHeightPx * 2f)
                        val targetStop = (dragAccumPx / stepHeightPx).roundToInt().coerceIn(0, 2)
                        if (targetStop != currentPage) {
                            onSelectPage(targetStop)
                        }
                    }
                )
            }
            .testTag("vertical_spine_nav_track")
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .width(2.dp)
                .height(stepHeightDp * 2)
                .background(palette.borderSubtle, RoundedCornerShape(1.dp))
        )

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = 0,
                        y = (pageProgress * stepHeightPx).roundToInt()
                    )
                }
                .size(width = thumbWidthDp, height = stepHeightDp)
                .neuRaised(
                    palette = palette,
                    cornerRadius = if (condensed) 12.dp else 16.dp,
                    elevation = if (condensed) 3.dp else 4.dp,
                    ecoMode = ecoMode,
                    accentBorder = activeAccent
                )
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SpineStopItem(
                icon = Icons.Outlined.Home,
                label = "HOME",
                condensed = condensed,
                selected = currentPage == 0,
                badgeText = null,
                activeColor = palette.primary,
                palette = palette,
                heightDp = stepHeightDp,
                onClick = { onSelectPage(0) },
                tag = "dock_page_home"
            )

            SpineStopItem(
                icon = Icons.Outlined.Style,
                label = "ANKI",
                condensed = condensed,
                selected = currentPage == 1,
                badgeText = if (dueCardsCount > 0) dueCardsCount.toString() else null,
                activeColor = palette.secondary,
                palette = palette,
                heightDp = stepHeightDp,
                onClick = { onSelectPage(1) },
                tag = "dock_page_anki"
            )

            SpineStopItem(
                icon = Icons.Outlined.Apps,
                label = "APPS",
                condensed = condensed,
                selected = currentPage == 2,
                badgeText = null,
                activeColor = palette.primary,
                palette = palette,
                heightDp = stepHeightDp,
                onClick = { onSelectPage(2) },
                tag = "dock_page_apps"
            )
        }
    }
}

@Composable
private fun SpineStopItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    condensed: Boolean,
    selected: Boolean,
    badgeText: String?,
    activeColor: androidx.compose.ui.graphics.Color,
    palette: NeuPalette,
    heightDp: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) activeColor else palette.textMuted,
                modifier = Modifier.size(if (condensed) 16.dp else 18.dp)
            )
            if (!condensed) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) activeColor else palette.textMuted
                )
            }
        }

        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 1.dp)
                    .clip(CircleShape)
                    .background(palette.secondary)
                    .padding(horizontal = if (condensed) 3.dp else 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (condensed) 8.sp else 10.sp
                    ),
                    color = palette.background,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
