package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.DockShapeStyle
import com.example.data.LaunchableApp
import com.example.data.LauncherProfile
import com.example.data.QuickLaunchAppItem
import com.example.data.QuickLaunchGridMode
import com.example.data.QuickLaunchIconSize
import com.example.data.SystemBarTileCategory
import com.example.data.SystemStatusBarTelemetry
import com.example.data.SystemStatusBarTile
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.NeuPalette
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Represents a tile placed by the 6-column 2D Metro UI square bin-packing engine.
 * Every tile has a strict 1:1 square span ([span] x [span] cells) at ([col], [row]).
 */
private data class PlacedMetroSquareTile(
    val listIndex: Int,
    val item: QuickLaunchAppItem,
    val app: LaunchableApp,
    val col: Int,
    val row: Int,
    val span: Int
)

private data class PackedMetroGridResult(
    val placedTiles: List<PlacedMetroSquareTile>,
    val totalRows: Int,
    val editTriggerCol: Int,
    val editTriggerRow: Int
)

/**
 * 2D Metro UI Square Bin-Packing Engine on a 6-column square grid:
 * Places each tile of square span K in {1, 2, 3} into the earliest available (row, col) coordinate
 * where a K x K square fits without overlap. Smaller 1x1 tiles automatically pack into the vertical
 * and horizontal sub-rows beside 2x2 and 3x3 tiles so 2 of 1x1 tiles stack flush beside a 2x2 tile
 * and 3 of 1x1 tiles (or 2x2 + 1x1) stack flush beside a 3x3 tile.
 */
private fun packMetroSquareTiles(
    resolvedItems: List<Pair<QuickLaunchAppItem, LaunchableApp>>,
    columns: Int = 6
): PackedMetroGridResult {
    val maxPossibleRows = (resolvedItems.size * 3 + 6).coerceAtLeast(8)
    val occupied = Array(maxPossibleRows) { BooleanArray(columns) }
    val placed = mutableListOf<PlacedMetroSquareTile>()
    var maxRowReached = 1

    fun canFit(row: Int, col: Int, span: Int): Boolean {
        if (col + span > columns || row + span > maxPossibleRows) return false
        for (r in row until (row + span)) {
            for (c in col until (col + span)) {
                if (occupied[r][c]) return false
            }
        }
        return true
    }

    fun markOccupied(row: Int, col: Int, span: Int) {
        for (r in row until (row + span)) {
            for (c in col until (col + span)) {
                occupied[r][c] = true
            }
        }
        maxRowReached = max(maxRowReached, row + span)
    }

    resolvedItems.forEachIndexed { index, (item, app) ->
        val span = item.size.spanCells.coerceIn(1, 3)
        var placedHere = false
        for (r in 0 until (maxPossibleRows - span)) {
            for (c in 0..(columns - span)) {
                if (canFit(r, c, span)) {
                    markOccupied(r, c, span)
                    placed.add(
                        PlacedMetroSquareTile(
                            listIndex = index,
                            item = item,
                            app = app,
                            col = c,
                            row = r,
                            span = span
                        )
                    )
                    placedHere = true
                    break
                }
            }
            if (placedHere) break
        }
    }

    // Also find the next available 1x1 slot for the compact customize trigger tile
    var triggerRow = 0
    var triggerCol = 0
    for (r in 0 until maxPossibleRows) {
        var found = false
        for (c in 0 until columns) {
            if (!occupied[r][c]) {
                triggerRow = r
                triggerCol = c
                maxRowReached = max(maxRowReached, r + 1)
                found = true
                break
            }
        }
        if (found) break
    }

    return PackedMetroGridResult(
        placedTiles = placed,
        totalRows = maxRowReached.coerceAtLeast(1),
        editTriggerCol = triggerCol,
        editTriggerRow = triggerRow
    )
}

/**
 * Builds a luminance-preserving Duotone ColorFilter mapped directly to the active NeuPalette's
 * iconFilterDark and iconFilterLight tones so every Android app icon adapts immediately to match
 * the user's selected theme colors.
 */
private fun buildThemeIconColorFilter(palette: NeuPalette): ColorFilter {
    val darkTone = palette.iconFilterDark
    val lightTone = palette.iconFilterLight

    val contrastBoost = 1.15f
    val dR = (lightTone.red - darkTone.red) * contrastBoost
    val dG = (lightTone.green - darkTone.green) * contrastBoost
    val dB = (lightTone.blue - darkTone.blue) * contrastBoost

    val lumR = 0.2126f
    val lumG = 0.7152f
    val lumB = 0.0722f

    val matrixValues = floatArrayOf(
        lumR * dR, lumG * dR, lumB * dR, darkTone.red, 0f,
        lumR * dG, lumG * dG, lumB * dG, darkTone.green, 0f,
        lumR * dB, lumG * dB, lumB * dB, darkTone.blue, 0f,
        0f, 0f, 0f, 1f, 0f
    )
    return ColorFilter.colorMatrix(ColorMatrix(matrixValues))
}

/**
 * Renders the Android package icon covered by a theme-matched duotone color filter and
 * matte theme filter overlay that dynamically adapts whenever the active theme changes.
 */
