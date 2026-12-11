package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.DeviceFileExplorerEngine
import com.example.data.DockShapeStyle
import com.example.data.FileExplorerCategory
import com.example.data.FileExplorerNode
import com.example.data.FileSortOrder
import com.example.data.SearchEntrySource
import com.example.data.UnifiedSearchEntry
import com.example.data.UnifiedSearchIndexPlugin
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalBatteryEcoMode
import com.example.ui.theme.LocalNeuPalette
import com.example.ui.theme.neuPressed
import com.example.ui.theme.neuRaised
import java.io.File

private data class SafFolderCrumb(
    val treeUri: Uri,
    val documentId: String?,
    val label: String
)

private data class PathBreadcrumb(
    val label: String,
    val fullPath: String
)

/**
 * Full System File Explorer integrated into the launcher & plugged into the Files Search Plug-In:
 * - Browses the full Android filesystem hierarchy starting at Internal Storage (`/storage/emulated/0`),
 *   System Root (`/`), mounted SAF Drives, and quick library collections (Downloads, Documents, Images,
 *   Audio, Video, App Files).
 * - Merges real filesystem listings with MediaStore.Files so all device folders & files appear naturally
 *   like a standard Android File Explorer while feeding every browsed directory directly into Spotlight Search.
 */
@Composable
fun LauncherFileExplorerPage(
    dockShapeStyle: DockShapeStyle,
    isSearchPluginEnabled: Boolean,
    isFileIndexingEnabled: Boolean,
    isIndexing: Boolean,
    unifiedSearchIndex: List<UnifiedSearchEntry>,
    linkedSafTreeUris: List<String>,
    initialDirectoryPath: String? = null,
    onConsumeInitialDirectoryPath: () -> Unit = {},
    onToggleFileIndexing: (Boolean) -> Unit = {},
    onLinkSafFolderUri: (Uri) -> Unit,
    onRemoveSafFolderUri: (String) -> Unit,
    onRefreshSearchIndex: () -> Unit,
    onShowNotice: (String) -> Unit,
    onOpenUnifiedSearch: () -> Unit,
    onBackToHome: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current

    val isCircular = dockShapeStyle == DockShapeStyle.CIRCULAR_PILL
    val headerCardRadius = if (isCircular) 20.dp else 6.dp
    val pillRadius = if (isCircular) 50.dp else 4.dp
    val rowRadius = if (isCircular) 18.dp else 6.dp
    val wellRadius = if (isCircular) 20.dp else 4.dp

    val internalRoot = remember { DeviceFileExplorerEngine.getInternalStorageRootPath().trimEnd('/') }
    val storageStats = remember { DeviceFileExplorerEngine.readInternalStorageStats() }

    var selectedCategory by remember { mutableStateOf(FileExplorerCategory.INTERNAL_STORAGE) }
    var currentFsPath by remember { mutableStateOf(internalRoot) }
    val safStack = remember { mutableStateListOf<SafFolderCrumb>() }

    var showHiddenFiles by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(FileSortOrder.NAME) }
    var currentNodes by remember { mutableStateOf<List<FileExplorerNode>>(emptyList()) }
    var isLoadingFolder by remember { mutableStateOf(false) }
    var localFilterQuery by remember { mutableStateOf("") }
    var inspectedNode by remember { mutableStateOf<FileExplorerNode?>(null) }

    // Jump straight to a folder when triggered by "Reveal in Explorer" from Spotlight Search
    LaunchedEffect(initialDirectoryPath) {
        val target = initialDirectoryPath?.trimEnd('/')?.ifBlank { null }
        if (target != null) {
            selectedCategory = if (target == internalRoot || target.startsWith("$internalRoot/")) {
                FileExplorerCategory.INTERNAL_STORAGE
            } else {
                FileExplorerCategory.SYSTEM_ROOT
            }
            currentFsPath = target
            safStack.clear()
            onConsumeInitialDirectoryPath()
        }
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            onLinkSafFolderUri(treeUri)
            selectedCategory = FileExplorerCategory.LINKED_SAF
            val label = UnifiedSearchIndexPlugin.resolveSafTreeDisplayName(context, treeUri)
            safStack.clear()
            safStack.add(SafFolderCrumb(treeUri = treeUri, documentId = null, label = label))
        }
    }

    val isFileSystemMode = selectedCategory == FileExplorerCategory.INTERNAL_STORAGE ||
        selectedCategory == FileExplorerCategory.SYSTEM_ROOT

    val rootBoundary = if (selectedCategory == FileExplorerCategory.INTERNAL_STORAGE) internalRoot else "/"

    // Back handler steps up directory tree cleanly before leaving File Explorer
    BackHandler {
        when {
            inspectedNode != null -> inspectedNode = null
            isFileSystemMode && currentFsPath.trimEnd('/') != rootBoundary.trimEnd('/') -> {
                val parent = File(currentFsPath).parent ?: rootBoundary
                currentFsPath = if (selectedCategory == FileExplorerCategory.INTERNAL_STORAGE && !parent.startsWith(internalRoot)) {
                    internalRoot
                } else {
                    parent
                }
                localFilterQuery = ""
            }
            selectedCategory == FileExplorerCategory.LINKED_SAF && safStack.isNotEmpty() -> {
                safStack.removeAt(safStack.lastIndex)
                localFilterQuery = ""
            }
            else -> onBackToHome()
        }
    }

    val linkedSafRoots = remember(linkedSafTreeUris) {
        UnifiedSearchIndexPlugin.getLinkedSafRoots(context, linkedSafTreeUris)
    }

    val indexedEntryIds = remember(unifiedSearchIndex) {
        unifiedSearchIndex.mapTo(HashSet()) { it.id }
    }
    val indexedFileCount = remember(unifiedSearchIndex) {
        unifiedSearchIndex.count { it.source != SearchEntrySource.PACKAGE_MANAGER_APP }
    }

    val currentSafCrumb = safStack.lastOrNull()
    val currentSafPathLabel = remember(safStack.size, currentSafCrumb) {
        safStack.joinToString("/") { it.label }
    }

    // Load active directory or library collection
    LaunchedEffect(selectedCategory, currentFsPath, currentSafCrumb, linkedSafTreeUris, showHiddenFiles, sortOrder) {
        localFilterQuery = ""
        isLoadingFolder = true
        currentNodes = when (selectedCategory) {
            FileExplorerCategory.INTERNAL_STORAGE,
            FileExplorerCategory.SYSTEM_ROOT -> {
                UnifiedSearchIndexPlugin.browseSystemDirectory(
                    context = context,
                    directoryPath = currentFsPath,
                    showHidden = showHiddenFiles,
                    sortOrder = sortOrder
                )
            }
            FileExplorerCategory.LINKED_SAF -> {
                if (currentSafCrumb == null) {
                    emptyList()
                } else {
                    UnifiedSearchIndexPlugin.browseSafFolder(
                        context = context,
                        treeUri = currentSafCrumb.treeUri,
                        parentDocumentId = currentSafCrumb.documentId,
                        folderPathLabel = currentSafPathLabel,
                        showHidden = showHiddenFiles,
                        sortOrder = sortOrder
                    )
                }
            }
            else -> {
                UnifiedSearchIndexPlugin.browseCategoryNodes(
                    context = context,
                    category = selectedCategory,
                    sortOrder = sortOrder
                )
            }
        }
        isLoadingFolder = false
    }

    val displayedNodes = remember(currentNodes, localFilterQuery) {
        val q = localFilterQuery.trim().lowercase()
        if (q.isEmpty()) currentNodes
        else currentNodes.filter {
            it.name.lowercase().contains(q) ||
                it.mimeType.orEmpty().lowercase().contains(q) ||
                it.relativePath.lowercase().contains(q)
        }
    }

    val pathBreadcrumbs = remember(selectedCategory, currentFsPath, internalRoot) {
        buildFsBreadcrumbs(selectedCategory, currentFsPath, internalRoot)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("launcher_file_explorer_page"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Header Card: Title, Files Search Plug-In Status, Storage Meter, Actions & Volume Tabs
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
            // Row 1: Title + Spotlight Shortcut + Home Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FILE EXPLORER",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            !isSearchPluginEnabled -> "Spotlight Search Plug-In OFF"
                            !isFileIndexingEnabled -> "Files Plug-In OFF · Tap to connect to Search"
                            isIndexing || isLoadingFolder -> "Scanning storage into Spotlight Files Plug-In..."
                            else -> "Files Plug-In ON · $indexedFileCount device items searchable"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSearchPluginEnabled && isFileIndexingEnabled) palette.primary else palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .neuRaised(
                                palette = palette,
                                cornerRadius = pillRadius,
                                elevation = 2.dp,
                                ecoMode = ecoMode
                            )
                            .clickable(onClick = onOpenUnifiedSearch)
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("file_explorer_open_search_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Open Spotlight Search",
                                tint = palette.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Spotlight",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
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
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("file_explorer_close_button"),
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

            // Compact Real Device Storage Telemetry Strip (StatFs)
            if (storageStats.totalBytes > 0L) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuPressed(
                            palette = palette,
                            cornerRadius = pillRadius,
                            ecoMode = ecoMode
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Storage,
                        contentDescription = "Internal storage",
                        tint = palette.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${DeviceFileExplorerEngine.formatBytes(storageStats.usedBytes)} / ${DeviceFileExplorerEngine.formatBytes(storageStats.totalBytes)}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textSecondary
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.borderSubtle.copy(alpha = 0.5f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(storageStats.usedFraction.coerceAtLeast(0.04f))
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(palette.primary)
                        )
                    }
                    Text(
                        text = "${DeviceFileExplorerEngine.formatBytes(storageStats.freeBytes)} free",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp,
                        color = palette.textMuted
                    )
                }
            }

            // Row 2: Explorer Utility Bar (Files Plug-In Toggle, Sort, Hidden, +Mount SAF, Sync)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Files Search Plug-In Toggle
                Box(
                    modifier = Modifier
                        .then(
                            if (isFileIndexingEnabled) {
                                Modifier.neuPressed(
                                    palette = palette,
                                    cornerRadius = pillRadius,
                                    ecoMode = ecoMode,
                                    accentBorder = palette.primary.copy(alpha = 0.65f)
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
                        .testTag("file_explorer_files_plugin_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isFileIndexingEnabled) "FILES PLUG-IN: ON" else "FILES PLUG-IN: OFF",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isFileIndexingEnabled) palette.primary else palette.textMuted
                    )
                }

                // Sort Order Cycle Chip
                Box(
                    modifier = Modifier
                        .neuRaised(
                            palette = palette,
                            cornerRadius = pillRadius,
                            elevation = 2.dp,
                            ecoMode = ecoMode
                        )
                        .clickable {
                            val orders = FileSortOrder.entries
                            sortOrder = orders[(orders.indexOf(sortOrder) + 1) % orders.size]
                        }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                        .testTag("file_explorer_sort_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                            contentDescription = "Cycle sort order",
                            tint = palette.secondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "SORT: ${sortOrder.label.uppercase()}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                    }
                }

                // Hidden Dotfiles Toggle
                Box(
                    modifier = Modifier
                        .then(
                            if (showHiddenFiles) {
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
                        .clickable { showHiddenFiles = !showHiddenFiles }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("file_explorer_hidden_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (showHiddenFiles) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                            contentDescription = "Toggle hidden files",
                            tint = if (showHiddenFiles) palette.secondary else palette.textMuted,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = ".*",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (showHiddenFiles) palette.secondary else palette.textMuted
                        )
                    }
                }

                // Mount SAF Folder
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
                        .testTag("file_explorer_link_folder_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreateNewFolder,
                            contentDescription = "Mount Folder via SAF",
                            tint = palette.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "+ MOUNT SAF",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                    }
                }

                // Sync to Search Plug-In
                Box(
                    modifier = Modifier
                        .neuRaised(
                            palette = palette,
                            cornerRadius = pillRadius,
                            elevation = 2.dp,
                            ecoMode = ecoMode
                        )
                        .clickable {
                            if (currentNodes.isNotEmpty()) {
                                UnifiedSearchIndexPlugin.mergeDiscoveredNodesIntoIndex(context, currentNodes)
                            }
                            onRefreshSearchIndex()
                        }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("file_explorer_sync_index_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Sync files into Search",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "SYNC",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            // Row 3: Storage Volumes & Library Category Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FileExplorerCategory.entries.forEach { category ->
                    val isSelected = selectedCategory == category
                    val badgeCount = if (category == FileExplorerCategory.LINKED_SAF && linkedSafRoots.isNotEmpty()) {
                        " (${linkedSafRoots.size})"
                    } else {
                        ""
                    }
                    Box(
                        modifier = Modifier
                            .then(
                                if (isSelected) {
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
                            .clickable {
                                selectedCategory = category
                                when (category) {
                                    FileExplorerCategory.INTERNAL_STORAGE -> currentFsPath = internalRoot
                                    FileExplorerCategory.SYSTEM_ROOT -> currentFsPath = "/"
                                    FileExplorerCategory.LINKED_SAF -> safStack.clear()
                                    else -> Unit
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("file_explorer_tab_${category.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${category.label}$badgeCount",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) palette.primary else palette.textSecondary
                        )
                    }
                }
            }

            // Row 4: Interactive Path Breadcrumb Trail (Filesystem & SAF modes)
            if (isFileSystemMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("file_explorer_breadcrumbs"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val canGoUp = currentFsPath.trimEnd('/') != rootBoundary.trimEnd('/')
                    if (canGoUp) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .neuRaised(
                                    palette = palette,
                                    cornerRadius = pillRadius,
                                    elevation = 2.dp,
                                    ecoMode = ecoMode
                                )
                                .clickable {
                                    val parent = File(currentFsPath).parent ?: rootBoundary
                                    currentFsPath = if (selectedCategory == FileExplorerCategory.INTERNAL_STORAGE && !parent.startsWith(internalRoot)) {
                                        internalRoot
                                    } else {
                                        parent
                                    }
                                }
                                .testTag("file_explorer_up_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Go to parent directory",
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    pathBreadcrumbs.forEachIndexed { idx, crumb ->
                        val isLast = idx == pathBreadcrumbs.lastIndex
                        if (idx > 0) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = palette.textMuted,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .neuPressed(
                                    palette = palette,
                                    cornerRadius = pillRadius,
                                    ecoMode = ecoMode,
                                    accentBorder = if (isLast) palette.primary.copy(alpha = 0.45f) else null
                                )
                                .clickable { currentFsPath = crumb.fullPath }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = crumb.label,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                                color = if (isLast) palette.primary else palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else if (selectedCategory == FileExplorerCategory.LINKED_SAF && safStack.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("file_explorer_saf_breadcrumbs"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .neuRaised(
                                palette = palette,
                                cornerRadius = pillRadius,
                                elevation = 2.dp,
                                ecoMode = ecoMode
                            )
                            .clickable { safStack.removeAt(safStack.lastIndex) }
                            .testTag("file_explorer_saf_up_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Go up SAF directory",
                            tint = palette.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .neuPressed(palette = palette, cornerRadius = pillRadius, ecoMode = ecoMode)
                            .clickable { safStack.clear() }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "SAF Drives",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textSecondary
                        )
                    }

                    safStack.forEachIndexed { idx, crumb ->
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        val isLast = idx == safStack.lastIndex
                        Box(
                            modifier = Modifier
                                .neuPressed(
                                    palette = palette,
                                    cornerRadius = pillRadius,
                                    ecoMode = ecoMode,
                                    accentBorder = if (isLast) palette.primary.copy(alpha = 0.45f) else null
                                )
                                .clickable {
                                    while (safStack.size > idx + 1) {
                                        safStack.removeAt(safStack.lastIndex)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = crumb.label,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                                color = if (isLast) palette.primary else palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Row 5: Quick Inline Folder Filter Bar
            if (!(selectedCategory == FileExplorerCategory.LINKED_SAF && safStack.isEmpty())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .neuPressed(
                            palette = palette,
                            cornerRadius = wellRadius,
                            ecoMode = ecoMode
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Filter items in current folder",
                        tint = palette.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (localFilterQuery.isEmpty()) {
                            Text(
                                text = "Filter ${currentNodes.size} items in this folder...",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = localFilterQuery,
                            onValueChange = { localFilterQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.textPrimary),
                            cursorBrush = SolidColor(palette.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("file_explorer_filter_input")
                        )
                    }
                    if (localFilterQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear filter",
                            tint = palette.textMuted,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { localFilterQuery = "" }
                        )
                    }
                }
            }
        }

        // 2. Main Explorer Listing Viewport
        if (selectedCategory == FileExplorerCategory.LINKED_SAF && safStack.isEmpty()) {
            // SAF Mounted Drives Root List
            if (linkedSafRoots.isEmpty()) {
                ExplorerEmptyStateCard(
                    title = "No SAF drives mounted yet",
                    subtitle = "Browse Internal Storage or Root (/) right now, or mount any external SD card / folder via SAF to index its complete subfolder tree into Spotlight Search.",
                    actionLabel = "+ MOUNT FOLDER",
                    cornerRadius = headerCardRadius,
                    pillRadius = pillRadius,
                    onAction = { safFolderLauncher.launch(null) }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("file_explorer_saf_roots_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(linkedSafRoots, key = { it.uriString }) { root ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .neuRaised(
                                    palette = palette,
                                    cornerRadius = rowRadius,
                                    elevation = 3.dp,
                                    ecoMode = ecoMode
                                )
                                .clickable {
                                    val uri = Uri.parse(root.uriString)
                                    safStack.clear()
                                    safStack.add(SafFolderCrumb(treeUri = uri, documentId = null, label = root.displayName))
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .neuPressed(
                                            palette = palette,
                                            cornerRadius = if (isCircular) 19.dp else 4.dp,
                                            ecoMode = ecoMode,
                                            accentBorder = palette.primary.copy(alpha = 0.5f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FolderOpen,
                                        contentDescription = root.displayName,
                                        tint = palette.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = root.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Mounted SAF Drive · Indexed recursively into Spotlight",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .minimumInteractiveComponentSize()
                                        .neuPressed(
                                            palette = palette,
                                            cornerRadius = if (isCircular) 17.dp else 4.dp,
                                            ecoMode = ecoMode
                                        )
                                        .clickable { onRemoveSafFolderUri(root.uriString) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Unmount SAF folder",
                                        tint = palette.textMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = "Open folder",
                                    tint = palette.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else if (isLoadingFolder) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .neuPressed(palette = palette, cornerRadius = headerCardRadius, ecoMode = ecoMode),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Reading directory...",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
            }
        } else if (displayedNodes.isEmpty()) {
            ExplorerEmptyStateCard(
                title = if (localFilterQuery.isNotBlank()) "No matches for \"$localFilterQuery\"" else "Folder is empty or protected by Android",
                subtitle = if (localFilterQuery.isNotBlank()) {
                    "Try a different filter or open Spotlight to search the entire device."
                } else {
                    "Android Scoped Storage restricts direct reads in some system folders. Tap + MOUNT SAF to grant persistent access to any folder."
                },
                actionLabel = if (localFilterQuery.isNotBlank()) "CLEAR FILTER" else "+ MOUNT SAF",
                cornerRadius = headerCardRadius,
                pillRadius = pillRadius,
                onAction = {
                    if (localFilterQuery.isNotBlank()) localFilterQuery = ""
                    else safFolderLauncher.launch(null)
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("file_explorer_nodes_list"),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(displayedNodes, key = { it.id }) { node ->
                    val isIndexedInSearch = node.id in indexedEntryIds
                    ExplorerFileRow(
                        node = node,
                        isCircular = isCircular,
                        rowRadius = rowRadius,
                        pillRadius = pillRadius,
                        isIndexedInSearch = isIndexedInSearch,
                        onOpen = {
                            if (node.isDirectory) {
                                if (selectedCategory == FileExplorerCategory.LINKED_SAF && node.treeUri != null && node.documentId != null) {
                                    safStack.add(
                                        SafFolderCrumb(
                                            treeUri = node.treeUri,
                                            documentId = node.documentId,
                                            label = node.name
                                        )
                                    )
                                } else if (node.absolutePath != null) {
                                    currentFsPath = node.absolutePath
                                }
                            } else {
                                UnifiedSearchIndexPlugin.openFileNode(context, node, onShowNotice)
                            }
                        },
                        onInspect = { inspectedNode = node }
                    )
                }
            }
        }
    }

    // Compact File / Folder Details Dialog
    val detailNode = inspectedNode
    if (detailNode != null) {
        ExplorerNodeDetailsDialog(
            node = detailNode,
            isCircular = isCircular,
            isIndexed = detailNode.id in indexedEntryIds,
            onOpen = {
                inspectedNode = null
                if (detailNode.isDirectory) {
                    if (selectedCategory == FileExplorerCategory.LINKED_SAF && detailNode.treeUri != null && detailNode.documentId != null) {
                        safStack.add(SafFolderCrumb(detailNode.treeUri, detailNode.documentId, detailNode.name))
                    } else if (detailNode.absolutePath != null) {
                        currentFsPath = detailNode.absolutePath
                    }
                } else {
                    UnifiedSearchIndexPlugin.openFileNode(context, detailNode, onShowNotice)
                }
            },
            onDismiss = { inspectedNode = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExplorerFileRow(
    node: FileExplorerNode,
    isCircular: Boolean,
    rowRadius: androidx.compose.ui.unit.Dp,
    pillRadius: androidx.compose.ui.unit.Dp,
    isIndexedInSearch: Boolean,
    onOpen: () -> Unit,
    onInspect: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val wellRadius = if (isCircular) 19.dp else 4.dp
    val icon = DeviceFileExplorerEngine.iconForFile(node.isDirectory, node.mimeType, node.name)
    val dateStr = DeviceFileExplorerEngine.formatRelativeDate(node.lastModifiedMillis)

    val subtitleText = remember(node, dateStr) {
        if (node.isDirectory) {
            val countPart = when {
                node.childCount > 0 -> "${node.childCount} items"
                node.childCount == 0 -> "Empty folder"
                else -> "Directory"
            }
            if (dateStr.isNotEmpty()) "$countPart · $dateStr" else countPart
        } else {
            val mimeSize = DeviceFileExplorerEngine.formatMimeAndSize(node.mimeType, node.sizeBytes)
            if (dateStr.isNotEmpty()) "$mimeSize · $dateStr" else mimeSize
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .neuRaised(
                palette = palette,
                cornerRadius = rowRadius,
                elevation = 3.dp,
                ecoMode = ecoMode
            )
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onInspect
            )
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("explorer_node_row_${node.name}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .neuPressed(
                        palette = palette,
                        cornerRadius = wellRadius,
                        ecoMode = ecoMode,
                        accentBorder = if (node.isDirectory) palette.primary.copy(alpha = 0.45f) else palette.secondary.copy(alpha = 0.35f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = node.name,
                    tint = if (node.isDirectory) palette.primary else palette.secondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = node.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isIndexedInSearch) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Indexed in Spotlight Search",
                    tint = palette.primary,
                    modifier = Modifier.size(13.dp)
                )
            }

            Box(
                modifier = Modifier
                    .neuPressed(
                        palette = palette,
                        cornerRadius = pillRadius,
                        ecoMode = ecoMode
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = node.source.badge,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textSecondary
                )
            }

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clickable(onClick = onInspect),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (node.isDirectory) Icons.AutoMirrored.Outlined.KeyboardArrowRight else Icons.Outlined.Info,
                    contentDescription = if (node.isDirectory) "Folder details" else "File details",
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ExplorerNodeDetailsDialog(
    node: FileExplorerNode,
    isCircular: Boolean,
    isIndexed: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    val cardRadius = if (isCircular) 22.dp else 8.dp
    val pillRadius = if (isCircular) 50.dp else 4.dp

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .neuRaised(
                    palette = palette,
                    cornerRadius = cardRadius,
                    elevation = 8.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary.copy(alpha = 0.5f)
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (node.isDirectory) "FOLDER INFO" else "FILE INFO",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primary
                )
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close details",
                    tint = palette.textMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDismiss)
                )
            }

            Text(
                text = node.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neuPressed(palette = palette, cornerRadius = if (isCircular) 14.dp else 6.dp, ecoMode = ecoMode)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                DetailMetaLine("Path", node.absolutePath ?: node.relativePath.ifBlank { node.uri.toString() })
                if (!node.isDirectory) {
                    DetailMetaLine("Size", DeviceFileExplorerEngine.formatBytes(node.sizeBytes).ifBlank { "0 B" })
                    DetailMetaLine("Type", node.mimeType ?: "Unknown")
                } else if (node.childCount >= 0) {
                    DetailMetaLine("Items", "${node.childCount}")
                }
                DetailMetaLine("Source", node.source.badge)
                DetailMetaLine("Spotlight", if (isIndexed) "Indexed in Files Plug-In" else "Not indexed")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .neuRaised(
                            palette = palette,
                            cornerRadius = pillRadius,
                            elevation = 3.dp,
                            ecoMode = ecoMode,
                            accentBorder = palette.primary
                        )
                        .clickable(onClick = onOpen)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (node.isDirectory) "OPEN FOLDER" else "OPEN FILE",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailMetaLine(label: String, value: String) {
    val palette = LocalNeuPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "$label:",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ExplorerEmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    cornerRadius: androidx.compose.ui.unit.Dp,
    pillRadius: androidx.compose.ui.unit.Dp,
    onAction: () -> Unit
) {
    val palette = LocalNeuPalette.current
    val ecoMode = LocalBatteryEcoMode.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .neuPressed(
                palette = palette,
                cornerRadius = cornerRadius,
                ecoMode = ecoMode
            )
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Folder,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(30.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Box(
            modifier = Modifier
                .neuRaised(
                    palette = palette,
                    cornerRadius = pillRadius,
                    elevation = 3.dp,
                    ecoMode = ecoMode,
                    accentBorder = palette.primary.copy(alpha = 0.55f)
                )
                .clickable(onClick = onAction)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = actionLabel,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = palette.primary
            )
        }
    }
}

private fun buildFsBreadcrumbs(
    category: FileExplorerCategory,
    currentPath: String,
    internalRoot: String
): List<PathBreadcrumb> {
    val normalized = currentPath.trimEnd('/').ifEmpty { "/" }
    val crumbs = ArrayList<PathBreadcrumb>()
    if (category == FileExplorerCategory.INTERNAL_STORAGE) {
        crumbs.add(PathBreadcrumb("Internal", internalRoot))
        val suffix = normalized.removePrefix(internalRoot).trim('/')
        if (suffix.isNotEmpty()) {
            var acc = internalRoot
            for (seg in suffix.split('/')) {
                if (seg.isBlank()) continue
                acc = "$acc/$seg"
                crumbs.add(PathBreadcrumb(seg, acc))
            }
        }
    } else {
        crumbs.add(PathBreadcrumb("/", "/"))
        val suffix = normalized.trim('/')
        if (suffix.isNotEmpty()) {
            var acc = ""
            for (seg in suffix.split('/')) {
                if (seg.isBlank()) continue
                acc = "$acc/$seg"
                crumbs.add(PathBreadcrumb(seg, acc))
            }
        }
    }
    return crumbs
}
