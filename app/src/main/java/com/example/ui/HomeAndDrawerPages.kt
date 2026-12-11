package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.AppDrawerViewMode
import com.example.data.DockShapeStyle
import com.example.data.LaunchableApp
import com.example.data.LauncherProfile
import com.example.data.QuickLaunchAppItem
import com.example.data.QuickLaunchGridMode
import com.example.data.QuickLaunchIconSize
import com.example.data.SearchEntrySource
import com.example.data.UnifiedSearchEntry
import com.example.data.UnifiedSearchIndexPlugin
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.NeuPalette
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised
import kotlinx.coroutines.delay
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
    clockEpochMillis: Long = System.currentTimeMillis(),
    batteryTelemetry: com.example.data.BatteryTelemetry = com.example.data.BatteryTelemetry(percentage = 100, charging = false),
    iconPaddingDp: Int = 0,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    syncShapeToQuickLaunch: Boolean = true,
    onPullNotificationShade: () -> Unit = {},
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
        // 0. Debossed Canvas Clock + Passive BroadcastReceiver Battery Indicator right above the day streak
        TopDebossedStatusBarStrip(
            clockEpochMillis = clockEpochMillis,
            batteryTelemetry = batteryTelemetry,
            dockShapeStyle = dockShapeStyle,
            onPullNotificationShade = onPullNotificationShade
        )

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
 * App Drawer & Unified Search Browser:
 * - Alphabetic snap logic removed completely.
 * - Includes a toggle between List view ([AppDrawerViewMode.LIST]) and Icons grid view ([AppDrawerViewMode.ICONS]).
 * - Integrates [UnifiedSearchIndexPlugin] which combines installed apps (via [android.content.pm.PackageManager])
 *   and device files (via [android.provider.MediaStore] and Storage Access Framework) into a single
 *   lightweight in-memory list that filters in real-time as text is typed, and can be turned off as a plug-in.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlphabeticalSnapAppBrowser(
    allApps: List<LaunchableApp>,
    viewMode: AppDrawerViewMode = AppDrawerViewMode.LIST,
    autoFocusSearchOnOpen: Boolean = false,
    isSearchPluginEnabled: Boolean = true,
    isFileIndexingEnabled: Boolean = true,
    isIndexing: Boolean = false,
    unifiedSearchIndex: List<UnifiedSearchEntry> = emptyList(),
    linkedSafCount: Int = 0,
    iconPaddingDp: Int = 0,
    dockShapeStyle: DockShapeStyle = DockShapeStyle.CIRCULAR_PILL,
    pinnedIds: Set<String>,
    quickLaunchIds: Set<String>,
    onToggleViewMode: () -> Unit,
    onSelectViewMode: (AppDrawerViewMode) -> Unit,
    onToggleSearchPlugin: (Boolean) -> Unit,
    onToggleFileIndexing: (Boolean) -> Unit,
    onLinkSafFolderUri: (Uri) -> Unit,
    onLinkSafDocumentUri: (Uri) -> Unit,
    onRefreshSearchIndex: () -> Unit,
    onOpenSearchEntry: (UnifiedSearchEntry) -> Unit,
    onLaunchApp: (LaunchableApp) -> Unit,
    onToggleDockPin: (String) -> Unit,
    onToggleQuickLaunch: (String) -> Unit,
    onOpenFileExplorer: () -> Unit = {},
    onRevealInFileExplorer: (String) -> Unit = {},
    onBackToHome: () -> Unit
) {
    BackHandler(onBack = onBackToHome)

    val context = LocalContext.current
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val headerCardRadius = if (isCircular) 20.dp else 6.dp
    val pillRadius = if (isCircular) 50.dp else 4.dp
    val rowRadius = if (isCircular) 18.dp else 6.dp
    val actionBtnRadius = if (isCircular) 19.dp else 4.dp

    var searchQuery by remember { mutableStateOf("") }
    var liveDeviceFileHits by remember { mutableStateOf<List<UnifiedSearchEntry>>(emptyList()) }
    var isLiveFileSearching by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            onLinkSafFolderUri(treeUri)
        }
    }

    val safDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { docUri ->
        if (docUri != null) {
            onLinkSafDocumentUri(docUri)
        }
    }

    LaunchedEffect(autoFocusSearchOnOpen) {
        if (autoFocusSearchOnOpen) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    // Live debounced Spotlight deep device search via the Files Plug-In
    LaunchedEffect(searchQuery, isSearchPluginEnabled, isFileIndexingEnabled) {
        val trimmed = searchQuery.trim()
        if (!isSearchPluginEnabled || !isFileIndexingEnabled || trimmed.length < 2) {
            liveDeviceFileHits = emptyList()
            isLiveFileSearching = false
            return@LaunchedEffect
        }
        isLiveFileSearching = true
        delay(120L)
        liveDeviceFileHits = UnifiedSearchIndexPlugin.searchDeviceFilesOnDemand(context, trimmed)
        isLiveFileSearching = false
    }

    val sortedApps = remember(allApps) {
        allApps.sortedBy { it.label.trim().lowercase() }
    }
    val appById = remember(allApps) {
        allApps.associateBy { it.id }
    }

    // Real-time filtering from the single in-memory UnifiedSearchEntry list + live deep device hits
    val filteredUnifiedEntries = remember(
        unifiedSearchIndex,
        liveDeviceFileHits,
        searchQuery,
        isSearchPluginEnabled,
        sortedApps
    ) {
        if (isSearchPluginEnabled && (unifiedSearchIndex.isNotEmpty() || liveDeviceFileHits.isNotEmpty())) {
            val combined = if (liveDeviceFileHits.isEmpty()) {
                unifiedSearchIndex
            } else {
                (unifiedSearchIndex + liveDeviceFileHits).distinctBy { it.id }
            }
            UnifiedSearchIndexPlugin.filterInRealTime(combined, searchQuery)
        } else {
            val q = searchQuery.trim().lowercase()
            val matchingApps = if (q.isEmpty()) {
                sortedApps
            } else {
                sortedApps.filter {
                    it.label.lowercase().contains(q) || it.category.lowercase().contains(q)
                }
            }
            matchingApps.map { app ->
                UnifiedSearchEntry(
                    id = "app:${app.id}",
                    title = app.label,
                    subtitle = app.category,
                    source = SearchEntrySource.PACKAGE_MANAGER_APP,
                    normalizedSearchKey = app.label.lowercase(),
                    icon = app.icon,
                    iconBitmap = app.iconBitmap,
                    launchableApp = app
                )
            }
        }
    }

    // Spotlight categorized results (Top Hit -> Applications -> Folders -> Documents & Files -> Media)
    val spotlightResults = remember(
        unifiedSearchIndex,
        liveDeviceFileHits,
        searchQuery,
        isSearchPluginEnabled,
        filteredUnifiedEntries
    ) {
        if (searchQuery.isBlank()) {
            com.example.data.SpotlightSearchResult()
        } else if (isSearchPluginEnabled) {
            UnifiedSearchIndexPlugin.buildSpotlightResults(
                entries = unifiedSearchIndex,
                liveFileMatches = liveDeviceFileHits,
                rawQuery = searchQuery
            )
        } else {
            UnifiedSearchIndexPlugin.buildSpotlightResults(
                entries = filteredUnifiedEntries,
                liveFileMatches = emptyList(),
                rawQuery = searchQuery
            )
        }
    }

    val filteredAppsOnly: List<LaunchableApp> = remember(filteredUnifiedEntries, sortedApps, searchQuery) {
        val fromEntries = filteredUnifiedEntries.mapNotNull { it.launchableApp }
        if (fromEntries.isNotEmpty() || searchQuery.isNotBlank()) {
            fromEntries
        } else {
            sortedApps
        }
    }

    val indexedAppCount = remember(unifiedSearchIndex) {
        unifiedSearchIndex.count { it.source == SearchEntrySource.PACKAGE_MANAGER_APP }
    }
    val indexedFileCount = remember(unifiedSearchIndex) {
        unifiedSearchIndex.count { it.source != SearchEntrySource.PACKAGE_MANAGER_APP }
    }

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("alphabetical_snap_app_browser"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Header Card: App Drawer Title, List vs Icons View Toggle, Real-Time Search Bar & Plug-In Controls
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
            // Row 1: Title + List/Icons View Mode Toggle + Home Close Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SPOTLIGHT SEARCH & APPS",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isSearchPluginEnabled) {
                            when {
                                isLiveFileSearching -> "Searching all device files..."
                                isIndexing -> "Indexing apps & device files via Files Plug-In..."
                                isFileIndexingEnabled -> "Spotlight ON · $indexedAppCount apps · $indexedFileCount device files"
                                else -> "Apps Only · $indexedAppCount apps (Files Plug-In OFF)"
                            }
                        } else {
                            "Spotlight Plug-In OFF · Zero memory overhead"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSearchPluginEnabled) palette.primary else palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Segmented List vs Icons View Toggle in App Drawer
                    Row(
                        modifier = Modifier
                            .neuPressed(
                                palette = palette,
                                cornerRadius = pillRadius,
                                ecoMode = ecoMode
                            )
                            .padding(2.dp)
                            .testTag("app_drawer_view_mode_toggle"),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isListMode = viewMode == AppDrawerViewMode.LIST
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(pillRadius))
                                .background(if (isListMode) palette.primary else Color.Transparent)
                                .clickable { onSelectViewMode(AppDrawerViewMode.LIST) }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("app_drawer_mode_list_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ViewList,
                                    contentDescription = "List view",
                                    tint = if (isListMode) palette.background else palette.textSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "List",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isListMode) palette.background else palette.textSecondary
                                )
                            }
                        }

                        val isIconsMode = viewMode == AppDrawerViewMode.ICONS
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(pillRadius))
                                .background(if (isIconsMode) palette.primary else Color.Transparent)
                                .clickable { onSelectViewMode(AppDrawerViewMode.ICONS) }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("app_drawer_mode_icons_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.GridView,
                                    contentDescription = "Icons view",
                                    tint = if (isIconsMode) palette.background else palette.textSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Icons",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isIconsMode) palette.background else palette.textSecondary
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .neuPressed(
                                palette = palette,
                                cornerRadius = pillRadius,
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
            }

            // Row 2: Real-Time Unified Search Input Bar (PackageManager Apps + MediaStore & SAF Files)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(
                        palette = palette,
                        cornerRadius = if (isCircular) 16.dp else 4.dp,
                        ecoMode = ecoMode,
                        accentBorder = if (searchQuery.isNotBlank()) palette.primary else palette.borderSubtle.copy(alpha = 0.45f)
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Search installed apps and files",
                    tint = palette.primary,
                    modifier = Modifier.size(17.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (isSearchPluginEnabled && isFileIndexingEnabled) {
                                "Spotlight search apps, folders & any device file..."
                            } else if (isSearchPluginEnabled) {
                                "Spotlight search installed apps (Files Plug-In OFF)..."
                            } else {
                                "Search apps (Spotlight plug-in OFF)..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.primary),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
                            .testTag("app_drawer_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(if (isCircular) CircleShape else RoundedCornerShape(4.dp))
                            .clickable { searchQuery = "" }
                            .testTag("app_drawer_search_clear_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear search query",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Row 3: Lightweight Search Index Plug-In Controls (Turn Plug-In ON/OFF, MediaStore/SAF Files Toggle, Link SAF Folder/File, Refresh)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Plug-In Master Switch
                Box(
                    modifier = Modifier
                        .then(
                            if (isSearchPluginEnabled) {
                                Modifier.neuPressed(
                                    palette = palette,
                                    cornerRadius = pillRadius,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.primary
                                )
                            } else {
                                Modifier.neuRaised(
                                    palette = palette,
                                    cornerRadius = pillRadius,
                                    elevation = 2.dp,
                                    ecoMode = ecoMode
                                )
                            }
                        )
                        .clickable { onToggleSearchPlugin(!isSearchPluginEnabled) }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                        .testTag("search_index_plugin_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PowerSettingsNew,
                            contentDescription = "Toggle Search Index Plug-in",
                            tint = if (isSearchPluginEnabled) palette.primary else palette.textMuted,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isSearchPluginEnabled) "INDEX PLUG-IN: ON" else "INDEX PLUG-IN: OFF",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSearchPluginEnabled) palette.primary else palette.textMuted
                        )
                    }
                }

                if (isSearchPluginEnabled) {
                    // 2. MediaStore + SAF Files Indexing Toggle
                    Box(
                        modifier = Modifier
                            .then(
                                if (isFileIndexingEnabled) {
                                    Modifier.neuPressed(
                                        palette = palette,
                                        cornerRadius = pillRadius,
                                        ecoMode = ecoMode,
                                        accentBorder = palette.secondary
                                    )
                                } else {
                                    Modifier.neuRaised(
                                        palette = palette,
                                        cornerRadius = pillRadius,
                                        elevation = 2.dp,
                                        ecoMode = ecoMode
                                    )
                                }
                            )
                            .clickable { onToggleFileIndexing(!isFileIndexingEnabled) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("search_index_files_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = "Toggle MediaStore and SAF file indexing",
                                tint = if (isFileIndexingEnabled) palette.secondary else palette.textMuted,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isFileIndexingEnabled) "FILES PLUG-IN: ON ($indexedFileCount)" else "FILES PLUG-IN: OFF",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isFileIndexingEnabled) palette.secondary else palette.textMuted
                            )
                        }
                    }

                    // 3. Open Built-In File Explorer (indexes folders & files reliably into Search)
                    Box(
                        modifier = Modifier
                            .neuRaised(
                                palette = palette,
                                cornerRadius = pillRadius,
                                elevation = 2.dp,
                                ecoMode = ecoMode,
                                accentBorder = palette.primary.copy(alpha = 0.45f)
                            )
                            .clickable(onClick = onOpenFileExplorer)
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("search_open_file_explorer_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = "Open built-in File Explorer",
                                tint = palette.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "EXPLORER",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                        }
                    }

                    // 4. Link SAF Folder (Storage Access Framework OpenDocumentTree)
                    Box(
                        modifier = Modifier
                            .neuRaised(
                                palette = palette,
                                cornerRadius = pillRadius,
                                elevation = 2.dp,
                                ecoMode = ecoMode
                            )
                            .clickable { safFolderLauncher.launch(null) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("search_index_link_saf_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = "Link SAF Folder into Unified Search Index",
                                tint = palette.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (linkedSafCount > 0) "+SAF DIR ($linkedSafCount)" else "+SAF DIR",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                        }
                    }

                    // 4. Link SAF Single File (Storage Access Framework OpenDocument)
                    Box(
                        modifier = Modifier
                            .neuRaised(
                                palette = palette,
                                cornerRadius = pillRadius,
                                elevation = 2.dp,
                                ecoMode = ecoMode
                            )
                            .clickable { safDocumentLauncher.launch(arrayOf("*/*")) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("search_index_link_saf_doc_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Link SAF File into Unified Search Index",
                                tint = palette.secondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "+SAF FILE",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                        }
                    }

                    // 5. Lightweight Single-Pass Refresh Button
                    Box(
                        modifier = Modifier
                            .neuRaised(
                                palette = palette,
                                cornerRadius = pillRadius,
                                elevation = 2.dp,
                                ecoMode = ecoMode
                            )
                            .clickable(onClick = onRefreshSearchIndex)
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("search_index_refresh_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh search index once",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        // Main App Drawer & Real-Time Unified Search Viewport (List View vs Icons View)
        val showUnifiedSearchResults = searchQuery.isNotBlank() || (isSearchPluginEnabled && isFileIndexingEnabled && indexedFileCount > 0 && viewMode == AppDrawerViewMode.LIST)

        if (viewMode == AppDrawerViewMode.ICONS) {
            // ICONS VIEW MODE: Responsive Multi-Column Icon Grid for Apps & Matched Files
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("drawer_app_icons_grid")
            ) {
                val columns = when {
                    maxWidth >= 420.dp -> 5
                    maxWidth >= 300.dp -> 4
                    else -> 3
                }
                val spacing = 10.dp
                val cellWidth = ((maxWidth - spacing * (columns - 1)) / columns).coerceAtLeast(62.dp)
                val entriesToRender = if (searchQuery.isNotBlank()) {
                    filteredUnifiedEntries
                } else {
                    filteredAppsOnly.map { app ->
                        UnifiedSearchEntry(
                            id = "app:${app.id}",
                            title = app.label,
                            subtitle = app.category,
                            source = SearchEntrySource.PACKAGE_MANAGER_APP,
                            normalizedSearchKey = app.label.lowercase(),
                            icon = app.icon,
                            iconBitmap = app.iconBitmap,
                            launchableApp = app
                        )
                    }
                }
                val chunkedRows = remember(entriesToRender, columns) {
                    entriesToRender.chunked(columns)
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    items(chunkedRows.size, key = { rowIdx -> "icon_row_$rowIdx" }) { rowIdx ->
                        val rowEntries = chunkedRows[rowIdx]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing)
                        ) {
                            rowEntries.forEach { entry ->
                                val resolvedApp = entry.launchableApp ?: appById[entry.id.removePrefix("app:")]
                                val isPinned = resolvedApp?.id in pinnedIds
                                val padDp = iconPaddingDp.dp.coerceIn(0.dp, 12.dp)
                                val iconWellSize = 50.dp
                                val innerIconSize = (iconWellSize - padDp * 2f).coerceAtLeast(22.dp)
                                val wellCorner = if (isCircular) 25.dp else 6.dp
                                val iconCorner = if (isCircular) (innerIconSize / 2f) else (6.dp - padDp).coerceAtLeast(2.dp)

                                Column(
                                    modifier = Modifier
                                        .width(cellWidth)
                                        .neuRaised(
                                            palette = palette,
                                            cornerRadius = rowRadius,
                                            elevation = 3.dp,
                                            ecoMode = ecoMode,
                                            accentBorder = if (isPinned) palette.primary.copy(alpha = 0.55f) else null
                                        )
                                        .clickable {
                                            if (resolvedApp != null) {
                                                onLaunchApp(resolvedApp)
                                            } else {
                                                onOpenSearchEntry(entry)
                                            }
                                        }
                                        .padding(horizontal = 6.dp, vertical = 10.dp)
                                        .testTag("drawer_icon_cell_${entry.id}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(iconWellSize)
                                            .neuPressed(
                                                palette = palette,
                                                cornerRadius = wellCorner,
                                                ecoMode = ecoMode
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (resolvedApp != null) {
                                            AppIconGraphic(
                                                app = resolvedApp,
                                                iconSize = innerIconSize,
                                                fallbackTint = palette.primary,
                                                palette = palette,
                                                cornerRadius = iconCorner,
                                                isCircular = isCircular
                                            )
                                        } else {
                                            Icon(
                                                imageVector = entry.icon,
                                                contentDescription = entry.title,
                                                tint = if (entry.isDirectory) palette.primary else palette.secondary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // LIST VIEW MODE: macOS/iOS Spotlight Categorized Search when typing, or clean App Drawer when empty
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("drawer_app_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (searchQuery.isNotBlank()) {
                    if (spotlightResults.totalCount == 0) {
                        item(key = "spotlight_empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .neuPressed(
                                        palette = palette,
                                        cornerRadius = headerCardRadius,
                                        ecoMode = ecoMode
                                    )
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No Spotlight matches for \"$searchQuery\"",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (isFileIndexingEnabled) {
                                        "Try another filename, extension (pdf, jpg, mp3), or open File Explorer to mount extra SAF folders."
                                    } else {
                                        "Turn ON the Files Plug-In above to search files & folders across the device."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        // 1. TOP HIT (macOS / iOS Spotlight style)
                        val hit = spotlightResults.topHit
                        if (hit != null) {
                            item(key = "spotlight_header_top_hit") {
                                SpotlightSectionHeader(
                                    title = "TOP HIT",
                                    count = 1,
                                    palette = palette
                                )
                            }
                            item(key = "spotlight_top_hit_${hit.id}") {
                                val hitApp = hit.launchableApp ?: appById[hit.id.removePrefix("app:")]
                                if (hitApp != null) {
                                    AppDrawerListRow(
                                        app = hitApp,
                                        isPinnedToDock = hitApp.id in pinnedIds,
                                        isInQuickLaunch = hitApp.id in quickLaunchIds,
                                        iconPaddingDp = iconPaddingDp,
                                        isCircular = isCircular,
                                        rowRadius = rowRadius,
                                        actionBtnRadius = actionBtnRadius,
                                        palette = palette,
                                        ecoMode = ecoMode,
                                        onLaunchApp = { onLaunchApp(hitApp) },
                                        onToggleQuickLaunch = { onToggleQuickLaunch(hitApp.id) },
                                        onToggleDockPin = { onToggleDockPin(hitApp.id) }
                                    )
                                } else {
                                    UnifiedFileSearchListRow(
                                        entry = hit,
                                        isTopHit = true,
                                        isCircular = isCircular,
                                        rowRadius = rowRadius,
                                        palette = palette,
                                        ecoMode = ecoMode,
                                        onOpenFile = {
                                            if (hit.isDirectory && hit.parentDirectoryPath != null) {
                                                onRevealInFileExplorer(hit.parentDirectoryPath)
                                            } else {
                                                onOpenSearchEntry(hit)
                                            }
                                        },
                                        onRevealInExplorer = hit.parentDirectoryPath?.let { dirPath ->
                                            { onRevealInFileExplorer(dirPath) }
                                        }
                                    )
                                }
                            }
                        }

                        // 2. APPLICATIONS
                        if (spotlightResults.apps.isNotEmpty()) {
                            item(key = "spotlight_header_apps") {
                                SpotlightSectionHeader(
                                    title = "APPLICATIONS",
                                    count = spotlightResults.apps.size,
                                    palette = palette
                                )
                            }
                            items(spotlightResults.apps, key = { "spot_app_${it.id}" }) { entry ->
                                val resolvedApp = entry.launchableApp ?: appById[entry.id.removePrefix("app:")]
                                if (resolvedApp != null) {
                                    AppDrawerListRow(
                                        app = resolvedApp,
                                        isPinnedToDock = resolvedApp.id in pinnedIds,
                                        isInQuickLaunch = resolvedApp.id in quickLaunchIds,
                                        iconPaddingDp = iconPaddingDp,
                                        isCircular = isCircular,
                                        rowRadius = rowRadius,
                                        actionBtnRadius = actionBtnRadius,
                                        palette = palette,
                                        ecoMode = ecoMode,
                                        onLaunchApp = { onLaunchApp(resolvedApp) },
                                        onToggleQuickLaunch = { onToggleQuickLaunch(resolvedApp.id) },
                                        onToggleDockPin = { onToggleDockPin(resolvedApp.id) }
                                    )
                                }
                            }
                        }

                        // 3. FOLDERS
                        if (spotlightResults.folders.isNotEmpty()) {
                            item(key = "spotlight_header_folders") {
                                SpotlightSectionHeader(
                                    title = "FOLDERS",
                                    count = spotlightResults.folders.size,
                                    palette = palette
                                )
                            }
                            items(spotlightResults.folders, key = { "spot_folder_${it.id}" }) { entry ->
                                UnifiedFileSearchListRow(
                                    entry = entry,
                                    isTopHit = false,
                                    isCircular = isCircular,
                                    rowRadius = rowRadius,
                                    palette = palette,
                                    ecoMode = ecoMode,
                                    onOpenFile = {
                                        val dir = entry.parentDirectoryPath ?: entry.filePath
                                        if (dir != null) onRevealInFileExplorer(dir) else onOpenFileExplorer()
                                    },
                                    onRevealInExplorer = {
                                        val dir = entry.parentDirectoryPath ?: entry.filePath
                                        if (dir != null) onRevealInFileExplorer(dir) else onOpenFileExplorer()
                                    }
                                )
                            }
                        }

                        // 4. DOCUMENTS & FILES
                        if (spotlightResults.documentsAndFiles.isNotEmpty()) {
                            item(key = "spotlight_header_docs") {
                                SpotlightSectionHeader(
                                    title = "DOCUMENTS & FILES",
                                    count = spotlightResults.documentsAndFiles.size,
                                    palette = palette
                                )
                            }
                            items(spotlightResults.documentsAndFiles, key = { "spot_doc_${it.id}" }) { entry ->
                                UnifiedFileSearchListRow(
                                    entry = entry,
                                    isTopHit = false,
                                    isCircular = isCircular,
                                    rowRadius = rowRadius,
                                    palette = palette,
                                    ecoMode = ecoMode,
                                    onOpenFile = { onOpenSearchEntry(entry) },
                                    onRevealInExplorer = entry.parentDirectoryPath?.let { dirPath ->
                                        { onRevealInFileExplorer(dirPath) }
                                    }
                                )
                            }
                        }

                        // 5. MEDIA
                        if (spotlightResults.media.isNotEmpty()) {
                            item(key = "spotlight_header_media") {
                                SpotlightSectionHeader(
                                    title = "MEDIA",
                                    count = spotlightResults.media.size,
                                    palette = palette
                                )
                            }
                            items(spotlightResults.media, key = { "spot_media_${it.id}" }) { entry ->
                                UnifiedFileSearchListRow(
                                    entry = entry,
                                    isTopHit = false,
                                    isCircular = isCircular,
                                    rowRadius = rowRadius,
                                    palette = palette,
                                    ecoMode = ecoMode,
                                    onOpenFile = { onOpenSearchEntry(entry) },
                                    onRevealInExplorer = entry.parentDirectoryPath?.let { dirPath ->
                                        { onRevealInFileExplorer(dirPath) }
                                    }
                                )
                            }
                        }
                    }
                } else {
                    items(filteredAppsOnly, key = { it.id }) { app ->
                        AppDrawerListRow(
                            app = app,
                            isPinnedToDock = app.id in pinnedIds,
                            isInQuickLaunch = app.id in quickLaunchIds,
                            iconPaddingDp = iconPaddingDp,
                            isCircular = isCircular,
                            rowRadius = rowRadius,
                            actionBtnRadius = actionBtnRadius,
                            palette = palette,
                            ecoMode = ecoMode,
                            onLaunchApp = { onLaunchApp(app) },
                            onToggleQuickLaunch = { onToggleQuickLaunch(app.id) },
                            onToggleDockPin = { onToggleDockPin(app.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightSectionHeader(
    title: String,
    count: Int,
    palette: NeuPalette
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = palette.primary
        )
        Text(
            text = "$count",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            color = palette.textMuted
        )
    }
}

@Composable
private fun AppDrawerListRow(
    app: LaunchableApp,
    isPinnedToDock: Boolean,
    isInQuickLaunch: Boolean,
    iconPaddingDp: Int,
    isCircular: Boolean,
    rowRadius: Dp,
    actionBtnRadius: Dp,
    palette: NeuPalette,
    ecoMode: Boolean,
    onLaunchApp: () -> Unit,
    onToggleQuickLaunch: () -> Unit,
    onToggleDockPin: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .neuRaised(
                palette = palette,
                cornerRadius = rowRadius,
                elevation = 4.dp,
                ecoMode = ecoMode
            )
            .clickable(onClick = onLaunchApp)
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
                        ecoMode = ecoMode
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
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "APP · ${app.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
                    .clickable(onClick = onToggleQuickLaunch)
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
                    .clickable(onClick = onToggleDockPin)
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

@Composable
private fun UnifiedFileSearchListRow(
    entry: UnifiedSearchEntry,
    isTopHit: Boolean = false,
    isCircular: Boolean,
    rowRadius: Dp,
    palette: NeuPalette,
    ecoMode: Boolean,
    onOpenFile: () -> Unit,
    onRevealInExplorer: (() -> Unit)? = null
) {
    val rowWellCorner = if (isCircular) 21.dp else 4.dp
    val badgeRadius = if (isCircular) 50.dp else 4.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .neuRaised(
                palette = palette,
                cornerRadius = rowRadius,
                elevation = if (isTopHit) 5.dp else 3.dp,
                ecoMode = ecoMode,
                accentBorder = if (isTopHit) palette.primary.copy(alpha = 0.65f) else null
            )
            .clickable(onClick = onOpenFile)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("unified_file_row_${entry.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .neuPressed(
                        palette = palette,
                        cornerRadius = rowWellCorner,
                        ecoMode = ecoMode,
                        accentBorder = if (entry.isDirectory || isTopHit) {
                            palette.primary.copy(alpha = 0.55f)
                        } else {
                            palette.secondary.copy(alpha = 0.45f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = entry.title,
                    tint = if (entry.isDirectory || isTopHit) palette.primary else palette.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (onRevealInExplorer != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .minimumInteractiveComponentSize()
                        .neuRaised(
                            palette = palette,
                            cornerRadius = badgeRadius,
                            elevation = 2.dp,
                            ecoMode = ecoMode
                        )
                        .clickable(onClick = onRevealInExplorer)
                        .testTag("spotlight_reveal_explorer_${entry.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = "Reveal in File Explorer",
                        tint = palette.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .neuPressed(
                        palette = palette,
                        cornerRadius = badgeRadius,
                        ecoMode = ecoMode
                    )
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = entry.source.badge,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (entry.isDirectory) palette.primary else palette.secondary
                )
            }
        }
    }
}