@Composable
fun AppIconGraphic(
    app: LaunchableApp,
    iconSize: Dp,
    fallbackTint: Color,
    palette: NeuPalette = LocalNeuPalette.current,
    cornerRadius: Dp? = null,
    isCircular: Boolean = false
) {
    val themeColorFilter = remember(
        palette.specKey,
        palette.iconFilterDark,
        palette.iconFilterLight,
        palette.primary
    ) {
        buildThemeIconColorFilter(palette)
    }
    val cornerShape = if (isCircular) {
        CircleShape
    } else {
        RoundedCornerShape(cornerRadius ?: (iconSize * 0.26f))
    }
    val bitmap = app.iconBitmap

    if (bitmap != null) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(cornerShape)
                .background(palette.iconFilterDark),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = app.label,
                contentScale = ContentScale.Crop,
                colorFilter = themeColorFilter,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.primary.copy(alpha = 0.22f))
                    .border(
                        width = 0.9.dp,
                        color = palette.iconFilterLight.copy(alpha = 0.52f),
                        shape = cornerShape
                    )
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(cornerShape)
                .background(palette.iconFilterDark)
                .border(
                    width = 0.9.dp,
                    color = palette.iconFilterLight.copy(alpha = 0.52f),
                    shape = cornerShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = app.icon,
                contentDescription = app.label,
                tint = palette.iconFilterLight,
                modifier = Modifier.size((iconSize * 0.62f).coerceAtLeast(14.dp))
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.primary.copy(alpha = 0.18f))
            )
        }
    }
}

@Composable
fun MinimalistHomePage(
    profile: LauncherProfile,
    allApps: List<LaunchableApp>,
    quickLaunchItems: List<QuickLaunchAppItem>,
    quickLaunchGridMode: QuickLaunchGridMode,
    iconPaddingDp: Int = 0,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    syncShapeToQuickLaunch: Boolean = true,
    statusBarTelemetry: SystemStatusBarTelemetry,
    systemBarTiles: List<SystemStatusBarTile>,
    onQuickLaunchSystemTile: (SystemBarTileCategory) -> Unit,
    onHoldTileForTweak: (SystemBarTileCategory) -> Unit = {},
    onOpenQuickSettingsCustomizer: (String?) -> Unit,
    onOpenDimWhiteLightPopover: () -> Unit,
    onLaunchApp: (LaunchableApp) -> Unit,
    onResizeQuickLaunchApp: (String, QuickLaunchIconSize) -> Unit,
    onMoveQuickLaunchApp: (String, Int) -> Unit,
    onMoveQuickLaunchAppToIndex: (String, Int) -> Unit,
    onToggleAppInQuickLaunch: (String, QuickLaunchIconSize) -> Unit,
    onRemoveAppFromQuickLaunch: (String) -> Unit,
    onSelectQuickLaunchGridMode: (QuickLaunchGridMode) -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val streakBarRadius = if (isCircular) 50.dp else 6.dp

    val goalProgress = remember(profile.reviewedToday, profile.dailyGoal) {
        val goal = profile.dailyGoal.coerceAtLeast(1L)
        (profile.reviewedToday.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom)
    ) {
        // 1. Static Zero-Polling Anki Daily Progress Bar (follows uniform geometry)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = streakBarRadius,
                    elevation = 3.dp,
                    ecoMode = ecoMode
                )
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LocalFireDepartment,
                contentDescription = "Anki review streak",
                tint = palette.secondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "${profile.streakDays}d · ${profile.reviewedToday}/${profile.dailyGoal}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .neuPressed(
                        palette = palette,
                        cornerRadius = if (isCircular) 3.dp else 1.5.dp,
                        ecoMode = ecoMode
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(goalProgress.coerceAtLeast(0.05f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(if (isCircular) 3.dp else 1.5.dp))
                        .background(palette.primary)
                )
            }
        }

        // 2. Static 6-Column 2D Metro UI Square Bin-Packing Quick Launch Section
        CustomizableQuickLaunchGridSection(
            allApps = allApps,
            quickLaunchItems = quickLaunchItems,
            iconPaddingDp = iconPaddingDp,
            dockShapeStyle = dockShapeStyle,
            syncShapeToQuickLaunch = syncShapeToQuickLaunch,
            onLaunchApp = onLaunchApp,
            onResizeApp = onResizeQuickLaunchApp,
            onMoveApp = onMoveQuickLaunchApp,
            onMoveAppToIndex = onMoveQuickLaunchAppToIndex,
            onToggleAppInQuickLaunch = onToggleAppInQuickLaunch,
            onRemoveAppFromQuickLaunch = onRemoveAppFromQuickLaunch
        )

        // 3. Bottom-Anchored Streamlined Quick Settings Bar (Tap = Toggle, Hold = Minor Tweak Popover)
        HomeQuickSettingsSection(
            statusBarTelemetry = statusBarTelemetry,
            systemBarTiles = systemBarTiles,
            dockShapeStyle = dockShapeStyle,
            onQuickLaunchSystemTile = onQuickLaunchSystemTile,
            onHoldTileForTweak = onHoldTileForTweak,
            onOpenQuickSettingsCustomizer = onOpenQuickSettingsCustomizer,
            onOpenDimWhiteLightPopover = onOpenDimWhiteLightPopover
        )
    }
}

