package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DockSide
import com.example.data.LaunchableApp
import com.example.data.WheelAction
import com.example.data.WheelGestureSlot
import com.example.data.WheelPersona
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.NeuPalette
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Deterministic, non-conflicting gesture state machine phases for [KnurledSideWheel].
 * Once a gesture transitions out of [DOWN_PENDING] into [VERTICAL_SCROLL], [HORIZONTAL_SWIPE_INWARD],
 * [LONG_PRESS_ARMED], or [CLUTCH_HOLD_DRAG], tap and double-tap resolution are strictly locked out.
 */
private enum class KnurledWheelGesturePhase {
    IDLE,
    DOWN_PENDING,
    VERTICAL_SCROLL,
    HORIZONTAL_SWIPE_INWARD,
    LONG_PRESS_ARMED,
    CLUTCH_HOLD_DRAG
}

/**
 * Neumorphic Side-Edge Knurled Wheel with Dual-Persona (Home Persona vs. Anki Studio Persona)
 * and Per-Gesture Customizable Action Routing (including [WheelAction.NONE]):
 * - Recessed neumorphic cutout housing (`inset` dark/light soft shadows matching the current theme).
 * - Vertical cylindrical thumbwheel with horizontal gear-like knurled ridges ("teeth") rendered with
 *   `sin(θ)` 3D perspective compression so teeth are widest at the equator and compress toward the
 *   top and bottom housing edges.
 * - Stationary center index notch/tick next to the wheel's equator that pulses whenever a ridge crosses
 *   the equator and triggers an active step action.
 * - Full non-conflicting 6-gesture state machine:
 *   1. Vertical Drag / Flick (`VERTICAL_SCROLL`): 60fps scroll with momentum inertia.
 *   2. Hold + Vertical Drag (`CLUTCH_HOLD_DRAG`): Clutch mode rotary stepping (e.g., A–Z jump on Home, Decks/Subdecks in Anki).
 *   3. Single Tap (`SINGLE_TAP`): Launches centered app on Home or flips flashcard in Anki (or custom action / None).
 *   4. Double Tap (`DOUBLE_TAP`): Universal Back or custom action / None.
 *   5. Long Press 400ms+ (`LONG_PRESS`): Return to Home or custom action / None.
 *   6. Horizontal Swipe Inward (`INWARD_SWIPE`): Open quick radial menu or custom action / None.
 */
