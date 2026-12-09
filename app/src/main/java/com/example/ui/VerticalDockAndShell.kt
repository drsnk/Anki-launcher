package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AnkiFlashcard
import com.example.data.BatteryTelemetry
import com.example.data.DeviceLauncherHelper
import com.example.data.DockShapeStyle
import com.example.data.DockSide
import com.example.data.LaunchableApp
import com.example.data.LauncherProfile
import com.example.data.SystemBarTileCategory
import com.example.data.SystemStatusBarHelper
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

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
    val iconPaddingDp by DeviceLauncherHelper.iconPaddingDp.collectAsStateWithLifecycle()
    val dockShapeStyle by DeviceLauncherHelper.dockShapeStyle.collectAsStateWithLifecycle()
    val syncShapeToQuickLaunch by DeviceLauncherHelper.syncShapeToQuickLaunch.collectAsStateWithLifecycle()

    val mobile5GMode by SystemStatusBarHelper.mobile5GMode.collectAsStateWithLifecycle()
    val isTorchOn by SystemStatusBarHelper.isTorchOn.collectAsStateWithLifecycle()
    val isDimWhiteLightOn by SystemStatusBarHelper.isDimWhiteLightOn.collectAsStateWithLifecycle()
    val dimWhiteLightLevel by SystemStatusBarHelper.dimWhiteLightLevel.collectAsStateWithLifecycle()
    val isExtraDimNightModeOn by SystemStatusBarHelper.isExtraDimNightModeOn.collectAsStateWithLifecycle()
    val ringerState by SystemStatusBarHelper.ringerState.collectAsStateWithLifecycle()
    val activeToggledCategories by SystemStatusBarHelper.activeToggledCategories.collectAsStateWithLifecycle()
    val enabledQuickSettingCategories by SystemStatusBarHelper.enabledCategories.collectAsStateWithLifecycle()

    // Passive Battery Telemetry & Clock Epoch Millis updated strictly via system BroadcastReceiver (zero polling)
    var passiveBatteryTelemetry by remember {
        mutableStateOf(DeviceLauncherHelper.readBatteryTelemetry(context))
    }
    var currentClockEpochMillis by remember {
        mutableLongStateOf(System.currentTimeMillis())
    }

    var baseTelemetry by remember {
        mutableStateOf(
            SystemStatusBarHelper.readStatusBarTelemetry(context, passiveBatteryTelemetry)
        )
    }
    val statusBarTelemetry = remember(
        baseTelemetry,
        passiveBatteryTelemetry,
        mobile5GMode,
        isTorchOn,
        isDimWhiteLightOn,
        dimWhiteLightLevel,
        isExtraDimNightModeOn,
        ringerState,
        activeToggledCategories
    ) {
        baseTelemetry.copy(
            batteryPercentage = passiveBatteryTelemetry.percentage,
            isCharging = passiveBatteryTelemetry.charging,
            ringerState = ringerState,
            mobile5GMode = mobile5GMode,
            isTorchOn = isTorchOn,
            isDimWhiteLightOn = isDimWhiteLightOn,
            dimWhiteLightLevel = dimWhiteLightLevel,
            isExtraDimNightModeOn = isExtraDimNightModeOn,
            activeToggledCategories = activeToggledCategories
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

    // Action-triggered runtime permission handler: NEVER invoked on app startup; ONLY triggered directly by user UI interactions
    var pendingPermissionInteraction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val deferredAction = pendingPermissionInteraction
        pendingPermissionInteraction = null
        if (isGranted) {
            deferredAction?.invoke()
        } else {
            deferredAction?.invoke()
            viewModel.showBannerMessage("Permission optional · Continuing with in-app mode")
        }
    }

    val runWithInteractionPermission: (Boolean, () -> Unit) -> Unit = { requiresNotificationPerm, action ->
        if (requiresNotificationPerm &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SystemStatusBarHelper.needsNotificationRuntimePermission(context)
        ) {
            pendingPermissionInteraction = action
            runtimePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        SystemStatusBarHelper.ensureInitialized(context)
        DeviceLauncherHelper.ensureInitialized(context)
        val unregisterPassiveStatusReceiver = SystemStatusBarHelper.registerPassiveStatusBroadcastReceiver(
            context = context,
            onBatteryChanged = { updatedBattery ->
                passiveBatteryTelemetry = updatedBattery
            },
            onClockTick = { epochMillis ->
                currentClockEpochMillis = epochMillis
            }
        )
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onAppForegrounded()
                    currentClockEpochMillis = System.currentTimeMillis()
                    baseTelemetry = SystemStatusBarHelper.readStatusBarTelemetry(context, passiveBatteryTelemetry)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            unregisterPassiveStatusReceiver()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(3000L)
            viewModel.showBannerMessage(null)
        }
    }

    val sortedAllApps = remember(allApps) {
        allApps.sortedBy { it.label.trim().lowercase() }
    }

    val availableAlphabetLetters = remember(sortedAllApps) {
        val letters = sortedAllApps.map { app ->
            val first = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            if (first in 'A'..'Z') first else '#'
        }.distinct().sorted()
        letters.ifEmpty { listOf('A') }
    }

    var isAnkiStudioOpen by remember { mutableStateOf(false) }
    var isAlphabetBrowserOpen by remember { mutableStateOf(false) }
    var isReachabilityActive by remember { mutableStateOf(false) }
    var snappedAlphabetLetter by remember(availableAlphabetLetters) {
        mutableStateOf(availableAlphabetLetters.firstOrNull() ?: 'A')
    }
    var highlightedAppIndex by remember(sortedAllApps) { mutableStateOf(0) }
    val highlightedApp = remember(sortedAllApps, highlightedAppIndex) {
        if (sortedAllApps.isEmpty()) null
        else sortedAllApps[highlightedAppIndex.coerceIn(0, sortedAllApps.lastIndex)]
    }

    var showHomePillHoldPopover by remember { mutableStateOf(false) }
    var showSettingsModal by remember { mutableStateOf(false) }
    var showCardEditorModal by remember { mutableStateOf(false) }
    var showPackageHubModal by remember { mutableStateOf(false) }
    var showPomodoroPopover by remember { mutableStateOf(false) }
    var showNotificationPopover by remember { mutableStateOf(false) }
    var showDimWhiteLightPopover by remember { mutableStateOf(false) }
    var activeTweakCategory by remember { mutableStateOf<SystemBarTileCategory?>(null) }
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

    val normalizedBottomDockItems = remember(profile.dockPackages) {
        viewModel.normalizedDockItems(profile.dockPackages)
    }
    val recentApps = remember(allApps, recentAppIds) {
        val map = allApps.associateBy { it.id }
        val resolved = recentAppIds.mapNotNull { map[it] }
        if (resolved.isNotEmpty()) resolved else allApps.take(5)
    }

    // One-way downward snap per alphabet letter when swiping down on the circular Home button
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

    // Universal Back Dispatcher integrated into the circular Home button (Double-Tap = Back)
    val performUniversalBack: () -> Unit = {
        when {
            activeTweakCategory != null -> activeTweakCategory = null
            showDimWhiteLightPopover -> showDimWhiteLightPopover = false
            showHomePillHoldPopover -> showHomePillHoldPopover = false
            showPomodoroPopover -> showPomodoroPopover = false
            showNotificationPopover -> showNotificationPopover = false
            showCardEditorModal -> showCardEditorModal = false
            showPackageHubModal -> showPackageHubModal = false
            showSettingsModal -> showSettingsModal = false
            isReachabilityActive -> {
                isReachabilityActive = false
                viewModel.showBannerMessage("Exited One-Handed Reachability")
            }
            isAlphabetBrowserOpen -> {
                isAlphabetBrowserOpen = false
                viewModel.showBannerMessage("Back · Returned to Home")
            }
            isAnkiStudioOpen -> {
                if (isCardFlipped) {
                    viewModel.flipCard()
                    viewModel.showBannerMessage("Back · Flipped to Card Front")
                } else {
                    isAnkiStudioOpen = false
                    viewModel.showBannerMessage("Back · Returned to Home")
                }
            }
            else -> {
                viewModel.showBannerMessage("Back · Already at Home")
            }
        }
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
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dockSide == DockSide.LEFT) {
                    VerticalDockColumn(
                        condensedThumbDock = profile.condensedThumbDock,
                        dockSide = dockSide,
                        dockShapeStyle = dockShapeStyle,
                        iconPaddingDp = iconPaddingDp,
                        isAnkiStudioOpen = isAnkiStudioOpen,
                        isAlphabetBrowserOpen = isAlphabetBrowserOpen,
                        isReachabilityActive = isReachabilityActive,
                        snappedAlphabetLetter = snappedAlphabetLetter,
                        dueCardsCount = dueCardsCount,
                        selectedDeck = selectedDeck,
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
                            isReachabilityActive = false
                        },
                        onDoubleTapHomePillBack = performUniversalBack,
                        onSwipeDownHomePillStep = stepOneAlphabetDown,
                        onSwipeInwardHomePillShade = {
                            SystemStatusBarHelper.pullDownSystemNotifications(context) { notice ->
                                viewModel.showBannerMessage(notice)
                            }
                        },
                        onSwipeUpHomePillReachability = {
                            isReachabilityActive = !isReachabilityActive
                            viewModel.showBannerMessage(
                                if (isReachabilityActive) "One-Handed Reachability ON" else "One-Handed Reachability OFF"
                            )
                        },
                        onHoldHomePill = {
                            showHomePillHoldPopover = true
                        },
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

                // Main Content Viewport with One-Handed Reachability Pull-Down Support
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val reachabilitySpacerTarget = if (isReachabilityActive) (maxHeight * 0.34f).coerceIn(130.dp, 260.dp) else 0.dp
                    val animatedReachabilityHeight by animateDpAsState(
                        targetValue = reachabilitySpacerTarget,
                        animationSpec = tween(durationMillis = if (ecoMode) 0 else 240),
                        label = "oneHandedReachabilityShift"
                    )
                    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
                    val reachabilityPillRadius = if (isCircular) 50.dp else 6.dp

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top Strip: Debossed Canvas Clock + Passive BroadcastReceiver Battery Indicator
                        TopDebossedStatusBarStrip(
                            clockEpochMillis = currentClockEpochMillis,
                            batteryTelemetry = passiveBatteryTelemetry,
                            isExtraDimActive = isExtraDimNightModeOn,
                            dockShapeStyle = dockShapeStyle,
                            onPullNotificationShade = {
                                SystemStatusBarHelper.pullDownSystemNotifications(context) { notice ->
                                    viewModel.showBannerMessage(notice)
                                }
                            },
                            onToggleExtraDimNightMode = {
                                SystemStatusBarHelper.toggleExtraDimNightReadingMode(
                                    context = context,
                                    launchSystemExtraDimIntent = true
                                ) { notice ->
                                    viewModel.showBannerMessage(notice)
                                }
                            }
                        )

                        // One-Handed Reachability Top Pull-Down Area (slides upper content down into thumb reach)
                        AnimatedVisibility(
                            visible = isReachabilityActive || animatedReachabilityHeight > 4.dp,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(animatedReachabilityHeight.coerceAtLeast(48.dp))
                                    .neuPressed(
                                        palette = palette,
                                        cornerRadius = if (isCircular) 20.dp else 6.dp,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.primary.copy(alpha = 0.45f)
                                    )
                                    .clickable { isReachabilityActive = false }
                                    .padding(12.dp)
                                    .testTag("one_handed_reachability_banner"),
                                contentAlignment = Alignment.BottomCenter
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
                                            imageVector = Icons.Outlined.VerticalAlignBottom,
                                            contentDescription = "One-handed reachability active",
                                            tint = palette.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "ONE-HANDED THUMB REACH",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.primary
                                            )
                                            Text(
                                                text = "Tap anywhere here or Home circle to restore full height",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .neuRaised(
                                                    palette = palette,
                                                    cornerRadius = reachabilityPillRadius,
                                                    elevation = 2.dp,
                                                    ecoMode = ecoMode
                                                )
                                                .clickable {
                                                    SystemStatusBarHelper.pullDownSystemNotifications(context) { notice ->
                                                        viewModel.showBannerMessage(notice)
                                                    }
                                                }
                                                .padding(horizontal = 9.dp, vertical = 5.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Shade",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.secondary
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .neuRaised(
                                                    palette = palette,
                                                    cornerRadius = reachabilityPillRadius,
                                                    elevation = 2.dp,
                                                    ecoMode = ecoMode
                                                )
                                                .clickable { isReachabilityActive = false }
                                                .padding(horizontal = 9.dp, vertical = 5.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Reset ↑",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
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
                                        dockShapeStyle = dockShapeStyle,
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
                                        iconPaddingDp = iconPaddingDp,
                                        dockShapeStyle = dockShapeStyle,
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
                                        iconPaddingDp = iconPaddingDp,
                                        dockShapeStyle = dockShapeStyle,
                                        syncShapeToQuickLaunch = syncShapeToQuickLaunch,
                                        statusBarTelemetry = statusBarTelemetry,
                                        systemBarTiles = systemBarTiles,
                                        onQuickLaunchSystemTile = { category ->
                                            val needsNotifPerm = category == SystemBarTileCategory.NOTIFICATION_HISTORY
                                            runWithInteractionPermission(needsNotifPerm) {
                                                if (category == SystemBarTileCategory.DND_MODES &&
                                                    !SystemStatusBarHelper.hasDndPolicyAccess(context)
                                                ) {
                                                    SystemStatusBarHelper.requestDndPolicyAccessFromUserInteraction(context) { notice ->
                                                        viewModel.showBannerMessage(notice)
                                                    }
                                                } else {
                                                    SystemStatusBarHelper.launchSystemBarAction(context, category) { notice ->
                                                        viewModel.showBannerMessage(notice)
                                                    }
                                                }
                                            }
                                        },
                                        onHoldTileForTweak = { category ->
                                            activeTweakCategory = category
                                        },
                                        onOpenQuickSettingsCustomizer = { tileId ->
                                            selectedTileId = tileId
                                            showNotificationPopover = true
                                        },
                                        onOpenDimWhiteLightPopover = {
                                            activeTweakCategory = SystemBarTileCategory.DIM_WHITE_LIGHT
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

                        // Bottom Navigation Buttons Bar in the One-Handed Thumb Zone
                        BottomNavigationButtonsBar(
                            isHomeActive = !isAnkiStudioOpen && !isAlphabetBrowserOpen,
                            isAlphabetBrowserOpen = isAlphabetBrowserOpen,
                            isAnkiStudioOpen = isAnkiStudioOpen,
                            dueCardsCount = dueCardsCount,
                            dockShapeStyle = dockShapeStyle,
                            onBackClick = performUniversalBack,
                            onHomeClick = {
                                isAnkiStudioOpen = false
                                isAlphabetBrowserOpen = false
                                isReachabilityActive = false
                            },
                            onAppsClick = {
                                isAnkiStudioOpen = false
                                isAlphabetBrowserOpen = !isAlphabetBrowserOpen
                            },
                            onAnkiClick = {
                                isAlphabetBrowserOpen = false
                                isAnkiStudioOpen = !isAnkiStudioOpen
                            },
                            onRecentsClick = {
                                showHomePillHoldPopover = true
                            }
                        )
                    }
                }

                if (dockSide == DockSide.RIGHT) {
                    VerticalDockColumn(
                        condensedThumbDock = profile.condensedThumbDock,
                        dockSide = dockSide,
                        dockShapeStyle = dockShapeStyle,
                        iconPaddingDp = iconPaddingDp,
                        isAnkiStudioOpen = isAnkiStudioOpen,
                        isAlphabetBrowserOpen = isAlphabetBrowserOpen,
                        isReachabilityActive = isReachabilityActive,
                        snappedAlphabetLetter = snappedAlphabetLetter,
                        dueCardsCount = dueCardsCount,
                        selectedDeck = selectedDeck,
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
                            isReachabilityActive = false
                        },
                        onDoubleTapHomePillBack = performUniversalBack,
                        onSwipeDownHomePillStep = stepOneAlphabetDown,
                        onSwipeInwardHomePillShade = {
                            SystemStatusBarHelper.pullDownSystemNotifications(context) { notice ->
                                viewModel.showBannerMessage(notice)
                            }
                        },
                        onSwipeUpHomePillReachability = {
                            isReachabilityActive = !isReachabilityActive
                            viewModel.showBannerMessage(
                                if (isReachabilityActive) "One-Handed Reachability ON" else "One-Handed Reachability OFF"
                            )
                        },
                        onHoldHomePill = {
                            showHomePillHoldPopover = true
                        },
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

            // Home Circular Button Hold Popover: Recent Apps, System Navigation Actions & Launcher Settings
            if (showHomePillHoldPopover) {
                HomePillHoldOptionsPopover(
                    recentApps = recentApps,
                    dockSide = dockSide,
                    dockShapeStyle = dockShapeStyle,
                    iconPaddingDp = iconPaddingDp,
                    isReachabilityActive = isReachabilityActive,
                    onLaunchRecentApp = { app ->
                        showHomePillHoldPopover = false
                        DeviceLauncherHelper.launchApp(context, app) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onTriggerBack = {
                        showHomePillHoldPopover = false
                        performUniversalBack()
                    },
                    onPullNotificationShade = {
                        showHomePillHoldPopover = false
                        SystemStatusBarHelper.pullDownSystemNotifications(context) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onToggleReachability = {
                        showHomePillHoldPopover = false
                        isReachabilityActive = !isReachabilityActive
                        viewModel.showBannerMessage(
                            if (isReachabilityActive) "One-Handed Reachability ON" else "One-Handed Reachability OFF"
                        )
                    },
                    onOpenLauncherSettings = {
                        showHomePillHoldPopover = false
                        showSettingsModal = true
                    },
                    onDismiss = { showHomePillHoldPopover = false }
                )
            }

            // Dock-Side Anchored Hold-to-Tweak Popover for any Quick Settings button
            val heldCategory = activeTweakCategory
            if (heldCategory != null) {
                QuickSettingTweakPopover(
                    category = heldCategory,
                    statusBarTelemetry = statusBarTelemetry,
                    enabledCategories = enabledQuickSettingCategories.toSet(),
                    dockSide = dockSide,
                    dockShapeStyle = dockShapeStyle,
                    onTogglePrimary = {
                        SystemStatusBarHelper.launchSystemBarAction(context, heldCategory) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onSelect5GMode = { targetMode ->
                        SystemStatusBarHelper.setMobileData5GMode(
                            context = context,
                            targetMode = targetMode,
                            openSystemNetworkSettings = false
                        ) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onOpen5gRadioInfo = {
                        activeTweakCategory = null
                        SystemStatusBarHelper.open5gNrOnlyRadioInfoScreen(context) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onSelectDimLevel = { level ->
                        SystemStatusBarHelper.setDimWhiteLightLevel(context, level) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onSelectRingerState = { ringer ->
                        SystemStatusBarHelper.setRingerState(context, ringer) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onOpenSystemSettingsForTile = { category ->
                        activeTweakCategory = null
                        SystemStatusBarHelper.openSystemSettingsForTile(context, category) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onTogglePinInBar = { category ->
                        SystemStatusBarHelper.toggleQuickSettingTileInDock(context, category) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onOpenAllTilesCustomizer = {
                        val id = heldCategory.id
                        activeTweakCategory = null
                        selectedTileId = id
                        showNotificationPopover = true
                    },
                    onDismiss = { activeTweakCategory = null }
                )
            }

            // Floating Neuromorphic Quick Settings Hub & Customization Modal
            if (showNotificationPopover) {
                NotificationDockPopover(
                    statusBarTelemetry = statusBarTelemetry,
                    allQuickSettingsTiles = allQuickSettingsTiles,
                    enabledCategories = enabledQuickSettingCategories.toSet(),
                    selectedTileId = selectedTileId,
                    dockSide = dockSide,
                    dockShapeStyle = dockShapeStyle,
                    onDismiss = { showNotificationPopover = false },
                    onLaunchSystemTile = { category ->
                        SystemStatusBarHelper.launchSystemBarAction(context, category) { notice ->
                            viewModel.showBannerMessage(notice)
                        }
                    },
                    onOpenDimWhiteLightPopover = {
                        showNotificationPopover = false
                        activeTweakCategory = SystemBarTileCategory.DIM_WHITE_LIGHT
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
                    dockShapeStyle = dockShapeStyle,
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
                val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
                Box(
                    modifier = Modifier
                        .neuRaised(
                            palette = palette,
                            cornerRadius = if (isCircular) 50.dp else 6.dp,
                            elevation = 6.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.primary
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp)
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
                    iconPaddingDp = iconPaddingDp,
                    dockShapeStyle = dockShapeStyle,
                    syncShapeToQuickLaunch = syncShapeToQuickLaunch,
                    onDismiss = { showSettingsModal = false },
                    onUpdateIconPaddingDp = { newPadDp ->
                        DeviceLauncherHelper.setIconPaddingDp(context, newPadDp)
                    },
                    onSelectDockShapeStyle = { newDockShape ->
                        DeviceLauncherHelper.setDockShapeStyle(context, newDockShape)
                        viewModel.showBannerMessage("Theme Geometry: ${newDockShape.label}")
                    },
                    onToggleSyncShapeToQuickLaunch = { sync ->
                        DeviceLauncherHelper.setSyncShapeToQuickLaunch(context, sync)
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

            // Night / Reading Mode ("Extra Dim") low-glare reading overlay equivalent
            if (isExtraDimNightModeOn) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0A0908).copy(alpha = (0.18f + dimWhiteLightLevel * 0.45f).coerceIn(0.20f, 0.52f)))
                        .testTag("extra_dim_night_screen_veil")
                )
            }

            // Soft Dim White Light reading lamp screen filter ONLY (clutter-free)
            if (isDimWhiteLightOn) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF6F2EA).copy(alpha = (dimWhiteLightLevel * 0.42f).coerceIn(0.06f, 0.34f)))
                        .testTag("dim_white_light_screen_veil")
                )
            }

            if (showDimWhiteLightPopover) {
                DimWhiteLightLevelPopover(
                    currentLevel = dimWhiteLightLevel,
                    isDimWhiteLightOn = isDimWhiteLightOn,
                    dockSide = dockSide,
                    dockShapeStyle = dockShapeStyle,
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
 * - Top Cluster: Dedicated Anki Studio Dock (`AnkiTopDockSection`) with hold-and-rearrange buttons.
 * - Center Focal Base: Enlarged Circular System-Navigation Home Button (`HomeAlphabetSnapPill`)
 *   integrating Home, Back (double-tap), A–Z App Snap (swipe down), Notification Shade (swipe inward),
 *   One-Handed Reachability (swipe up), and Recent Apps (hold).
 * - Bottom Cluster: Launcher Dock (`VerticalReversibleDock`) with Pomodoro & pinned app shortcuts.
 */
@Composable
private fun VerticalDockColumn(
    condensedThumbDock: Boolean,
    dockSide: DockSide,
    dockShapeStyle: DockShapeStyle,
    iconPaddingDp: Int,
    isAnkiStudioOpen: Boolean,
    isAlphabetBrowserOpen: Boolean,
    isReachabilityActive: Boolean,
    snappedAlphabetLetter: Char,
    dueCardsCount: Int,
    selectedDeck: String,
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
    onDoubleTapHomePillBack: () -> Unit,
    onSwipeDownHomePillStep: () -> Unit,
    onSwipeInwardHomePillShade: () -> Unit,
    onSwipeUpHomePillReachability: () -> Unit,
    onHoldHomePill: () -> Unit,
    onOpenPomodoroPopover: () -> Unit,
    onTogglePomodoroPlayPause: () -> Unit,
    onLaunchApp: (LaunchableApp) -> Unit,
    onMoveBottomDockItem: (String, Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val columnWidth = if (condensedThumbDock) 60.dp else 68.dp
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
            verticalArrangement = Arrangement.spacedBy(if (condensedThumbDock) 8.dp else 10.dp, Alignment.CenterVertically)
        ) {
            if (isDockRearrangeMode) {
                DockRearrangeControlBar(
                    condensed = condensedThumbDock,
                    dockShapeStyle = dockShapeStyle,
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

            // 1. TOP CLUSTER: Dedicated Anki Studio Dock
            AnkiTopDockSection(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                condensed = condensedThumbDock,
                dockShapeStyle = dockShapeStyle,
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

            // 2. CENTER FOCAL BASE: Enlarged Circular System-Navigation Home Button
            HomeAlphabetSnapPill(
                condensed = condensedThumbDock,
                dockSide = dockSide,
                isHomeActive = !isAnkiStudioOpen && !isAlphabetBrowserOpen,
                isAlphabetBrowserOpen = isAlphabetBrowserOpen,
                isReachabilityActive = isReachabilityActive,
                snappedAlphabetLetter = snappedAlphabetLetter,
                onTapHome = onTapHomePill,
                onDoubleTapBack = onDoubleTapHomePillBack,
                onSwipeDownAlphabetStep = onSwipeDownHomePillStep,
                onSwipeInwardPullShade = onSwipeInwardHomePillShade,
                onSwipeUpToggleReachability = onSwipeUpHomePillReachability,
                onHoldHomeOptions = onHoldHomePill
            )

            // 3. BOTTOM CLUSTER: Responsive-Size Vertical Dock
            VerticalReversibleDock(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                condensedThumbDock = condensedThumbDock,
                dockShapeStyle = dockShapeStyle,
                iconPaddingDp = iconPaddingDp,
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
        val subtleBtnSize = if (condensedThumbDock) 24.dp else 26.dp
        val subtleBtnRadius = if (dockShapeStyle == DockShapeStyle.CIRCULAR_PILL) subtleBtnSize / 2f else 4.dp
        Box(
            modifier = Modifier
                .align(if (dockSide == DockSide.RIGHT) Alignment.BottomEnd else Alignment.BottomStart)
                .padding(bottom = 2.dp, start = 2.dp, end = 2.dp)
                .size(subtleBtnSize)
                .neuPressed(
                    palette = palette,
                    cornerRadius = subtleBtnRadius,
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

@Composable
private fun DockRearrangeControlBar(
    condensed: Boolean,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDone: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val btnSize = if (condensed) 26.dp else 30.dp
    val btnRadius = if (isCircular) btnSize / 2f else 4.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .neuPressed(
                palette = palette,
                cornerRadius = if (isCircular) 16.dp else 6.dp,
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
                    .neuRaised(palette = palette, cornerRadius = btnRadius, elevation = 2.dp, ecoMode = ecoMode)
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
                    .neuRaised(palette = palette, cornerRadius = btnRadius, elevation = 2.dp, ecoMode = ecoMode)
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
                .clip(RoundedCornerShape(if (isCircular) 50.dp else 4.dp))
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
 * Enlarged Circular All-In-One System-Navigation Home Button:
 * - Prominent 1:1 Circular geometry (`54.dp` condensed / `60.dp` standard, `CircleShape`).
 * - Single Tap: Returns to Home Screen (and resets One-Handed Reachability).
 * - Double Tap: Universal Back action (closes open modals/popovers or steps back to Home).
 * - Downward Drag: Steps alphabetically (`A` -> `B` -> `C` ...) through the Installed Apps Browser.
 * - Inward Horizontal Swipe (toward screen center): Pulls down the Android System Notification Shade.
 * - Upward Flick: Toggles One-Handed Reachability Mode (slides top screen content down into thumb reach).
 * - Hold (Long-Press): Opens the dock-side anchored Recent Apps & System Navigation popover.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeAlphabetSnapPill(
    condensed: Boolean,
    dockSide: DockSide = DockSide.RIGHT,
    isHomeActive: Boolean,
    isAlphabetBrowserOpen: Boolean,
    isReachabilityActive: Boolean = false,
    snappedAlphabetLetter: Char,
    onTapHome: () -> Unit,
    onDoubleTapBack: () -> Unit,
    onSwipeDownAlphabetStep: () -> Unit,
    onSwipeInwardPullShade: () -> Unit,
    onSwipeUpToggleReachability: () -> Unit,
    onHoldHomeOptions: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val density = LocalDensity.current

    val buttonDiameter = if (condensed) 54.dp else 60.dp
    val cornerRadius = buttonDiameter / 2f
    val stepThresholdPx = with(density) { 18.dp.toPx() }
    val inwardSwipeThresholdPx = with(density) { 26.dp.toPx() }
    val upwardSwipeThresholdPx = with(density) { 28.dp.toPx() }

    var downwardAccumPx by remember { mutableFloatStateOf(0f) }
    var totalDragX by remember { mutableFloatStateOf(0f) }
    var totalDragY by remember { mutableFloatStateOf(0f) }
    var snappedStepsInGesture by remember { mutableStateOf(0) }
    var gestureConsumedAction by remember { mutableStateOf(false) }

    val activeBorderColor = when {
        isAlphabetBrowserOpen -> palette.secondary
        isReachabilityActive -> palette.tertiary
        else -> palette.primary
    }

    val circleMod = if (isHomeActive || isAlphabetBrowserOpen || isReachabilityActive) {
        Modifier.neuRaised(
            palette = palette,
            cornerRadius = cornerRadius,
            elevation = if (condensed) 6.dp else 7.dp,
            ecoMode = ecoMode,
            accentBorder = activeBorderColor
        )
    } else {
        Modifier.neuPressed(
            palette = palette,
            cornerRadius = cornerRadius,
            ecoMode = ecoMode,
            accentBorder = palette.secondary.copy(alpha = 0.7f)
        )
    }

    Box(
        modifier = Modifier
            .size(buttonDiameter)
            .then(circleMod)
            .combinedClickable(
                onClick = onTapHome,
                onDoubleClick = onDoubleTapBack,
                onLongClick = onHoldHomeOptions
            )
            .pointerInput(stepThresholdPx, inwardSwipeThresholdPx, upwardSwipeThresholdPx, dockSide) {
                detectDragGestures(
                    onDragStart = {
                        downwardAccumPx = 0f
                        totalDragX = 0f
                        totalDragY = 0f
                        snappedStepsInGesture = 0
                        gestureConsumedAction = false
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalDragX += dragAmount.x
                        totalDragY += dragAmount.y

                        if (!gestureConsumedAction) {
                            val isInwardSwipe = if (dockSide == DockSide.RIGHT) {
                                totalDragX <= -inwardSwipeThresholdPx && abs(totalDragX) > abs(totalDragY) * 1.25f
                            } else {
                                totalDragX >= inwardSwipeThresholdPx && abs(totalDragX) > abs(totalDragY) * 1.25f
                            }

                            if (isInwardSwipe) {
                                gestureConsumedAction = true
                                onSwipeInwardPullShade()
                                return@detectDragGestures
                            }

                            if (totalDragY <= -upwardSwipeThresholdPx && abs(totalDragY) > abs(totalDragX) * 1.25f && snappedStepsInGesture == 0) {
                                gestureConsumedAction = true
                                onSwipeUpToggleReachability()
                                return@detectDragGestures
                            }
                        }

                        // Downward drag steps alphabetically through installed apps (A -> B -> C ...)
                        if (!gestureConsumedAction && dragAmount.y > 0f && abs(totalDragY) >= abs(totalDragX)) {
                            downwardAccumPx += dragAmount.y
                            while (downwardAccumPx >= stepThresholdPx) {
                                downwardAccumPx -= stepThresholdPx
                                snappedStepsInGesture += 1
                                onSwipeDownAlphabetStep()
                            }
                        }
                    },
                    onDragEnd = {
                        if (!gestureConsumedAction &&
                            snappedStepsInGesture == 0 &&
                            totalDragY >= stepThresholdPx * 0.42f &&
                            abs(totalDragY) > abs(totalDragX)
                        ) {
                            onSwipeDownAlphabetStep()
                        }
                        downwardAccumPx = 0f
                        totalDragX = 0f
                        totalDragY = 0f
                        snappedStepsInGesture = 0
                        gestureConsumedAction = false
                    }
                )
            }
            .testTag("home_alphabet_snap_pill"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle tactile system-navigation ring + cardinal gesture ticks (Up = Reach, Inward = Shade, Down = A–Z)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 1.4.dp.toPx()
            val ringInset = 5.5.dp.toPx()
            val radius = (size.minDimension / 2f) - ringInset
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = activeBorderColor.copy(alpha = 0.28f),
                radius = radius,
                center = center,
                style = Stroke(width = strokePx)
            )

            // Top micro-dot (Reachability Up)
            drawCircle(
                color = if (isReachabilityActive) palette.primary else palette.textMuted.copy(alpha = 0.55f),
                radius = 1.8.dp.toPx(),
                center = Offset(center.x, ringInset)
            )

            // Bottom micro-dot (A–Z Snap Down)
            drawCircle(
                color = if (isAlphabetBrowserOpen) palette.secondary else palette.primary.copy(alpha = 0.7f),
                radius = 2.dp.toPx(),
                center = Offset(center.x, size.height - ringInset)
            )

            // Inward micro-dot (Notification Shade Inward Swipe)
            val inwardX = if (dockSide == DockSide.RIGHT) ringInset else size.width - ringInset
            drawCircle(
                color = palette.secondary.copy(alpha = 0.65f),
                radius = 1.8.dp.toPx(),
                center = Offset(inwardX, center.y)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Home,
                contentDescription = "Circular System Home Button (Tap Home, Double-Tap Back, Swipe Down A–Z Apps, Swipe Inward Notification Shade, Hold Recents)",
                tint = activeBorderColor,
                modifier = Modifier.size(if (condensed) 20.dp else 22.dp)
            )
            if (isAlphabetBrowserOpen) {
                Text(
                    text = "$snappedAlphabetLetter▾",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (condensed) 9.sp else 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = palette.secondary
                )
            } else {
                Text(
                    text = if (isReachabilityActive) "REACH" else "A–Z▾",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (condensed) 7.5.sp else 8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.textSecondary
                )
            }
        }
    }
}

/**
 * Dock-Side Anchored Thumb-Zone Popover shown when holding (long-pressing) the circular Home button:
 * Displays Recent Apps, Quick System Navigation Actions (Back, Pull Shade, One-Handed Reachability),
 * and Launcher Settings. Follows the active uniform theme geometry.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomePillHoldOptionsPopover(
    recentApps: List<LaunchableApp>,
    dockSide: DockSide,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    iconPaddingDp: Int = 0,
    isReachabilityActive: Boolean = false,
    onLaunchRecentApp: (LaunchableApp) -> Unit,
    onTriggerBack: () -> Unit,
    onPullNotificationShade: () -> Unit,
    onToggleReachability: () -> Unit,
    onOpenLauncherSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val cardRadius = if (isCircular) 24.dp else 8.dp
    val buttonRadius = if (isCircular) 50.dp else 4.dp
    val tileRadius = if (isCircular) 16.dp else 4.dp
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
                bottom = 28.dp
            ),
        contentAlignment = alignment
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = cardRadius,
                    elevation = 8.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary
                )
                .clickable(enabled = false) {}
                .padding(15.dp)
                .testTag("home_pill_hold_popover"),
            verticalArrangement = Arrangement.spacedBy(11.dp)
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
                        contentDescription = "Recent apps & system actions",
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "RECENT APPS & SYSTEM NAV",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .neuPressed(palette = palette, cornerRadius = buttonRadius, ecoMode = ecoMode)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close Home options",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Quick One-Handed System Navigation Strip (Back · Shade · Reachability)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // 1. Back Action
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .neuRaised(palette = palette, cornerRadius = buttonRadius, elevation = 2.dp, ecoMode = ecoMode)
                        .clickable(onClick = onTriggerBack)
                        .padding(vertical = 8.dp, horizontal = 6.dp)
                        .testTag("home_hold_nav_back_btn"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = " Back",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }

                // 2. Notification Shade
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .neuRaised(palette = palette, cornerRadius = buttonRadius, elevation = 2.dp, ecoMode = ecoMode)
                        .clickable(onClick = onPullNotificationShade)
                        .padding(vertical = 8.dp, horizontal = 6.dp)
                        .testTag("home_hold_nav_shade_btn"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = "Pull notification shade",
                        tint = palette.secondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = " Shade",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }

                // 3. One-Handed Reachability Pull-Down
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (isReachabilityActive) {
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
                        )
                        .clickable(onClick = onToggleReachability)
                        .padding(vertical = 8.dp, horizontal = 6.dp)
                        .testTag("home_hold_nav_reach_btn"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerticalAlignBottom,
                        contentDescription = "Toggle one-handed reachability",
                        tint = palette.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = " Reach",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isReachabilityActive) palette.primary else palette.textPrimary
                    )
                }
            }

            // Recent Apps Icon Grid (respects iconPaddingDp & uniform dockShapeStyle geometry)
            val recentPadDp = iconPaddingDp.dp.coerceIn(0.dp, 12.dp)
            val recentIconSize = (42.dp - recentPadDp * 2f).coerceAtLeast(18.dp)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                recentApps.take(6).forEach { app ->
                    Column(
                        modifier = Modifier
                            .width(74.dp)
                            .neuPressed(palette = palette, cornerRadius = tileRadius, ecoMode = ecoMode)
                            .clickable { onLaunchRecentApp(app) }
                            .padding(vertical = 7.dp, horizontal = 5.dp)
                            .testTag("recent_app_${app.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppIconGraphic(
                            app = app,
                            iconSize = recentIconSize,
                            fallbackTint = palette.primary,
                            palette = palette,
                            cornerRadius = if (isCircular) (recentIconSize / 2f) else (4.dp - recentPadDp).coerceAtLeast(2.dp),
                            isCircular = isCircular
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
                        cornerRadius = buttonRadius,
                        elevation = 3.dp,
                        ecoMode = ecoMode,
                        accentBorder = palette.secondary
                    )
                    .clickable(onClick = onOpenLauncherSettings)
                    .padding(vertical = 10.dp, horizontal = 14.dp)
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
                        modifier = Modifier.size(17.dp)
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
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnkiTopDockSection(
    modifier: Modifier = Modifier,
    condensed: Boolean,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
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

    val isCircularPill = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val containerRadius = if (isCircularPill) 50.dp else 6.dp
    val studioBtnSize = if (condensed) 42.dp else 48.dp
    val studioBtnRadius = if (isCircularPill) (studioBtnSize / 2f) else 4.dp
    val btnSize = if (condensed) 38.dp else 44.dp
    val btnRadius = if (isCircularPill) (btnSize / 2f) else 4.dp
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
            .padding(vertical = if (condensed) 7.dp else 9.dp, horizontal = if (condensed) 5.dp else 7.dp)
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
                            .size(studioBtnSize)
                            .then(
                                if (isSelectedForRearrange || isAnkiStudioOpen) {
                                    Modifier.neuPressed(
                                        palette = palette,
                                        cornerRadius = studioBtnRadius,
                                        ecoMode = ecoMode,
                                        accentBorder = if (isSelectedForRearrange) palette.primary else palette.secondary
                                    )
                                } else {
                                    Modifier.neuRaised(
                                        palette = palette,
                                        cornerRadius = studioBtnRadius,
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
 * - Supports Circular Pill Dock with Circular Buttons (`CIRCULAR_PILL`) vs Rectangular Dock with Square Buttons (`RECTANGULAR_SQUARE`).
 * - App icons default to 0dp full-bleed and respect [iconPaddingDp].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VerticalReversibleDock(
    modifier: Modifier = Modifier,
    condensedThumbDock: Boolean,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    iconPaddingDp: Int = 0,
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

    val isCircularPill = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val dockContainerRadius = if (isCircularPill) 50.dp else 6.dp

    val dockModifier = if (condensedThumbDock) {
        modifier
            .neuRaised(
                palette = palette,
                cornerRadius = dockContainerRadius,
                elevation = 5.dp,
                ecoMode = ecoMode
            )
            .padding(vertical = 7.dp, horizontal = 5.dp)
            .testTag("vertical_home_dock")
    } else {
        modifier
            .neuRaised(
                palette = palette,
                cornerRadius = dockContainerRadius,
                elevation = 6.dp,
                ecoMode = ecoMode
            )
            .padding(vertical = 9.dp, horizontal = 7.dp)
            .testTag("vertical_home_dock")
    }

    val appButtonSize = if (condensedThumbDock) 38.dp else 44.dp
    val appCornerRadius = if (isCircularPill) (appButtonSize / 2f) else 4.dp
    val padDp = iconPaddingDp.dp.coerceIn(0.dp, ((appButtonSize - 14.dp) / 2f).coerceAtLeast(0.dp))
    val appIconSize = (appButtonSize - padDp * 2f).coerceAtLeast(14.dp)
    val appIconCorner = (appCornerRadius - padDp).coerceAtLeast(2.dp)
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
                    dockShapeStyle = dockShapeStyle,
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
                        palette = palette,
                        cornerRadius = appIconCorner,
                        isCircular = isCircularPill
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
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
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

    val isCircularPill = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val buttonSize = if (condensed) 42.dp else 48.dp
    val cornerRadius = if (isCircularPill) (buttonSize / 2f) else 4.dp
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

            if (isCircularPill) {
                drawArc(
                    color = palette.borderSubtle.copy(alpha = 0.7f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(w - strokePx, h - strokePx),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
                if (animatedProgress > 0.001f) {
                    drawArc(
                        color = if (state.isRunning) dynamicBorderColor else dynamicBorderColor.copy(alpha = 0.8f),
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(w - strokePx, h - strokePx),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            } else {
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
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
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
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val cardRadius = if (isCircular) 24.dp else 8.dp
    val buttonRadius = if (isCircular) 50.dp else 4.dp

    val accentColor = when (state.phase) {
        PomodoroPhase.FOCUS, PomodoroPhase.DEEP_WORK -> palette.secondary
        PomodoroPhase.SHORT_BREAK, PomodoroPhase.LONG_BREAK -> palette.primary
    }

    val popoverAlignment = if (dockSide == DockSide.LEFT) Alignment.BottomStart else Alignment.BottomEnd

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(
                start = if (dockSide == DockSide.LEFT) 74.dp else 16.dp,
                end = if (dockSide == DockSide.RIGHT) 74.dp else 16.dp,
                top = 36.dp,
                bottom = 28.dp
            ),
        contentAlignment = popoverAlignment
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = cardRadius,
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
                        .size(32.dp)
                        .neuPressed(palette = palette, cornerRadius = buttonRadius, ecoMode = ecoMode)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close Pomodoro panel",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(132.dp)
                    .neuPressed(
                        palette = palette,
                        cornerRadius = if (isCircular) 66.dp else 12.dp,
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
                            cornerRadius = buttonRadius,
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
                        .neuRaised(palette = palette, cornerRadius = buttonRadius, elevation = 3.dp, ecoMode = ecoMode)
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
                        .neuPressed(palette = palette, cornerRadius = buttonRadius, ecoMode = ecoMode)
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

/**
 * Status Bar (Top Strip):
 * - Debossed Clock: Rendered directly into the Canvas using the primary font (`R.font.space_grotesk`)
 *   and muted tones (`palette.textMuted`, inner top-left dark shadow, bottom-right highlight bevel)
 *   to create a carved, indented look.
 * - Battery Indicator: Passively tracked via system BroadcastReceivers (`ACTION_BATTERY_CHANGED`,
 *   `ACTION_POWER_CONNECTED`, `ACTION_POWER_DISCONNECTED`) for zero-drain status updates.
 */
@Composable
private fun TopDebossedStatusBarStrip(
    clockEpochMillis: Long,
    batteryTelemetry: BatteryTelemetry,
    isExtraDimActive: Boolean,
    dockShapeStyle: DockShapeStyle,
    onPullNotificationShade: () -> Unit,
    onToggleExtraDimNightMode: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val stripRadius = if (isCircular) 50.dp else 6.dp
    val wellRadius = if (isCircular) 50.dp else 4.dp

    val primaryTypeface = remember(context) {
        try {
            ResourcesCompat.getFont(context, R.font.space_grotesk) ?: android.graphics.Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
            android.graphics.Typeface.DEFAULT_BOLD
        }
    }

    val formattedTime = remember(clockEpochMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(clockEpochMillis))
    }
    val formattedDate = remember(clockEpochMillis) {
        SimpleDateFormat("EEE · MMM d", Locale.getDefault()).format(Date(clockEpochMillis)).uppercase(Locale.getDefault())
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .neuPressed(
                palette = palette,
                cornerRadius = stripRadius,
                ecoMode = ecoMode,
                accentBorder = palette.borderSubtle.copy(alpha = 0.4f)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("top_status_bar_strip"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Debossed Clock rendered directly into the Canvas using primary font and muted tones
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
                .clickable(onClick = onPullNotificationShade)
                .testTag("debossed_clock_canvas")
        ) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            val cornerPx = if (isCircular) canvasHeight / 2f else 4.dp.toPx()

            // Indented debossed recess well
            drawRoundRect(
                color = palette.surfaceRecessed,
                topLeft = Offset.Zero,
                size = Size(canvasWidth, canvasHeight),
                cornerRadius = CornerRadius(cornerPx, cornerPx)
            )

            val clockTextSizePx = 15.5.sp.toPx()
            val dateTextSizePx = 9.5.sp.toPx()
            val timePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                typeface = primaryTypeface
                textSize = clockTextSizePx
                isFakeBoldText = true
            }
            val datePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                typeface = primaryTypeface
                textSize = dateTextSizePx
                letterSpacing = 0.08f
            }

            val startX = 8.dp.toPx()
            val centerY = canvasHeight / 2f
            val timeMetrics = timePaint.fontMetrics
            val timeBaselineY = centerY - (timeMetrics.ascent + timeMetrics.descent) / 2f
            val timeWidth = timePaint.measureText(formattedTime)

            val dateX = startX + timeWidth + 10.dp.toPx()
            val dateMetrics = datePaint.fontMetrics
            val dateBaselineY = centerY - (dateMetrics.ascent + dateMetrics.descent) / 2f

            val shadowOffsetPx = 1.1.dp.toPx()
            val highlightOffsetPx = 0.9.dp.toPx()

            drawContext.canvas.nativeCanvas.apply {
                // Top-left recessed dark inner shadow for debossed carving
                timePaint.color = palette.darkShadow.copy(alpha = 0.92f).toArgb()
                drawText(formattedTime, startX - shadowOffsetPx, timeBaselineY - shadowOffsetPx, timePaint)

                // Bottom-right soft bevel highlight for indented depth
                timePaint.color = palette.lightShadow.copy(alpha = 0.55f).toArgb()
                drawText(formattedTime, startX + highlightOffsetPx, timeBaselineY + highlightOffsetPx, timePaint)

                // Muted primary tone fill
                timePaint.color = palette.textMuted.toArgb()
                drawText(formattedTime, startX, timeBaselineY, timePaint)

                // Debossed date stamp in muted tone
                if (dateX + datePaint.measureText(formattedDate) < canvasWidth - 4.dp.toPx()) {
                    datePaint.color = palette.darkShadow.copy(alpha = 0.85f).toArgb()
                    drawText(formattedDate, dateX - shadowOffsetPx * 0.7f, dateBaselineY - shadowOffsetPx * 0.7f, datePaint)

                    datePaint.color = palette.textMuted.copy(alpha = 0.82f).toArgb()
                    drawText(formattedDate, dateX, dateBaselineY, datePaint)
                }
            }
        }

        // 2. Quick Extra Dim Night/Reading Indicator Pill + Passive BroadcastReceiver Battery Indicator
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .height(24.dp)
                    .then(
                        if (isExtraDimActive) {
                            Modifier.neuPressed(
                                palette = palette,
                                cornerRadius = wellRadius,
                                ecoMode = ecoMode,
                                accentBorder = palette.primary
                            )
                        } else {
                            Modifier.neuRaised(
                                palette = palette,
                                cornerRadius = wellRadius,
                                elevation = 1.5.dp,
                                ecoMode = ecoMode
                            )
                        }
                    )
                    .clickable(onClick = onToggleExtraDimNightMode)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
                    .testTag("top_strip_extra_dim_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bedtime,
                        contentDescription = "Toggle Extra Dim Night Reading Mode",
                        tint = if (isExtraDimActive) palette.primary else palette.textMuted,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = if (isExtraDimActive) "DIM ON" else "DIM",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        color = if (isExtraDimActive) palette.primary else palette.textMuted
                    )
                }
            }

            // Passive Battery Indicator (Zero-Drain BroadcastReceiver Tracking)
            Row(
                modifier = Modifier
                    .height(24.dp)
                    .neuPressed(
                        palette = palette,
                        cornerRadius = wellRadius,
                        ecoMode = ecoMode,
                        accentBorder = if (batteryTelemetry.charging) palette.primary.copy(alpha = 0.6f) else null
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("passive_battery_indicator"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Custom debossed Canvas battery cell gauge
                Canvas(
                    modifier = Modifier.size(width = 18.dp, height = 10.dp)
                ) {
                    val bodyW = size.width - 2.5.dp.toPx()
                    val bodyH = size.height
                    val capW = 2.dp.toPx()
                    val capH = bodyH * 0.48f
                    val strokeW = 1.1.dp.toPx()

                    drawRoundRect(
                        color = palette.textMuted.copy(alpha = 0.78f),
                        topLeft = Offset.Zero,
                        size = Size(bodyW, bodyH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        style = Stroke(width = strokeW)
                    )
                    drawRoundRect(
                        color = palette.textMuted.copy(alpha = 0.78f),
                        topLeft = Offset(bodyW + 0.5.dp.toPx(), (bodyH - capH) / 2f),
                        size = Size(capW, capH),
                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                    )

                    val inset = 2.dp.toPx()
                    val fillFraction = (batteryTelemetry.percentage.coerceIn(0, 100) / 100f)
                    val fillW = ((bodyW - inset * 2f) * fillFraction).coerceAtLeast(1.dp.toPx())
                    val fillColor = if (batteryTelemetry.charging) palette.primary else palette.textMuted
                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(inset, inset),
                        size = Size(fillW, (bodyH - inset * 2f).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                    )
                }

                Text(
                    text = if (batteryTelemetry.charging) {
                        "⚡${batteryTelemetry.percentage}%"
                    } else {
                        "${batteryTelemetry.percentage}%"
                    },
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = if (batteryTelemetry.charging) palette.primary else palette.textMuted
                )
            }
        }
    }
}

/**
 * Bottom Navigation Buttons Bar:
 * Thumb-zone bottom navigation buttons (Back, Home, Apps A-Z, Anki Studio, Recents)
 * retaining the monochrome neuromorphic theme and uniform shape geometry.
 */
@Composable
private fun BottomNavigationButtonsBar(
    isHomeActive: Boolean,
    isAlphabetBrowserOpen: Boolean,
    isAnkiStudioOpen: Boolean,
    dueCardsCount: Int,
    dockShapeStyle: DockShapeStyle,
    onBackClick: () -> Unit,
    onHomeClick: () -> Unit,
    onAppsClick: () -> Unit,
    onAnkiClick: () -> Unit,
    onRecentsClick: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val barRadius = if (isCircular) 50.dp else 6.dp
    val btnRadius = if (isCircular) 50.dp else 4.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .neuRaised(
                palette = palette,
                cornerRadius = barRadius,
                elevation = 3.dp,
                ecoMode = ecoMode,
                accentBorder = palette.borderSubtle.copy(alpha = 0.55f)
            )
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .testTag("bottom_navigation_buttons_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Back Button
        BottomNavActionItem(
            modifier = Modifier.weight(1f),
            label = "BACK",
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            isSelected = false,
            cornerRadius = btnRadius,
            palette = palette,
            ecoMode = ecoMode,
            testTag = "bottom_nav_back_button",
            onClick = onBackClick
        )

        // 2. Home Button
        BottomNavActionItem(
            modifier = Modifier.weight(1f),
            label = "HOME",
            icon = Icons.Outlined.Home,
            isSelected = isHomeActive,
            cornerRadius = btnRadius,
            palette = palette,
            ecoMode = ecoMode,
            testTag = "bottom_nav_home_button",
            onClick = onHomeClick
        )

        // 3. Apps (A-Z Drawer) Button
        BottomNavActionItem(
            modifier = Modifier.weight(1f),
            label = "APPS",
            icon = Icons.Outlined.GridView,
            isSelected = isAlphabetBrowserOpen,
            cornerRadius = btnRadius,
            palette = palette,
            ecoMode = ecoMode,
            testTag = "bottom_nav_apps_button",
            onClick = onAppsClick
        )

        // 4. Anki Studio Button
        BottomNavActionItem(
            modifier = Modifier.weight(1f),
            label = if (dueCardsCount > 0) "ANKI·$dueCardsCount" else "ANKI",
            icon = Icons.Outlined.Style,
            isSelected = isAnkiStudioOpen,
            cornerRadius = btnRadius,
            palette = palette,
            ecoMode = ecoMode,
            testTag = "bottom_nav_anki_button",
            onClick = onAnkiClick
        )

        // 5. Recents Button
        BottomNavActionItem(
            modifier = Modifier.weight(1f),
            label = "RECENT",
            icon = Icons.Outlined.History,
            isSelected = false,
            cornerRadius = btnRadius,
            palette = palette,
            ecoMode = ecoMode,
            testTag = "bottom_nav_recents_button",
            onClick = onRecentsClick
        )
    }
}

@Composable
private fun BottomNavActionItem(
    modifier: Modifier,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    cornerRadius: androidx.compose.ui.unit.Dp,
    palette: NeuPalette,
    ecoMode: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val itemMod = if (isSelected) {
        Modifier.neuPressed(
            palette = palette,
            cornerRadius = cornerRadius,
            ecoMode = ecoMode,
            accentBorder = palette.primary
        )
    } else {
        Modifier.neuRaised(
            palette = palette,
            cornerRadius = cornerRadius,
            elevation = 2.dp,
            ecoMode = ecoMode
        )
    }

    Row(
        modifier = modifier
            .height(34.dp)
            .then(itemMod)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isSelected) palette.primary else palette.textSecondary,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = 8.5.sp,
            color = if (isSelected) palette.primary else palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 3.dp)
        )
    }
}