/**
 * 6-Column 2D Metro UI Square Bin-Packing Quick Launch Grid:
 * - Preserves strict 1:1 square aspect ratio across all icon sizes (`1x1`, `2x2`, `3x3`).
 * - Two `1x1` (`S`) tiles stack vertically flush right beside a `2x2` (`M`) tile, and three `1x1`
 *   tiles (or a `2x2` + `1x1`) stack flush beside a `3x3` (`XL`) tile.
 * - Supports live 2D Home-Screen drag-and-drop rearrangement across the 6-column matrix with
 *   instant Metro auto-pack reflow.
 */
@Composable
fun CustomizableQuickLaunchGridSection(
    allApps: List<LaunchableApp>,
    quickLaunchItems: List<QuickLaunchAppItem>,
    iconPaddingDp: Int = 0,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    syncShapeToQuickLaunch: Boolean = false,
    onLaunchApp: (LaunchableApp) -> Unit,
    onResizeApp: (String, QuickLaunchIconSize) -> Unit,
    onMoveApp: (String, Int) -> Unit,
    onMoveAppToIndex: (String, Int) -> Unit,
    onToggleAppInQuickLaunch: (String, QuickLaunchIconSize) -> Unit,
    onRemoveAppFromQuickLaunch: (String) -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val density = LocalDensity.current

    val appMap = remember(allApps) { allApps.associateBy { it.id } }
    val resolvedItems = remember(quickLaunchItems, appMap, allApps) {
        val mapped = quickLaunchItems.mapNotNull { item ->
            val app = appMap[item.appId] ?: return@mapNotNull null
            item to app
        }
        if (mapped.isNotEmpty()) {
            mapped
        } else {
            allApps.take(6).map { QuickLaunchAppItem(it.id, QuickLaunchIconSize.MEDIUM) to it }
        }
    }

    val metroColumns = 6
    val packedGrid = remember(resolvedItems) {
        packMetroSquareTiles(resolvedItems, columns = metroColumns)
    }

    var isCustomizing by remember { mutableStateOf(false) }
    var selectedEditAppId by remember { mutableStateOf<String?>(null) }
    var showAppPickerModal by remember { mutableStateOf(false) }

    // Live 2D drag state for Home-Screen style drag-and-drop rearrangement
    var draggingAppId by remember { mutableStateOf<String?>(null) }
    var dragFingerX by remember { mutableFloatStateOf(0f) }
    var dragFingerY by remember { mutableFloatStateOf(0f) }

    val activeSelectedId = remember(isCustomizing, selectedEditAppId, resolvedItems) {
        if (!isCustomizing) null
        else selectedEditAppId?.takeIf { id -> resolvedItems.any { it.first.appId == id } }
            ?: resolvedItems.firstOrNull()?.first?.appId
    }

    val currentPlacedTiles by rememberUpdatedState(packedGrid.placedTiles)
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val sectionCornerRadius = if (isCircular) 22.dp else 6.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .neuRaised(
                palette = palette,
                cornerRadius = sectionCornerRadius,
                elevation = 4.dp,
                ecoMode = ecoMode,
                accentBorder = if (isCustomizing) palette.primary else Color.Transparent
            )
            .padding(11.dp)
            .testTag("customizable_quick_launch_section"),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // 6-Column 2D Square Metro UI Tile Mosaic
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth()
        ) {
            val gapDp = 7.dp
            val totalGapDp = gapDp * (metroColumns - 1)
            val cellSizeDp = ((maxWidth - totalGapDp) / metroColumns).coerceAtLeast(36.dp)
            val stepDp = cellSizeDp + gapDp
            val gridHeightDp = cellSizeDp * packedGrid.totalRows + gapDp * (packedGrid.totalRows - 1).coerceAtLeast(0)

            val cellSizePx = with(density) { cellSizeDp.toPx() }
            val gapPx = with(density) { gapDp.toPx() }
            val stepPx = cellSizePx + gapPx

            val cellGuideShape = when {
                syncShapeToQuickLaunch && dockShapeStyle == DockShapeStyle.CIRCULAR_PILL -> CircleShape
                syncShapeToQuickLaunch && dockShapeStyle == DockShapeStyle.RECTANGULAR_SQUARE -> RoundedCornerShape(4.dp)
                else -> RoundedCornerShape(cellSizeDp * 0.24f)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridHeightDp)
            ) {
                // Optional subtle 6-column square cell guide dots while customizing
                if (isCustomizing) {
                    for (r in 0 until packedGrid.totalRows) {
                        for (c in 0 until metroColumns) {
                            Box(
                                modifier = Modifier
                                    .offset(x = stepDp * c, y = stepDp * r)
                                    .size(cellSizeDp)
                                    .clip(cellGuideShape)
                                    .border(
                                        width = 0.7.dp,
                                        color = palette.borderSubtle.copy(alpha = 0.35f),
                                        shape = cellGuideShape
                                    )
                            )
                        }
                    }
                }

                packedGrid.placedTiles.forEach { placedTile ->
                    val tileSideDp = cellSizeDp * placedTile.span + gapDp * (placedTile.span - 1)
                    val tileSidePx = cellSizePx * placedTile.span + gapPx * (placedTile.span - 1)
                    val baseLeftPx = placedTile.col * stepPx
                    val baseTopPx = placedTile.row * stepPx
                    val isBeingDragged = draggingAppId == placedTile.item.appId

                    // Calculate live visual offset when this tile is actively dragged across the 2D grid
                    val visualOffsetX = if (isBeingDragged) {
                        (dragFingerX - tileSidePx / 2f - baseLeftPx).roundToInt()
                    } else 0
                    val visualOffsetY = if (isBeingDragged) {
                        (dragFingerY - tileSidePx / 2f - baseTopPx).roundToInt()
                    } else 0

                    MetroSquareIconTile(
                        placedTile = placedTile,
                        tileSideDp = tileSideDp,
                        baseOffsetX = stepDp * placedTile.col,
                        baseOffsetY = stepDp * placedTile.row,
                        dragVisualOffset = IntOffset(visualOffsetX, visualOffsetY),
                        isBeingDragged = isBeingDragged,
                        isCustomizing = isCustomizing,
                        isSelectedForEdit = activeSelectedId == placedTile.item.appId,
                        iconPaddingDp = iconPaddingDp,
                        dockShapeStyle = dockShapeStyle,
                        syncShapeToQuickLaunch = syncShapeToQuickLaunch,
                        palette = palette,
                        ecoMode = ecoMode,
                        onTap = {
                            if (isCustomizing) {
                                selectedEditAppId = placedTile.item.appId
                            } else {
                                onLaunchApp(placedTile.app)
                            }
                        },
                        onLongPress = {
                            isCustomizing = true
                            selectedEditAppId = placedTile.item.appId
                        },
                        onStart2DDrag = {
                            isCustomizing = true
                            selectedEditAppId = placedTile.item.appId
                            draggingAppId = placedTile.item.appId
                            val latestSelf = currentPlacedTiles.firstOrNull { it.item.appId == placedTile.item.appId }
                                ?: placedTile
                            val selfSidePx = cellSizePx * latestSelf.span + gapPx * (latestSelf.span - 1)
                            dragFingerX = latestSelf.col * stepPx + selfSidePx / 2f
                            dragFingerY = latestSelf.row * stepPx + selfSidePx / 2f
                        },
                        onUpdate2DDrag = { dx, dy ->
                            dragFingerX += dx
                            dragFingerY += dy

                            val activeTiles = currentPlacedTiles
                            val hoveredTile = activeTiles.minByOrNull { candidate ->
                                val candSidePx = cellSizePx * candidate.span + gapPx * (candidate.span - 1)
                                val candCenterX = candidate.col * stepPx + candSidePx / 2f
                                val candCenterY = candidate.row * stepPx + candSidePx / 2f
                                hypot(dragFingerX - candCenterX, dragFingerY - candCenterY)
                            }

                            if (hoveredTile != null && hoveredTile.item.appId != placedTile.item.appId) {
                                val candSidePx = cellSizePx * hoveredTile.span + gapPx * (hoveredTile.span - 1)
                                val candCenterX = hoveredTile.col * stepPx + candSidePx / 2f
                                val candCenterY = hoveredTile.row * stepPx + candSidePx / 2f
                                val dist = hypot(dragFingerX - candCenterX, dragFingerY - candCenterY)
                                if (dist < candSidePx * 0.62f) {
                                    onMoveAppToIndex(placedTile.item.appId, hoveredTile.listIndex)
                                }
                            }
                        },
                        onEnd2DDrag = {
                            draggingAppId = null
                        }
                    )
                }

                // 1x1 Square Customize / Edit Trigger Tile packed into the next available 1x1 Metro cell
                Box(
                    modifier = Modifier
                        .offset(
                            x = stepDp * packedGrid.editTriggerCol,
                            y = stepDp * packedGrid.editTriggerRow
                        )
                        .size(cellSizeDp)
                ) {
                    QuickLaunchEditTriggerTile(
                        tileSizeDp = cellSizeDp,
                        isCustomizing = isCustomizing,
                        dockShapeStyle = dockShapeStyle,
                        syncShapeToQuickLaunch = syncShapeToQuickLaunch,
                        palette = palette,
                        ecoMode = ecoMode,
                        onClick = {
                            isCustomizing = !isCustomizing
                            if (isCustomizing && selectedEditAppId == null) {
                                selectedEditAppId = resolvedItems.firstOrNull()?.first?.appId
                            }
                        }
                    )
                }
            }
        }

        // On-Demand Quick Launch Customization Controls (Shown when holding any icon or tapping customize)
        if (isCustomizing) {
            val selectedPair = resolvedItems.firstOrNull { it.first.appId == activeSelectedId }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(
                        palette = palette,
                        cornerRadius = 16.dp,
                        ecoMode = ecoMode,
                        accentBorder = palette.primary.copy(alpha = 0.55f)
                    )
                    .padding(10.dp)
                    .testTag("quick_launch_customizer_panel"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedPair != null) {
                    val (selectedItem, selectedApp) = selectedPair
                    val currentIdx = resolvedItems.indexOfFirst { it.first.appId == selectedItem.appId }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppIconGraphic(
                                app = selectedApp,
                                iconSize = 20.dp,
                                fallbackTint = palette.primary,
                                palette = palette
                            )
                            Text(
                                text = "${selectedApp.label} · ${selectedItem.size.badgeLabel} Square (#${currentIdx + 1}/${resolvedItems.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (resolvedItems.size > 1) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .neuRaised(palette = palette, cornerRadius = 9.dp, elevation = 2.dp, ecoMode = ecoMode)
                                    .clickable {
                                        onRemoveAppFromQuickLaunch(selectedItem.appId)
                                    }
                                    .testTag("quick_launch_remove_selected"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Remove app from Quick Launch",
                                    tint = palette.againColor,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    // Square Span Resize (1x1 S / 2x2 M / 3x3 XL) + Step Rearrange (← / →) Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Move Earlier (←)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .neuRaised(palette = palette, cornerRadius = 10.dp, elevation = 2.dp, ecoMode = ecoMode)
                                .clickable(enabled = currentIdx > 0) {
                                    onMoveApp(selectedItem.appId, -1)
                                }
                                .testTag("quick_launch_move_left"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                contentDescription = "Move icon earlier",
                                tint = if (currentIdx > 0) palette.primary else palette.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Square Span Choices: 1x1 (S), 2x2 (M), 3x3 (XL)
                        QuickLaunchIconSize.entries.forEach { sizeOption ->
                            val isSelectedSize = selectedItem.size == sizeOption
                            val sizeMod = if (isSelectedSize) {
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
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .then(sizeMod)
                                    .clickable {
                                        onResizeApp(selectedItem.appId, sizeOption)
                                    }
                                    .testTag("quick_launch_size_${sizeOption.code}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sizeOption.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelectedSize) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelectedSize) palette.primary else palette.textSecondary
                                )
                            }
                        }

                        // Move Later (→)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .neuRaised(palette = palette, cornerRadius = 10.dp, elevation = 2.dp, ecoMode = ecoMode)
                                .clickable(enabled = currentIdx < resolvedItems.lastIndex) {
                                    onMoveApp(selectedItem.appId, 1)
                                }
                                .testTag("quick_launch_move_right"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "Move icon later",
                                tint = if (currentIdx < resolvedItems.lastIndex) palette.primary else palette.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Manage N Apps (+ Add / Remove Apps) & Done Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .neuRaised(
                                palette = palette,
                                cornerRadius = 12.dp,
                                elevation = 3.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.primary.copy(alpha = 0.65f)
                            )
                            .clickable { showAppPickerModal = true }
                            .padding(vertical = 8.dp)
                            .testTag("quick_launch_manage_apps_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Add or remove Quick Launch apps",
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Apps (${resolvedItems.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .neuPressed(
                                palette = palette,
                                cornerRadius = 12.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.primary
                            )
                            .clickable { isCustomizing = false }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("quick_launch_done_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Finish customizing Quick Launch",
                                tint = palette.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAppPickerModal) {
        QuickLaunchAppPickerModal(
            allApps = allApps,
            quickLaunchItems = quickLaunchItems,
            onToggleApp = { appId ->
                onToggleAppInQuickLaunch(appId, QuickLaunchIconSize.SMALL)
                selectedEditAppId = appId
            },
            onResizeApp = onResizeApp,
            onDismiss = { showAppPickerModal = false }
        )
    }
}

/**
 * Individual 1:1 Square Metro UI Icon Tile on the 6-column 2D grid.
 * Preserves a strict square aspect ratio (`width == height == tileSideDp`) across `1x1`, `2x2`, and `3x3` spans
 * and supports live 2D Home-Screen drag-and-drop rearrangement.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MetroSquareIconTile(
    placedTile: PlacedMetroSquareTile,
    tileSideDp: Dp,
    baseOffsetX: Dp,
    baseOffsetY: Dp,
    dragVisualOffset: IntOffset,
    isBeingDragged: Boolean,
    isCustomizing: Boolean,
    isSelectedForEdit: Boolean,
    iconPaddingDp: Int,
    dockShapeStyle: DockShapeStyle,
    syncShapeToQuickLaunch: Boolean,
    palette: NeuPalette,
    ecoMode: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onStart2DDrag: () -> Unit,
    onUpdate2DDrag: (Float, Float) -> Unit,
    onEnd2DDrag: () -> Unit
) {
    val isCircularTile = syncShapeToQuickLaunch && dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val isSquareTile = syncShapeToQuickLaunch && dockShapeStyle == DockShapeStyle.RECTANGULAR_SQUARE

    val cornerRadius = when {
        isCircularTile -> tileSideDp / 2f
        isSquareTile -> 4.dp
        else -> (tileSideDp * 0.24f).coerceIn(11.dp, 26.dp)
    }

    // 0dp full-bleed by default (iconSize == tileSideDp), or inset by iconPaddingDp on each side
    val padDp = iconPaddingDp.dp.coerceIn(0.dp, ((tileSideDp - 14.dp) / 2f).coerceAtLeast(0.dp))
    val iconSize = (tileSideDp - padDp * 2f).coerceAtLeast(14.dp)
    val iconCornerRadius = (cornerRadius - padDp).coerceAtLeast(2.dp)

    val tileMod = when {
        isBeingDragged -> {
            Modifier.neuRaised(
                palette = palette,
                cornerRadius = cornerRadius,
                elevation = 8.dp,
                ecoMode = ecoMode,
                accentBorder = palette.secondary
            )
        }
        isCustomizing && isSelectedForEdit -> {
            Modifier.neuPressed(
                palette = palette,
                cornerRadius = cornerRadius,
                ecoMode = ecoMode,
                accentBorder = palette.primary
            )
        }
        isCustomizing -> {
            Modifier.neuRaised(
                palette = palette,
                cornerRadius = cornerRadius,
                elevation = 3.dp,
                ecoMode = ecoMode,
                accentBorder = palette.borderSubtle
            )
        }
        else -> {
            Modifier.neuPressed(
                palette = palette,
                cornerRadius = cornerRadius,
                ecoMode = ecoMode
            )
        }
    }

    Box(
        modifier = Modifier
            .zIndex(if (isBeingDragged) 10f else 1f)
            .offset(x = baseOffsetX, y = baseOffsetY)
            .offset { dragVisualOffset }
            .size(tileSideDp)
            .then(tileMod)
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            )
            .pointerInput(placedTile.item.appId) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        onStart2DDrag()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onUpdate2DDrag(dragAmount.x, dragAmount.y)
                    },
                    onDragEnd = {
                        onEnd2DDrag()
                    },
                    onDragCancel = {
                        onEnd2DDrag()
                    }
                )
            }
            .testTag("speed_app_${placedTile.app.id}"),
        contentAlignment = Alignment.Center
    ) {
        // Strict 1:1 Icon Presentation (0dp full-bleed by default, or user-configured iconPaddingDp)
        AppIconGraphic(
            app = placedTile.app,
            iconSize = iconSize,
            fallbackTint = palette.primary,
            palette = palette,
            cornerRadius = iconCornerRadius,
            isCircular = isCircularTile
        )

        // Subtle square span badge (1×1, 2×2, 3×3) shown only while customizing
        if (isCustomizing) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                        if (isSelectedForEdit || isBeingDragged) palette.primary else palette.surface.copy(alpha = 0.9f)
                    )
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = placedTile.item.size.badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isSelectedForEdit || isBeingDragged) palette.background else palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun QuickLaunchEditTriggerTile(
    tileSizeDp: Dp,
    isCustomizing: Boolean,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    syncShapeToQuickLaunch: Boolean = false,
    palette: NeuPalette,
    ecoMode: Boolean,
    onClick: () -> Unit
) {
    val cornerRadius = when {
        syncShapeToQuickLaunch && dockShapeStyle == DockShapeStyle.CIRCULAR_PILL -> tileSizeDp / 2f
        syncShapeToQuickLaunch && dockShapeStyle == DockShapeStyle.RECTANGULAR_SQUARE -> 4.dp
        else -> (tileSizeDp * 0.24f).coerceIn(10.dp, 16.dp)
    }
    Box(
        modifier = Modifier
            .size(tileSizeDp)
            .then(
                if (isCustomizing) {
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
            )
            .clickable(onClick = onClick)
            .testTag("quick_launch_customize_toggle"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isCustomizing) Icons.Outlined.Check else Icons.Outlined.Tune,
            contentDescription = "Customize Quick Launch grid",
            tint = if (isCustomizing) palette.primary else palette.textMuted,
            modifier = Modifier.size((tileSizeDp * 0.42f).coerceIn(15.dp, 22.dp))
        )
    }
}

@Composable
private fun QuickLaunchAppPickerModal(
    allApps: List<LaunchableApp>,
    quickLaunchItems: List<QuickLaunchAppItem>,
    onToggleApp: (String) -> Unit,
    onResizeApp: (String, QuickLaunchIconSize) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val itemByAppId = remember(quickLaunchItems) { quickLaunchItems.associateBy { it.appId } }
    var filterQuery by remember { mutableStateOf("") }

    val filteredApps = remember(allApps, filterQuery) {
        if (filterQuery.isBlank()) {
            allApps.sortedBy { it.label.lowercase() }
        } else {
            allApps.filter {
                it.label.contains(filterQuery.trim(), ignoreCase = true) ||
                    it.category.contains(filterQuery.trim(), ignoreCase = true)
            }.sortedBy { it.label.lowercase() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.darkShadow.copy(alpha = 0.76f))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .neuRaised(
                    palette = palette,
                    cornerRadius = 24.dp,
                    elevation = 8.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary
                )
                .clickable(enabled = false) {}
                .padding(16.dp)
                .testTag("quick_launch_app_picker_modal"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "METRO QUICK LAUNCH (${quickLaunchItems.size} APPS)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )
                    Text(
                        text = "Select N apps & set 1×1, 2×2, or 3×3 square span",
                        style = MaterialTheme.typography.bodySmall,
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
                        contentDescription = "Close Quick Launch app picker",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(palette = palette, cornerRadius = 14.dp, ecoMode = ecoMode)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Filter apps",
                    tint = palette.primary,
                    modifier = Modifier.size(17.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (filterQuery.isEmpty()) {
                        Text(
                            text = "Filter ${allApps.size} installed apps...",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                    BasicTextField(
                        value = filterQuery,
                        onValueChange = { filterQuery = it },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.primary),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredApps, key = { it.id }) { app ->
                    val configuredItem = itemByAppId[app.id]
                    val isAdded = configuredItem != null

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isAdded) {
                                    Modifier.neuPressed(
                                        palette = palette,
                                        cornerRadius = 14.dp,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.primary.copy(alpha = 0.65f)
                                    )
                                } else {
                                    Modifier.neuRaised(
                                        palette = palette,
                                        cornerRadius = 14.dp,
                                        elevation = 2.dp,
                                        ecoMode = ecoMode
                                    )
                                }
                            )
                            .clickable { onToggleApp(app.id) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            AppIconGraphic(
                                app = app,
                                iconSize = 26.dp,
                                fallbackTint = palette.primary,
                                palette = palette
                            )
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isAdded) FontWeight.Bold else FontWeight.Medium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (configuredItem != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                QuickLaunchIconSize.entries.forEach { sizeOpt ->
                                    val activeSize = configuredItem.size == sizeOpt
                                    Box(
                                        modifier = Modifier
                                            .height(26.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(
                                                if (activeSize) palette.primary else palette.surface
                                            )
                                            .clickable { onResizeApp(app.id, sizeOpt) }
                                            .padding(horizontal = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = sizeOpt.badgeLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (activeSize) palette.background else palette.textSecondary
                                        )
                                    }
                                }
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Add to Quick Launch",
                                tint = palette.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Alphabetical Installed Apps Browser driven by swiping down on the pill-shaped Home button.
 * Supports one-way snap per alphabet letter (A..Z) and syncs the list scroll position immediately
 * whenever [snappedAlphabetLetter] advances.
 */
@Composable
fun AlphabeticalSnapAppBrowser(
    allApps: List<LaunchableApp>,
    snappedAlphabetLetter: Char,
    availableLetters: List<Char>,
    highlightedAppId: String? = null,
    iconPaddingDp: Int = 0,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    pinnedIds: Set<String>,
    quickLaunchIds: Set<String>,
    onSelectAlphabetLetter: (Char) -> Unit,
    onLaunchApp: (LaunchableApp) -> Unit,
    onToggleDockPin: (String) -> Unit,
    onToggleQuickLaunch: (String) -> Unit,
    onBackToHome: () -> Unit
) {
    BackHandler(onBack = onBackToHome)

    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val headerCardRadius = if (isCircular) 20.dp else 6.dp
    val chipRadius = if (isCircular) 15.dp else 4.dp
    val rowRadius = if (isCircular) 18.dp else 6.dp
    val actionBtnRadius = if (isCircular) 19.dp else 4.dp

    val sortedApps = remember(allApps) {
        allApps.sortedBy { it.label.trim().lowercase() }
    }

    val groupedByLetter = remember(sortedApps) {
        sortedApps.groupBy { app ->
            val firstChar = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            if (firstChar in 'A'..'Z') firstChar else '#'
        }.toSortedMap()
    }

    val (letterHeaderIndexMap, appItemIndexMap) = remember(groupedByLetter) {
        val headerMap = mutableMapOf<Char, Int>()
        val itemMap = mutableMapOf<String, Int>()
        var runningIdx = 0
        groupedByLetter.forEach { (letter, appsInGroup) ->
            headerMap[letter] = runningIdx
            runningIdx += 1
            appsInGroup.forEach { app ->
                itemMap[app.id] = runningIdx
                runningIdx += 1
            }
        }
        headerMap to itemMap
    }

    val listState = rememberLazyListState()

    LaunchedEffect(snappedAlphabetLetter, letterHeaderIndexMap) {
        val targetIndex = letterHeaderIndexMap[snappedAlphabetLetter]
        if (targetIndex != null) {
            listState.scrollToItem(targetIndex)
        }
    }

    LaunchedEffect(highlightedAppId, appItemIndexMap) {
        val targetAppIdx = highlightedAppId?.let { appItemIndexMap[it] }
        if (targetAppIdx != null) {
            listState.animateScrollToItem((targetAppIdx - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("alphabetical_snap_app_browser"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Active Alphabet Snap Indicator Bar + One-Tap Alphabet Rail (follows uniform theme geometry)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = headerCardRadius,
                    elevation = 4.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary.copy(alpha = 0.55f)
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .neuPressed(
                                palette = palette,
                                cornerRadius = if (isCircular) 17.dp else 4.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.primary
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = snappedAlphabetLetter.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.primary
                        )
                    }
                    Column {
                        Text(
                            text = "Alphabet Snap · $snappedAlphabetLetter",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Swipe down on circular Home button · Double-tap Back",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .neuPressed(
                            palette = palette,
                            cornerRadius = if (isCircular) 50.dp else 4.dp,
                            ecoMode = ecoMode
                        )
                        .clickable(onClick = onBackToHome)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("alphabet_browser_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Home",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary
                    )
                }
            }

            // Horizontal Alphabet Snap Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableLetters.forEach { letter ->
                    val isSnapped = letter == snappedAlphabetLetter
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .then(
                                if (isSnapped) {
                                    Modifier.neuPressed(
                                        palette = palette,
                                        cornerRadius = chipRadius,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.primary
                                    )
                                } else {
                                    Modifier.neuRaised(
                                        palette = palette,
                                        cornerRadius = chipRadius,
                                        elevation = 2.dp,
                                        ecoMode = ecoMode
                                    )
                                }
                            )
                            .clickable { onSelectAlphabetLetter(letter) }
                            .testTag("alphabet_chip_$letter"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = letter.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSnapped) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSnapped) palette.primary else palette.textSecondary
                        )
                    }
                }
            }
        }

        // Alphabetically Grouped Installed Apps List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("drawer_app_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            groupedByLetter.forEach { (letter, appsInLetter) ->
                item(key = "header_$letter") {
                    val isCurrentSnap = letter == snappedAlphabetLetter
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(if (isCircular) CircleShape else RoundedCornerShape(4.dp))
                                .background(
                                    if (isCurrentSnap) palette.primary else palette.surface
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isCurrentSnap) palette.background else palette.textSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(
                                    if (isCurrentSnap) palette.primary.copy(alpha = 0.5f) else palette.borderSubtle
                                )
                        )
                    }
                }

                items(appsInLetter, key = { it.id }) { app ->
                    val isPinnedToDock = app.id in pinnedIds
                    val isInQuickLaunch = app.id in quickLaunchIds
                    val isHighlighted = app.id == highlightedAppId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isHighlighted) {
                                    Modifier.neuPressed(
                                        palette = palette,
                                        cornerRadius = rowRadius,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.primary
                                    )
                                } else {
                                    Modifier.neuRaised(
                                        palette = palette,
                                        cornerRadius = rowRadius,
                                        elevation = 4.dp,
                                        ecoMode = ecoMode
                                    )
                                }
                            )
                            .clickable { onLaunchApp(app) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            val rowPadDp = iconPaddingDp.dp.coerceIn(0.dp, 12.dp)
                            val rowIconSize = (42.dp - rowPadDp * 2f).coerceAtLeast(18.dp)
                            val rowWellCorner = if (isCircular) 21.dp else 4.dp
                            val rowIconCorner = if (isCircular) (rowIconSize / 2f) else (4.dp - rowPadDp).coerceAtLeast(2.dp)
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .neuPressed(
                                        palette = palette,
                                        cornerRadius = rowWellCorner,
                                        ecoMode = ecoMode,
                                        accentBorder = if (isHighlighted) palette.primary else Color.Transparent
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                AppIconGraphic(
                                    app = app,
                                    iconSize = rowIconSize,
                                    fallbackTint = palette.primary,
                                    palette = palette,
                                    cornerRadius = rowIconCorner,
                                    isCircular = isCircular
                                )
                            }
                            Column {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isHighlighted) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isHighlighted) palette.primary else palette.textPrimary
                                )
                                Text(
                                    text = app.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Add/Remove in Quick Launch Grid
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .minimumInteractiveComponentSize()
                                    .then(
                                        if (isInQuickLaunch) {
                                            Modifier.neuPressed(
                                                palette = palette,
                                                cornerRadius = actionBtnRadius,
                                                ecoMode = ecoMode,
                                                accentBorder = palette.secondary
                                            )
                                        } else {
                                            Modifier.neuRaised(
                                                palette = palette,
                                                cornerRadius = actionBtnRadius,
                                                elevation = 2.dp,
                                                ecoMode = ecoMode
                                            )
                                        }
                                    )
                                    .clickable { onToggleQuickLaunch(app.id) }
                                    .testTag("toggle_quick_launch_${app.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.GridView,
                                    contentDescription = if (isInQuickLaunch) "Remove from Quick Launch grid" else "Add to Quick Launch grid",
                                    tint = if (isInQuickLaunch) palette.secondary else palette.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            // Pin / Unpin to Vertical Dock
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .minimumInteractiveComponentSize()
                                    .then(
                                        if (isPinnedToDock) {
                                            Modifier.neuPressed(
                                                palette = palette,
                                                cornerRadius = actionBtnRadius,
                                                ecoMode = ecoMode,
                                                accentBorder = palette.primary
                                            )
                                        } else {
                                            Modifier.neuRaised(
                                                palette = palette,
                                                cornerRadius = actionBtnRadius,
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
                                    contentDescription = if (isPinnedToDock) "Unpin from vertical dock" else "Pin to vertical dock",
                                    tint = if (isPinnedToDock) palette.primary else palette.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