@Composable
fun KnurledSideWheel(
    condensed: Boolean,
    dockSide: DockSide,
    isHomeActive: Boolean,
    isAnkiStudioOpen: Boolean,
    isAlphabetBrowserOpen: Boolean,
    highlightedApp: LaunchableApp?,
    snappedAlphabetLetter: Char,
    selectedAnkiDeck: String,
    ankiCardCursorBadge: String,
    activePersonaActionMap: Map<WheelGestureSlot, WheelAction>,
    onExecuteWheelGesture: (WheelGestureSlot, Int) -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val currentActionMap by rememberUpdatedState(activePersonaActionMap)
    val currentOnExecuteGesture by rememberUpdatedState(onExecuteWheelGesture)

    val housingWidth = if (condensed) 54.dp else 62.dp
    val housingHeight = if (condensed) 118.dp else 134.dp
    val housingCornerRadius = if (condensed) 20.dp else 24.dp

    val ridgeStepPx = with(density) { 15.dp.toPx() }
    val clutchStepPx = with(density) { 14.dp.toPx() }
    val inwardSwipeThresholdPx = with(density) { 24.dp.toPx() }
    val touchSlopPx = viewConfig.touchSlop.coerceAtLeast(with(density) { 6.dp.toPx() })

    // Continuous angular rotation of the 3D cylinder in radians
    var wheelAngleRad by remember { mutableFloatStateOf(0f) }
    var activeGesturePhase by remember { mutableStateOf(KnurledWheelGesturePhase.IDLE) }

    // Subtle visual pulse when a knurled ridge crosses the center equator index notch
    val equatorPulseAnim = remember { Animatable(0f) }
    var inertiaJob by remember { mutableStateOf<Job?>(null) }
    var pendingSingleTapJob by remember { mutableStateOf<Job?>(null) }
    var lastCleanTapTimestampMs by remember { mutableStateOf(0L) }

    val triggerEquatorRidgePulse: () -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!ecoMode) {
            scope.launch {
                equatorPulseAnim.snapTo(1f)
                equatorPulseAnim.animateTo(0f, animationSpec = tween(durationMillis = 190))
            }
        }
    }

    val isClutchMode = activeGesturePhase == KnurledWheelGesturePhase.CLUTCH_HOLD_DRAG ||
        activeGesturePhase == KnurledWheelGesturePhase.LONG_PRESS_ARMED

    val personaPrimaryAccent = if (isAnkiStudioOpen) palette.secondary else palette.primary
    val personaClutchAccent = if (isAnkiStudioOpen) palette.tertiary else palette.secondary

    val housingBorderColor = when {
        isClutchMode -> personaClutchAccent
        isAnkiStudioOpen -> palette.secondary
        isAlphabetBrowserOpen -> palette.primary
        isHomeActive -> palette.primary.copy(alpha = 0.45f)
        else -> palette.borderSubtle
    }

    Box(
        modifier = Modifier
            .size(width = housingWidth, height = housingHeight)
            .neuPressed(
                palette = palette,
                cornerRadius = housingCornerRadius,
                ecoMode = ecoMode,
                accentBorder = housingBorderColor
            )
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .pointerInput(dockSide, ridgeStepPx, clutchStepPx, inwardSwipeThresholdPx, touchSlopPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    inertiaJob?.cancel()

                    var phase = KnurledWheelGesturePhase.DOWN_PENDING
                    activeGesturePhase = phase

                    var totalDx = 0f
                    var totalDy = 0f
                    var scrollStepAccumPx = 0f
                    var clutchStepAccumPx = 0f
                    var postHoldMovementPx = 0f
                    var inwardSwipeFired = false

                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    // 400ms Long-Press / Clutch Mode arming timer (armed if either LONG_PRESS or CLUTCH_HOLD_DRAG is enabled)
                    val longPressTimerJob = scope.launch {
                        delay(400L)
                        val longPressAction = currentActionMap[WheelGestureSlot.LONG_PRESS] ?: WheelAction.NONE
                        val clutchAction = currentActionMap[WheelGestureSlot.CLUTCH_HOLD_DRAG] ?: WheelAction.NONE
                        if (phase == KnurledWheelGesturePhase.DOWN_PENDING &&
                            (longPressAction != WheelAction.NONE || clutchAction != WheelAction.NONE)
                        ) {
                            phase = KnurledWheelGesturePhase.LONG_PRESS_ARMED
                            activeGesturePhase = phase
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }

                    var pointerUp = false
                    while (!pointerUp) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change == null || !change.pressed) {
                            pointerUp = true
                            break
                        }

                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y
                        velocityTracker.addPosition(change.uptimeMillis, change.position)

                        when (phase) {
                            KnurledWheelGesturePhase.DOWN_PENDING -> {
                                val absDx = abs(totalDx)
                                val absDy = abs(totalDy)
                                val inwardDx = if (dockSide == DockSide.RIGHT) -totalDx else totalDx

                                // 1. Check for Horizontal Swipe Inward (strictly locks out vertical scroll & taps)
                                if (inwardDx > touchSlopPx * 1.15f && absDx > absDy * 1.3f) {
                                    longPressTimerJob.cancel()
                                    pendingSingleTapJob?.cancel()
                                    phase = KnurledWheelGesturePhase.HORIZONTAL_SWIPE_INWARD
                                    activeGesturePhase = phase
                                    change.consume()
                                    val inwardAction = currentActionMap[WheelGestureSlot.INWARD_SWIPE] ?: WheelAction.NONE
                                    if (inwardDx >= inwardSwipeThresholdPx && !inwardSwipeFired && inwardAction != WheelAction.NONE) {
                                        inwardSwipeFired = true
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        currentOnExecuteGesture(WheelGestureSlot.INWARD_SWIPE, 1)
                                    }
                                }
                                // 2. Check for Y-Axis Vertical Scroll (strictly locks out taps & horizontal swipe)
                                else if (absDy > touchSlopPx && absDy > absDx * 1.15f) {
                                    longPressTimerJob.cancel()
                                    pendingSingleTapJob?.cancel()
                                    phase = KnurledWheelGesturePhase.VERTICAL_SCROLL
                                    activeGesturePhase = phase
                                    change.consume()

                                    scrollStepAccumPx += totalDy
                                    wheelAngleRad += (totalDy / ridgeStepPx) * (PI.toFloat() / 8.5f)
                                    val scrollAction = currentActionMap[WheelGestureSlot.VERTICAL_SCROLL] ?: WheelAction.NONE
                                    while (abs(scrollStepAccumPx) >= ridgeStepPx) {
                                        val stepSign = if (scrollStepAccumPx > 0f) 1 else -1
                                        scrollStepAccumPx -= stepSign * ridgeStepPx
                                        if (scrollAction != WheelAction.NONE) {
                                            currentOnExecuteGesture(WheelGestureSlot.VERTICAL_SCROLL, stepSign)
                                            triggerEquatorRidgePulse()
                                        }
                                    }
                                }
                            }

                            KnurledWheelGesturePhase.VERTICAL_SCROLL -> {
                                change.consume()
                                scrollStepAccumPx += delta.y
                                wheelAngleRad += (delta.y / ridgeStepPx) * (PI.toFloat() / 8.5f)
                                val scrollAction = currentActionMap[WheelGestureSlot.VERTICAL_SCROLL] ?: WheelAction.NONE
                                while (abs(scrollStepAccumPx) >= ridgeStepPx) {
                                    val stepSign = if (scrollStepAccumPx > 0f) 1 else -1
                                    scrollStepAccumPx -= stepSign * ridgeStepPx
                                    if (scrollAction != WheelAction.NONE) {
                                        currentOnExecuteGesture(WheelGestureSlot.VERTICAL_SCROLL, stepSign)
                                        triggerEquatorRidgePulse()
                                    }
                                }
                            }

                            KnurledWheelGesturePhase.HORIZONTAL_SWIPE_INWARD -> {
                                change.consume()
                                val inwardDx = if (dockSide == DockSide.RIGHT) -totalDx else totalDx
                                val inwardAction = currentActionMap[WheelGestureSlot.INWARD_SWIPE] ?: WheelAction.NONE
                                if (inwardDx >= inwardSwipeThresholdPx && !inwardSwipeFired && inwardAction != WheelAction.NONE) {
                                    inwardSwipeFired = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnExecuteGesture(WheelGestureSlot.INWARD_SWIPE, 1)
                                }
                            }

                            KnurledWheelGesturePhase.LONG_PRESS_ARMED -> {
                                change.consume()
                                postHoldMovementPx += abs(delta.y)
                                val clutchAction = currentActionMap[WheelGestureSlot.CLUTCH_HOLD_DRAG] ?: WheelAction.NONE
                                // If the user drags vertically after the 400ms hold, engage Clutch Mode if enabled
                                if (postHoldMovementPx >= touchSlopPx * 0.85f && clutchAction != WheelAction.NONE) {
                                    phase = KnurledWheelGesturePhase.CLUTCH_HOLD_DRAG
                                    activeGesturePhase = phase
                                    clutchStepAccumPx = delta.y
                                }
                            }

                            KnurledWheelGesturePhase.CLUTCH_HOLD_DRAG -> {
                                change.consume()
                                clutchStepAccumPx += delta.y
                                wheelAngleRad += (delta.y / clutchStepPx) * (PI.toFloat() / 7f)
                                val clutchAction = currentActionMap[WheelGestureSlot.CLUTCH_HOLD_DRAG] ?: WheelAction.NONE
                                while (abs(clutchStepAccumPx) >= clutchStepPx) {
                                    val stepSign = if (clutchStepAccumPx > 0f) 1 else -1
                                    clutchStepAccumPx -= stepSign * clutchStepPx
                                    if (clutchAction != WheelAction.NONE) {
                                        currentOnExecuteGesture(WheelGestureSlot.CLUTCH_HOLD_DRAG, stepSign)
                                        triggerEquatorRidgePulse()
                                    }
                                }
                            }

                            KnurledWheelGesturePhase.IDLE -> Unit
                        }
                    }

                    longPressTimerJob.cancel()

                    // Handle pointer release based on the locked gesture phase
                    when (phase) {
                        KnurledWheelGesturePhase.DOWN_PENDING -> {
                            val singleTapAction = currentActionMap[WheelGestureSlot.SINGLE_TAP] ?: WheelAction.NONE
                            val doubleTapAction = currentActionMap[WheelGestureSlot.DOUBLE_TAP] ?: WheelAction.NONE
                            val nowMs = System.currentTimeMillis()

                            if (doubleTapAction != WheelAction.NONE && nowMs - lastCleanTapTimestampMs <= 250L) {
                                // Double Tap -> Execute mapped Double Tap action
                                pendingSingleTapJob?.cancel()
                                lastCleanTapTimestampMs = 0L
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnExecuteGesture(WheelGestureSlot.DOUBLE_TAP, 1)
                            } else if (doubleTapAction == WheelAction.NONE) {
                                // Double tap is disabled (NONE), so fire Single Tap immediately if enabled
                                lastCleanTapTimestampMs = 0L
                                if (singleTapAction != WheelAction.NONE) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnExecuteGesture(WheelGestureSlot.SINGLE_TAP, 1)
                                }
                            } else {
                                lastCleanTapTimestampMs = nowMs
                                pendingSingleTapJob?.cancel()
                                if (singleTapAction != WheelAction.NONE) {
                                    pendingSingleTapJob = scope.launch {
                                        delay(240L)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentOnExecuteGesture(WheelGestureSlot.SINGLE_TAP, 1)
                                    }
                                }
                            }
                        }

                        KnurledWheelGesturePhase.LONG_PRESS_ARMED -> {
                            // Released after 400ms hold without dragging -> Execute Long Press action if not NONE
                            val longPressAction = currentActionMap[WheelGestureSlot.LONG_PRESS] ?: WheelAction.NONE
                            if (longPressAction != WheelAction.NONE) {
                                currentOnExecuteGesture(WheelGestureSlot.LONG_PRESS, 1)
                            }
                        }

                        KnurledWheelGesturePhase.VERTICAL_SCROLL -> {
                            // Fling momentum inertia along Y-axis
                            val scrollAction = currentActionMap[WheelGestureSlot.VERTICAL_SCROLL] ?: WheelAction.NONE
                            val velocityY = velocityTracker.calculateVelocity().y
                            if (abs(velocityY) > 170f && scrollAction != WheelAction.NONE) {
                                inertiaJob = scope.launch {
                                    var lastVal = 0f
                                    var inertiaAccumPx = 0f
                                    val decayAnim = Animatable(0f)
                                    decayAnim.animateDecay(
                                        initialVelocity = velocityY * 0.72f,
                                        animationSpec = exponentialDecay(frictionMultiplier = 1.65f)
                                    ) {
                                        val deltaPx = value - lastVal
                                        lastVal = value
                                        inertiaAccumPx += deltaPx
                                        wheelAngleRad += (deltaPx / ridgeStepPx) * (PI.toFloat() / 8.5f)
                                        val activeScrollAction =
                                            currentActionMap[WheelGestureSlot.VERTICAL_SCROLL] ?: WheelAction.NONE
                                        while (abs(inertiaAccumPx) >= ridgeStepPx) {
                                            val stepSign = if (inertiaAccumPx > 0f) 1 else -1
                                            inertiaAccumPx -= stepSign * ridgeStepPx
                                            if (activeScrollAction != WheelAction.NONE) {
                                                currentOnExecuteGesture(WheelGestureSlot.VERTICAL_SCROLL, stepSign)
                                                triggerEquatorRidgePulse()
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        KnurledWheelGesturePhase.HORIZONTAL_SWIPE_INWARD,
                        KnurledWheelGesturePhase.CLUTCH_HOLD_DRAG,
                        KnurledWheelGesturePhase.IDLE -> Unit
                    }

                    activeGesturePhase = KnurledWheelGesturePhase.IDLE
                }
            }
            .testTag("knurled_side_wheel"),
        contentAlignment = Alignment.Center
    ) {
        val pulseValue = equatorPulseAnim.value
        val activeAccent = if (isClutchMode) personaClutchAccent else personaPrimaryAccent

        // 3D Cylindrical Knurled Thumbwheel + Stationary Center Index Notch Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val centerY = h / 2f
            val cylinderRadiusY = (h * 0.46f).coerceAtLeast(24f)

            // Reserve space on the inward side for the stationary equator index notch
            val notchOnLeft = dockSide == DockSide.RIGHT
            val wheelLeft = if (notchOnLeft) 10.dp.toPx() else 2.dp.toPx()
            val wheelRight = if (notchOnLeft) w - 2.dp.toPx() else w - 10.dp.toPx()
            val wheelWidth = (wheelRight - wheelLeft).coerceAtLeast(16f)
            val wheelCorner = 10.dp.toPx()

            // 1. Recessed Cylindrical Barrel Substrate
            drawRoundRect(
                color = palette.darkShadow.copy(alpha = 0.42f),
                topLeft = Offset(wheelLeft, centerY - cylinderRadiusY),
                size = Size(wheelWidth, cylinderRadiusY * 2f),
                cornerRadius = CornerRadius(wheelCorner, wheelCorner)
            )

            // 2. Knurled Horizontal Ridges ("Teeth") with sin(θ) 3D Perspective Compression
            val pitchRad = (PI / 8.5).toFloat()
            val normalizedPhase = ((wheelAngleRad % pitchRad) + pitchRad) % pitchRad
            val halfPi = (PI / 2.0).toFloat()

            var k = -10
            while (k <= 10) {
                val theta = k * pitchRad + normalizedPhase - pitchRad * 0.5f
                if (theta > -halfPi + 0.08f && theta < halfPi - 0.08f) {
                    // sin(θ) vertical projection: wide at equator (θ=0), compressed at top/bottom edges
                    val sinTheta = sin(theta)
                    // cos(θ) perspective depth: 1.0 at equator, 0.0 at top/bottom poles
                    val cosTheta = cos(theta).coerceIn(0f, 1f)

                    val ridgeY = centerY + cylinderRadiusY * sinTheta
                    val isNearEquator = abs(sinTheta) < 0.16f

                    // Perspective-scaled ridge width and thickness
                    val horizontalInset = (1f - cosTheta) * (wheelWidth * 0.18f)
                    val ridgeXStart = wheelLeft + 2.5.dp.toPx() + horizontalInset
                    val ridgeXEnd = wheelRight - 2.5.dp.toPx() - horizontalInset
                    val ridgeThickness = (1.3.dp.toPx() + 2.6.dp.toPx() * cosTheta) *
                        (if (isNearEquator) 1f + 0.25f * pulseValue else 1f)

                    // Top specular highlight bevel of the knurled tooth
                    val topBevelColor = if (isNearEquator) {
                        activeAccent.copy(alpha = (0.75f + 0.25f * pulseValue).coerceIn(0f, 1f))
                    } else {
                        palette.lightShadow.copy(alpha = (0.28f + 0.62f * cosTheta).coerceIn(0.1f, 0.9f))
                    }
                    drawLine(
                        color = topBevelColor,
                        start = Offset(ridgeXStart, ridgeY - ridgeThickness * 0.32f),
                        end = Offset(ridgeXEnd, ridgeY - ridgeThickness * 0.32f),
                        strokeWidth = ridgeThickness * 0.62f,
                        cap = StrokeCap.Round
                    )

                    // Bottom recessed shadow bevel of the knurled tooth
                    drawLine(
                        color = palette.darkShadow.copy(alpha = (0.35f + 0.58f * cosTheta).coerceIn(0.15f, 0.95f)),
                        start = Offset(ridgeXStart, ridgeY + ridgeThickness * 0.38f),
                        end = Offset(ridgeXEnd, ridgeY + ridgeThickness * 0.38f),
                        strokeWidth = ridgeThickness * 0.55f,
                        cap = StrokeCap.Round
                    )
                }
                k++
            }

            // 3. Top & Bottom 3D Cylindrical Curvature Shadow Vignettes inside the Recessed Cutout
            val topShadowBrush = Brush.verticalGradient(
                colors = listOf(
                    palette.darkShadow.copy(alpha = 0.65f),
                    Color.Transparent
                ),
                startY = centerY - cylinderRadiusY,
                endY = centerY - cylinderRadiusY * 0.35f
            )
            drawRoundRect(
                brush = topShadowBrush,
                topLeft = Offset(wheelLeft, centerY - cylinderRadiusY),
                size = Size(wheelWidth, cylinderRadiusY * 0.65f),
                cornerRadius = CornerRadius(wheelCorner, wheelCorner)
            )

            val bottomShadowBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    palette.darkShadow.copy(alpha = 0.65f)
                ),
                startY = centerY + cylinderRadiusY * 0.35f,
                endY = centerY + cylinderRadiusY
            )
            drawRoundRect(
                brush = bottomShadowBrush,
                topLeft = Offset(wheelLeft, centerY + cylinderRadiusY * 0.35f),
                size = Size(wheelWidth, cylinderRadiusY * 0.65f),
                cornerRadius = CornerRadius(wheelCorner, wheelCorner)
            )

            // 4. Stationary Center Index Notch / Tick anchored next to the Wheel's Equator
            val notchTipX = if (notchOnLeft) wheelLeft - 1.5.dp.toPx() else wheelRight + 1.5.dp.toPx()
            val notchBaseX = if (notchOnLeft) 1.dp.toPx() else w - 1.dp.toPx()
            val notchHalfHeight = (4.2.dp.toPx() + 1.8.dp.toPx() * pulseValue)

            val notchPath = Path().apply {
                moveTo(notchBaseX, centerY - notchHalfHeight)
                lineTo(notchTipX, centerY)
                lineTo(notchBaseX, centerY + notchHalfHeight)
                close()
            }
            drawPath(
                path = notchPath,
                color = activeAccent
            )

            // Subtle Equator Reference Line across the center index
            drawLine(
                color = activeAccent.copy(alpha = 0.38f + 0.45f * pulseValue),
                start = Offset(wheelLeft + 2.dp.toPx(), centerY),
                end = Offset(wheelRight - 2.dp.toPx(), centerY),
                strokeWidth = (1.2.dp.toPx() + 1.1.dp.toPx() * pulseValue),
                cap = StrokeCap.Round
            )
        }

        // Compact Equator Readout Pill (Context-aware for Anki Studio Persona vs. Home Persona)
        val badgeText = when {
            isAnkiStudioOpen && isClutchMode -> {
                val deckShort = selectedAnkiDeck.substringAfterLast("::").trim().take(3).uppercase()
                "${deckShort.ifEmpty { "DK" }}⚡"
            }
            isAnkiStudioOpen -> ankiCardCursorBadge.ifBlank { "ANKI" }
            isClutchMode -> "$snappedAlphabetLetter⚡"
            isAlphabetBrowserOpen -> snappedAlphabetLetter.toString()
            highlightedApp != null -> highlightedApp.label.trim().take(2).uppercase()
            else -> "●"
        }

        Box(
            modifier = Modifier
                .align(if (isClutchMode) Alignment.TopCenter else Alignment.BottomCenter)
                .padding(vertical = 2.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    if (isClutchMode) personaClutchAccent else palette.surface.copy(alpha = 0.88f)
                )
                .border(
                    width = 0.8.dp,
                    color = activeAccent.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(6.dp)
                )
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = if (isClutchMode) palette.background else activeAccent
            )
        }
    }
}

/**
 * Quick Radial / Drawer Menu opened by a **Horizontal Swipe Inward** (or mapped action) from the [KnurledSideWheel].
 * Displays context-aware actions and the active persona's live gesture mapping summary.
 */
@Composable
fun WheelInwardRadialMenuOverlay(
    dockSide: DockSide,
    isAnkiStudioOpen: Boolean,
    activePersonaActionMap: Map<WheelGestureSlot, WheelAction>,
    highlightedApp: LaunchableApp?,
    snappedAlphabetLetter: Char,
    selectedAnkiDeck: String,
    ankiCardCursorBadge: String,
    onLaunchHighlightedApp: () -> Unit,
    onFlipAnkiCard: () -> Unit,
    onOpenAlphabetAppDrawer: () -> Unit,
    onOpenQuickSettingsSheet: () -> Unit,
    onToggleAnkiStudioPersona: () -> Unit,
    onTriggerBackAction: () -> Unit,
    onOpenLauncherSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val alignment = if (dockSide == DockSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd
    val personaAccent = if (isAnkiStudioOpen) palette.secondary else palette.primary
    val activePersona = if (isAnkiStudioOpen) WheelPersona.ANKI else WheelPersona.HOME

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
                .widthIn(max = 315.dp)
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = 26.dp,
                    elevation = 8.dp,
                    ecoMode = ecoMode,
                    accentBorder = personaAccent
                )
                .clickable(enabled = false) {}
                .padding(16.dp)
                .testTag("wheel_inward_radial_menu"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${activePersona.label.uppercase()} · WHEEL RADIAL",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = personaAccent
                    )
                    Text(
                        text = activePersona.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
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
                        contentDescription = "Close radial menu",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // 1. Primary Equator Target Card (Active Anki Deck/Card when in Anki Persona, or Highlighted App on Home)
            if (isAnkiStudioOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuPressed(
                            palette = palette,
                            cornerRadius = 16.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.secondary
                        )
                        .clickable {
                            onDismiss()
                            onFlipAnkiCard()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("radial_flip_anki_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ANKI EQUATOR · CARD $ankiCardCursorBadge",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = palette.secondary
                        )
                        Text(
                            text = selectedAnkiDeck,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "FLIP",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.secondary
                    )
                }
            } else if (highlightedApp != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuPressed(
                            palette = palette,
                            cornerRadius = 16.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.primary
                        )
                        .clickable {
                            onDismiss()
                            onLaunchHighlightedApp()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("radial_launch_highlighted_app"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        AppIconGraphic(
                            app = highlightedApp,
                            iconSize = 28.dp,
                            fallbackTint = palette.primary,
                            palette = palette
                        )
                        Column {
                            Text(
                                text = "EQUATOR INDEX · CENTERED APP",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = palette.primary
                            )
                            Text(
                                text = highlightedApp.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = "Launch highlighted app",
                        tint = palette.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 2. Radial Action Grid (2x2)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RadialActionTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.SortByAlpha,
                    title = "App Drawer ($snappedAlphabetLetter)",
                    subtitle = "Search & A–Z",
                    accentColor = palette.primary,
                    palette = palette,
                    ecoMode = ecoMode,
                    onClick = {
                        onDismiss()
                        onOpenAlphabetAppDrawer()
                    },
                    tag = "radial_open_app_drawer"
                )
                RadialActionTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Widgets,
                    title = "Quick Settings",
                    subtitle = "Toggles & 5G",
                    accentColor = palette.secondary,
                    palette = palette,
                    ecoMode = ecoMode,
                    onClick = {
                        onDismiss()
                        onOpenQuickSettingsSheet()
                    },
                    tag = "radial_open_quick_settings"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RadialActionTile(
                    modifier = Modifier.weight(1f),
                    icon = if (isAnkiStudioOpen) Icons.Outlined.Home else Icons.Outlined.Style,
                    title = if (isAnkiStudioOpen) "Home Persona" else "Anki Studio",
                    subtitle = if (isAnkiStudioOpen) "Switch to Apps" else "Switch to Study",
                    accentColor = palette.secondary,
                    palette = palette,
                    ecoMode = ecoMode,
                    onClick = {
                        onDismiss()
                        onToggleAnkiStudioPersona()
                    },
                    tag = "radial_open_anki_studio"
                )
                RadialActionTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Tune,
                    title = "Wheel Actions",
                    subtitle = "Customize Map",
                    accentColor = palette.primary,
                    palette = palette,
                    ecoMode = ecoMode,
                    onClick = {
                        onDismiss()
                        onOpenLauncherSettings()
                    },
                    tag = "radial_open_launcher_settings"
                )
            }

            // Live Persona Gesture Reference Footer inside Radial Menu
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(palette = palette, cornerRadius = 12.dp, ecoMode = ecoMode)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "ACTIVE ${activePersona.label.uppercase()} GESTURE MAP",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    fontWeight = FontWeight.Bold,
                    color = personaAccent
                )
                val scrollLabel = (activePersonaActionMap[WheelGestureSlot.VERTICAL_SCROLL] ?: WheelAction.NONE).shortBadge
                val clutchLabel = (activePersonaActionMap[WheelGestureSlot.CLUTCH_HOLD_DRAG] ?: WheelAction.NONE).shortBadge
                val tapLabel = (activePersonaActionMap[WheelGestureSlot.SINGLE_TAP] ?: WheelAction.NONE).shortBadge
                val doubleTapLabel = (activePersonaActionMap[WheelGestureSlot.DOUBLE_TAP] ?: WheelAction.NONE).shortBadge
                val holdLabel = (activePersonaActionMap[WheelGestureSlot.LONG_PRESS] ?: WheelAction.NONE).shortBadge
                Text(
                    text = "• Scroll: $scrollLabel · Hold+Drag: $clutchLabel\n• Tap: $tapLabel · 2×Tap: $doubleTapLabel · Hold: $holdLabel",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 13.sp),
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun RadialActionTile(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    palette: NeuPalette,
    ecoMode: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .neuRaised(
                palette = palette,
                cornerRadius = 15.dp,
                elevation = 3.dp,
                ecoMode = ecoMode,
                accentBorder = accentColor.copy(alpha = 0.45f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag(tag),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = palette.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

