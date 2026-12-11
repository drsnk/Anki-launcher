package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class SearchEntrySource(val badge: String) {
    PACKAGE_MANAGER_APP("APP"),
    DEVICE_FILE_SYSTEM("FS"),
    MEDIA_STORE_FILE("MEDIA"),
    SAF_DOCUMENT("SAF")
}

enum class FileExplorerCategory(val label: String) {
    INTERNAL_STORAGE("Internal"),
    SYSTEM_ROOT("Root /"),
    LINKED_SAF("SAF Drives"),
    DOWNLOADS("Downloads"),
    DOCUMENTS("Documents"),
    IMAGES("Images"),
    AUDIO("Audio"),
    VIDEO("Video"),
    APP_LOCAL("App Files")
}

/**
 * Represents a directory or file node displayed in the built-in File Explorer.
 * Browsing folders automatically feeds discovered files & folders into [UnifiedSearchIndexPlugin]
 * through the Files Search Plug-In so Spotlight search stays fast and accurate.
 */
data class FileExplorerNode(
    val id: String,
    val name: String,
    val uri: Uri,
    val documentId: String? = null,
    val treeUri: Uri? = null,
    val isDirectory: Boolean = false,
    val mimeType: String? = null,
    val sizeBytes: Long = 0L,
    val lastModifiedMillis: Long = 0L,
    val source: SearchEntrySource = SearchEntrySource.DEVICE_FILE_SYSTEM,
    val relativePath: String = "",
    val absolutePath: String? = null,
    val childCount: Int = -1
)

/**
 * Represents a linked Storage Access Framework (SAF) root folder with a human-readable display name.
 */
data class LinkedSafRoot(
    val uriString: String,
    val displayName: String
)

/**
 * Single unified in-memory Spotlight index entry representing an installed app, device folder,
 * or device file (via FileSystem, MediaStore, or Storage Access Framework).
 */
data class UnifiedSearchEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val source: SearchEntrySource,
    val normalizedSearchKey: String,
    val icon: ImageVector,
    val iconBitmap: ImageBitmap? = null,
    val launchableApp: LaunchableApp? = null,
    val contentUri: Uri? = null,
    val mimeType: String? = null,
    val sizeBytes: Long = 0L,
    val filePath: String? = null,
    val parentDirectoryPath: String? = null,
    val safTreeUriString: String? = null,
    val safDocumentId: String? = null,
    val isDirectory: Boolean = false
)

/**
 * Spotlight-style categorized result model (iOS / macOS Spotlight):
 * Promotes a single highest-relevance [topHit] followed by clean categorized sections.
 */
data class SpotlightSearchResult(
    val topHit: UnifiedSearchEntry? = null,
    val apps: List<UnifiedSearchEntry> = emptyList(),
    val folders: List<UnifiedSearchEntry> = emptyList(),
    val documentsAndFiles: List<UnifiedSearchEntry> = emptyList(),
    val media: List<UnifiedSearchEntry> = emptyList()
) {
    val totalCount: Int
        get() = (if (topHit != null) 1 else 0) + apps.size + folders.size + documentsAndFiles.size + media.size
}

/**
 * Modular Spotlight-Style Search Index & Files Plug-In Orchestrator:
 * - Master Search Plug-In toggle (`setPluginEnabled`) + independent Files Plug-In toggle (`setFileIndexingEnabled`).
 * - Indexes installed apps via [PackageManager] and device-wide files/folders via [DeviceFileExplorerEngine]
 *   (combining direct filesystem trees, MediaStore.Files, and recursive SAF drives) into one fast in-memory list.
 * - Supports live on-demand deep device MediaStore search (`searchDeviceFilesOnDemand`) so users can search for
 *   any file on the device just like Spotlight on iOS or macOS without keeping massive lists in RAM.
 */
object UnifiedSearchIndexPlugin {

    private const val PREFS_NAME = "neu_anki_search_plugin_prefs"
    private const val KEY_PLUGIN_ENABLED = "search_index_plugin_enabled_v1"
    private const val KEY_INCLUDE_FILES = "search_index_include_files_v1"
    private const val KEY_SAF_TREE_URIS = "search_index_saf_tree_uris_v1"
    private const val KEY_SAF_DOC_URIS = "search_index_saf_doc_uris_v1"
    private const val KEY_DISCOVERED_FILE_CACHE = "search_index_discovered_cache_v2"

    private const val MAX_MEDIASTORE_CATEGORY_ITEMS = 250
    private const val MAX_CACHED_DISCOVERED_FILES = 350

    private val pluginScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isPluginEnabled = MutableStateFlow(true)
    val isPluginEnabled: StateFlow<Boolean> = _isPluginEnabled.asStateFlow()

    private val _isFileIndexingEnabled = MutableStateFlow(true)
    val isFileIndexingEnabled: StateFlow<Boolean> = _isFileIndexingEnabled.asStateFlow()

    private val _linkedSafTreeUris = MutableStateFlow<List<String>>(emptyList())
    val linkedSafTreeUris: StateFlow<List<String>> = _linkedSafTreeUris.asStateFlow()

    private val _unifiedIndex = MutableStateFlow<List<UnifiedSearchEntry>>(emptyList())
    val unifiedIndex: StateFlow<List<UnifiedSearchEntry>> = _unifiedIndex.asStateFlow()

    private val _isIndexing = MutableStateFlow(false)
    val isIndexing: StateFlow<Boolean> = _isIndexing.asStateFlow()

    private val _lastIndexedTimestampMillis = MutableStateFlow(0L)
    val lastIndexedTimestampMillis: StateFlow<Long> = _lastIndexedTimestampMillis.asStateFlow()

    @Volatile
    private var prefsLoaded = false

    @Volatile
    private var indexBuiltOnce = false

    fun ensureInitialized(context: Context) {
        if (!prefsLoaded) {
            synchronized(this) {
                if (!prefsLoaded) {
                    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    _isPluginEnabled.value = prefs.getBoolean(KEY_PLUGIN_ENABLED, true)
                    _isFileIndexingEnabled.value = prefs.getBoolean(KEY_INCLUDE_FILES, true)
                    val rawTrees = prefs.getString(KEY_SAF_TREE_URIS, "").orEmpty()
                    _linkedSafTreeUris.value = rawTrees.split(";").map { it.trim() }.filter { it.isNotEmpty() }
                    prefsLoaded = true
                }
            }
        }
        if (_isPluginEnabled.value && !indexBuiltOnce) {
            refreshIndexAsync(context, forceRebuild = false)
        } else if (!_isPluginEnabled.value) {
            _unifiedIndex.value = emptyList()
        }
    }

    fun setPluginEnabled(context: Context, enabled: Boolean, onNotice: ((String) -> Unit)? = null) {
        ensureInitialized(context)
        _isPluginEnabled.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PLUGIN_ENABLED, enabled)
            .apply()

        if (!enabled) {
            indexBuiltOnce = false
            _unifiedIndex.value = emptyList()
            _isIndexing.value = false
            onNotice?.invoke("Spotlight Search Plug-In OFF (index released)")
        } else {
            refreshIndexAsync(context, forceRebuild = true)
            onNotice?.invoke("Spotlight Search Plug-In ON (indexing apps & files)")
        }
    }

    fun setFileIndexingEnabled(context: Context, enabled: Boolean, onNotice: ((String) -> Unit)? = null) {
        ensureInitialized(context)
        _isFileIndexingEnabled.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INCLUDE_FILES, enabled)
            .apply()

        if (_isPluginEnabled.value) {
            refreshIndexAsync(context, forceRebuild = true)
        }
        onNotice?.invoke(
            if (enabled) "Files Plug-In ON · Spotlight searches all device files"
            else "Files Plug-In OFF · Searching apps only"
        )
    }

    fun addSafDirectoryTree(context: Context, treeUri: Uri, onNotice: ((String) -> Unit)? = null) {
        ensureInitialized(context)
        try {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, takeFlags)
        } catch (_: Exception) {
        }

        val uriStr = treeUri.toString()
        val updated = (_linkedSafTreeUris.value + uriStr).distinct()
        _linkedSafTreeUris.value = updated
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SAF_TREE_URIS, updated.joinToString(";"))
            .apply()

        if (_isPluginEnabled.value) {
            refreshIndexAsync(context, forceRebuild = true)
        }
        val label = resolveSafTreeDisplayName(context, treeUri)
        onNotice?.invoke("Mounted \"$label\" in File Explorer & Files Search Plug-In")
    }

    fun removeSafDirectoryTree(context: Context, treeUriStr: String, onNotice: ((String) -> Unit)? = null) {
        ensureInitialized(context)
        val updated = _linkedSafTreeUris.value.filterNot { it == treeUriStr }
        _linkedSafTreeUris.value = updated
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SAF_TREE_URIS, updated.joinToString(";"))
            .apply()

        if (_isPluginEnabled.value) {
            refreshIndexAsync(context, forceRebuild = true)
        }
        onNotice?.invoke("Unmounted SAF drive from index")
    }

    fun addSafDocumentUri(context: Context, docUri: Uri, onNotice: ((String) -> Unit)? = null) {
        ensureInitialized(context)
        try {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(docUri, takeFlags)
        } catch (_: Exception) {
        }

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existingDocs = prefs.getString(KEY_SAF_DOC_URIS, "").orEmpty()
            .split(";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val updatedDocs = (existingDocs + docUri.toString()).distinct().takeLast(80)
        prefs.edit().putString(KEY_SAF_DOC_URIS, updatedDocs.joinToString(";")).apply()

        if (_isPluginEnabled.value) {
            refreshIndexAsync(context, forceRebuild = true)
        }
        onNotice?.invoke("Added file to Spotlight Files Plug-In")
    }

    fun getLinkedSafRoots(context: Context, uriStrings: List<String>): List<LinkedSafRoot> {
        return uriStrings.map { uriStr ->
            val label = try {
                resolveSafTreeDisplayName(context, Uri.parse(uriStr))
            } catch (_: Exception) {
                uriStr.substringAfterLast("/").ifBlank { "Mounted Drive" }
            }
            LinkedSafRoot(uriString = uriStr, displayName = label)
        }
    }

    fun resolveSafTreeDisplayName(context: Context, treeUri: Uri): String {
        return try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            context.contentResolver.query(docUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val col = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val name = if (col >= 0) cursor.getString(col)?.trim().orEmpty() else ""
                    if (name.isNotBlank()) return name
                }
            }
            treeDocId.substringAfter(":").substringAfterLast("/").ifBlank { "Mounted Drive" }
        } catch (_: Exception) {
            treeUri.lastPathSegment?.substringAfter(":")?.substringAfterLast("/")?.ifBlank { "Mounted Drive" } ?: "Mounted Drive"
        }
    }

    /**
     * Browses any system or internal storage directory and folds all discovered files & subfolders
     * straight into the Files Search Plug-In index.
     */
    suspend fun browseSystemDirectory(
        context: Context,
        directoryPath: String,
        showHidden: Boolean = false,
        sortOrder: FileSortOrder = FileSortOrder.NAME
    ): List<FileExplorerNode> {
        val nodes = DeviceFileExplorerEngine.listDirectoryUnified(
            context = context,
            directoryPath = directoryPath,
            showHidden = showHidden,
            sortOrder = sortOrder
        )
        if (_isPluginEnabled.value && _isFileIndexingEnabled.value && nodes.isNotEmpty()) {
            mergeDiscoveredNodesIntoIndex(context, nodes)
        }
        return nodes
    }

    /**
     * Browses children of a SAF directory (`treeUri`, `parentDocumentId`) on [Dispatchers.IO]
     * and folds discovered items into the Files Search Plug-In.
     */
    suspend fun browseSafFolder(
        context: Context,
        treeUri: Uri,
        parentDocumentId: String? = null,
        folderPathLabel: String = "",
        showHidden: Boolean = false,
        sortOrder: FileSortOrder = FileSortOrder.NAME
    ): List<FileExplorerNode> = withContext(Dispatchers.IO) {
        val nodes = ArrayList<FileExplorerNode>()
        try {
            val docId = parentDocumentId ?: DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val childDocId = if (idCol >= 0) cursor.getString(idCol) else continue
                    val name = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                    if (name.isBlank()) continue
                    if (!showHidden && name.startsWith(".")) continue
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val modified = if (modCol >= 0) cursor.getLong(modCol) else 0L
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)

                    nodes.add(
                        FileExplorerNode(
                            id = if (isDir) "safdir:$childUri" else "saf:$childUri",
                            name = name,
                            uri = childUri,
                            documentId = childDocId,
                            treeUri = treeUri,
                            isDirectory = isDir,
                            mimeType = mime,
                            sizeBytes = size,
                            lastModifiedMillis = modified,
                            source = SearchEntrySource.SAF_DOCUMENT,
                            relativePath = folderPathLabel
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }

        val sorted = DeviceFileExplorerEngine.sortNodes(nodes, sortOrder)
        if (_isPluginEnabled.value && _isFileIndexingEnabled.value && sorted.isNotEmpty()) {
            mergeDiscoveredNodesIntoIndex(context, sorted)
        }
        sorted
    }

    /**
     * Browses quick library collections (Downloads, Documents, Images, Audio, Video, App Files).
     */
    suspend fun browseCategoryNodes(
        context: Context,
        category: FileExplorerCategory,
        sortOrder: FileSortOrder = FileSortOrder.DATE_NEWEST
    ): List<FileExplorerNode> = withContext(Dispatchers.IO) {
        val rawNodes = when (category) {
            FileExplorerCategory.APP_LOCAL -> queryAppLocalExplorerNodes(context)
            FileExplorerCategory.DOWNLOADS -> queryMediaStoreCategory(
                context = context,
                collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Files.getContentUri("external")
                },
                categoryLabel = "Downloads"
            )
            FileExplorerCategory.IMAGES -> queryMediaStoreCategory(
                context = context,
                collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                categoryLabel = "Images"
            )
            FileExplorerCategory.AUDIO -> queryMediaStoreCategory(
                context = context,
                collectionUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                categoryLabel = "Audio"
            )
            FileExplorerCategory.VIDEO -> queryMediaStoreCategory(
                context = context,
                collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                categoryLabel = "Video"
            )
            FileExplorerCategory.DOCUMENTS -> queryMediaStoreCategory(
                context = context,
                collectionUri = MediaStore.Files.getContentUri("external"),
                categoryLabel = "Documents",
                documentsOnly = true
            )
            FileExplorerCategory.INTERNAL_STORAGE,
            FileExplorerCategory.SYSTEM_ROOT,
            FileExplorerCategory.LINKED_SAF -> emptyList()
        }

        val sorted = DeviceFileExplorerEngine.sortNodes(rawNodes, sortOrder)
        if (_isPluginEnabled.value && _isFileIndexingEnabled.value && sorted.isNotEmpty()) {
            mergeDiscoveredNodesIntoIndex(context, sorted)
        }
        sorted
    }

    /**
     * Folds [FileExplorerNode] items discovered while browsing into the live Spotlight index
     * and persists a compact cache snapshot for reliable recall across sessions.
     */
    fun mergeDiscoveredNodesIntoIndex(
        context: Context,
        nodes: List<FileExplorerNode>
    ): Int {
        if (!_isPluginEnabled.value || !_isFileIndexingEnabled.value) return 0
        if (nodes.isEmpty()) return 0

        val newEntries = nodes.map { node ->
            val pathLabel = node.relativePath.ifBlank { "Device" }
            val parentDir = when {
                node.isDirectory -> node.absolutePath
                node.absolutePath != null -> File(node.absolutePath).parent
                else -> null
            }
            val subtitle = if (node.isDirectory) {
                "Folder · $pathLabel/${node.name}"
            } else {
                "$pathLabel · ${DeviceFileExplorerEngine.formatMimeAndSize(node.mimeType, node.sizeBytes)}"
            }
            UnifiedSearchEntry(
                id = node.id,
                title = node.name,
                subtitle = subtitle,
                source = node.source,
                normalizedSearchKey = "${node.name.lowercase()} ${pathLabel.lowercase()} ${node.mimeType.orEmpty().lowercase()} ${if (node.isDirectory) "folder directory" else "file"}",
                icon = DeviceFileExplorerEngine.iconForFile(node.isDirectory, node.mimeType, node.name),
                contentUri = node.uri,
                mimeType = node.mimeType,
                sizeBytes = node.sizeBytes,
                filePath = node.absolutePath ?: "$pathLabel/${node.name}",
                parentDirectoryPath = parentDir,
                safTreeUriString = node.treeUri?.toString(),
                safDocumentId = node.documentId,
                isDirectory = node.isDirectory
            )
        }

        val current = _unifiedIndex.value
        val byId = LinkedHashMap<String, UnifiedSearchEntry>(current.size + newEntries.size)
        for (entry in current) {
            byId[entry.id] = entry
        }
        var addedCount = 0
        for (entry in newEntries) {
            if (!byId.containsKey(entry.id)) {
                addedCount++
            }
            byId[entry.id] = entry
        }
        val merged = byId.values.toList()
        _unifiedIndex.value = merged
        _lastIndexedTimestampMillis.value = System.currentTimeMillis()
        persistDiscoveredFileCache(context, merged)
        return addedCount
    }

    /**
     * Live on-demand deep device file search through the Files Plug-In.
     * Ensures Spotlight finds ANY matching file on the device even if it wasn't in the initial bounded scan.
     */
    suspend fun searchDeviceFilesOnDemand(
        context: Context,
        rawQuery: String
    ): List<UnifiedSearchEntry> {
        if (!_isPluginEnabled.value || !_isFileIndexingEnabled.value) return emptyList()
        val liveMatches = DeviceFileExplorerEngine.queryDeviceFilesOnDemand(context, rawQuery, limit = 60)
        if (liveMatches.isNotEmpty()) {
            // Merge live hits into the in-memory index so subsequent keystrokes are instantaneous
            val current = _unifiedIndex.value
            val byId = LinkedHashMap<String, UnifiedSearchEntry>(current.size + liveMatches.size)
            for (e in current) byId[e.id] = e
            var changed = false
            for (hit in liveMatches) {
                if (!byId.containsKey(hit.id)) {
                    byId[hit.id] = hit
                    changed = true
                }
            }
            if (changed) {
                _unifiedIndex.value = byId.values.toList()
            }
        }
        return liveMatches
    }

    /**
     * Scores and groups Spotlight search matches like iOS / macOS Spotlight:
     * Top Hit -> Applications -> Folders -> Documents & Files -> Media.
     */
    fun buildSpotlightResults(
        entries: List<UnifiedSearchEntry>,
        liveFileMatches: List<UnifiedSearchEntry>,
        rawQuery: String
    ): SpotlightSearchResult {
        val cleaned = rawQuery.trim().lowercase()
        if (cleaned.isEmpty()) return SpotlightSearchResult()

        val tokens = cleaned.split(" ").filter { it.isNotEmpty() }
        val combinedMap = LinkedHashMap<String, UnifiedSearchEntry>(entries.size + liveFileMatches.size)
        for (entry in entries) combinedMap[entry.id] = entry
        for (live in liveFileMatches) combinedMap.putIfAbsent(live.id, live)

        val scored = combinedMap.values.mapNotNull { entry ->
            if (!tokens.all { token -> entry.normalizedSearchKey.contains(token) }) {
                return@mapNotNull null
            }
            val score = computeSpotlightScore(entry, cleaned, tokens)
            entry to score
        }.sortedWith(
            compareBy<Pair<UnifiedSearchEntry, Int>> { it.second }
                .thenBy { it.first.title.lowercase() }
        )

        if (scored.isEmpty()) return SpotlightSearchResult()

        val topHit = scored.first().first
        val remaining = scored.drop(1).map { it.first }

        val apps = ArrayList<UnifiedSearchEntry>()
        val folders = ArrayList<UnifiedSearchEntry>()
        val docs = ArrayList<UnifiedSearchEntry>()
        val media = ArrayList<UnifiedSearchEntry>()

        for (entry in remaining) {
            when {
                entry.source == SearchEntrySource.PACKAGE_MANAGER_APP -> apps.add(entry)
                entry.isDirectory -> folders.add(entry)
                isMediaEntry(entry) -> media.add(entry)
                else -> docs.add(entry)
            }
        }

        return SpotlightSearchResult(
            topHit = topHit,
            apps = apps,
            folders = folders,
            documentsAndFiles = docs,
            media = media
        )
    }

    private fun computeSpotlightScore(
        entry: UnifiedSearchEntry,
        cleanedQuery: String,
        tokens: List<String>
    ): Int {
        val titleLower = entry.title.lowercase()
        val titleWithoutExt = titleLower.substringBeforeLast('.')
        val ext = titleLower.substringAfterLast('.', "")
        val isApp = entry.source == SearchEntrySource.PACKAGE_MANAGER_APP

        return when {
            titleLower == cleanedQuery || titleWithoutExt == cleanedQuery -> if (isApp) 0 else 1
            titleLower.startsWith(cleanedQuery) -> if (isApp) 2 else 3
            tokens.all { token -> titleLower.split(" ", "_", "-", ".").any { word -> word.startsWith(token) } } -> if (isApp) 4 else 5
            titleLower.contains(cleanedQuery) -> if (isApp) 6 else 7
            ext.isNotEmpty() && ext == cleanedQuery -> 8
            entry.isDirectory && titleLower.contains(cleanedQuery) -> 9
            else -> if (isApp) 10 else 11
        }
    }

    private fun isMediaEntry(entry: UnifiedSearchEntry): Boolean {
        val mime = entry.mimeType.orEmpty().lowercase()
        val ext = entry.title.substringAfterLast('.', "").lowercase()
        return mime.startsWith("image/") ||
            mime.startsWith("audio/") ||
            mime.startsWith("video/") ||
            ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "mp3", "wav", "ogg", "m4a", "flac", "mp4", "mkv", "mov", "webm")
    }

    /**
     * Flat filtered list helper (used by Icons grid mode and quick counts).
     */
    fun filterInRealTime(
        entries: List<UnifiedSearchEntry>,
        rawQuery: String
    ): List<UnifiedSearchEntry> {
        val cleaned = rawQuery.trim().lowercase()
        if (cleaned.isEmpty()) return entries
        val tokens = cleaned.split(" ").filter { it.isNotEmpty() }
        return entries
            .filter { entry -> tokens.all { token -> entry.normalizedSearchKey.contains(token) } }
            .sortedWith(
                compareBy<UnifiedSearchEntry> { computeSpotlightScore(it, cleaned, tokens) }
                    .thenBy { it.title.lowercase() }
            )
    }

    /**
     * Single-pass background indexer that combines:
     * 1. Apps Plug-In (`PackageManager`)
     * 2. Files Plug-In (`DeviceFileExplorerEngine.scanAllDeviceFilesForSearchPlugin` + Explorer cache)
     */
    fun refreshIndexAsync(context: Context, forceRebuild: Boolean = false) {
        if (!_isPluginEnabled.value) {
            _unifiedIndex.value = emptyList()
            return
        }
        if (indexBuiltOnce && !forceRebuild && _unifiedIndex.value.isNotEmpty()) {
            return
        }
        val appContext = context.applicationContext
        pluginScope.launch {
            _isIndexing.value = true
            try {
                val combined = withContext(Dispatchers.IO) {
                    val resultList = ArrayList<UnifiedSearchEntry>(420)

                    // 1. PackageManager Installed Apps Plug-In
                    resultList.addAll(queryInstalledAppsViaPackageManager(appContext))

                    // 2. Device Files Plug-In (Internal Storage FS + MediaStore.Files + Recursive SAF + Cache)
                    if (_isFileIndexingEnabled.value) {
                        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        val safDocs = prefs.getString(KEY_SAF_DOC_URIS, "").orEmpty()
                            .split(";")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }

                        resultList.addAll(
                            DeviceFileExplorerEngine.scanAllDeviceFilesForSearchPlugin(
                                context = appContext,
                                linkedSafTreeUris = _linkedSafTreeUris.value,
                                linkedSafDocUris = safDocs
                            )
                        )
                        resultList.addAll(loadDiscoveredFileCache(appContext))
                    }

                    resultList.distinctBy { it.id }
                }
                _unifiedIndex.value = combined
                _lastIndexedTimestampMillis.value = System.currentTimeMillis()
                indexBuiltOnce = true
                if (_isFileIndexingEnabled.value) {
                    persistDiscoveredFileCache(appContext, combined)
                }
            } catch (_: Exception) {
            } finally {
                _isIndexing.value = false
            }
        }
    }

    private fun queryInstalledAppsViaPackageManager(context: Context): List<UnifiedSearchEntry> {
        val pm = context.packageManager
        val launchableApps = DeviceLauncherHelper.loadLaunchableApps(context)
        val entries = ArrayList<UnifiedSearchEntry>(launchableApps.size + 8)
        val seenIds = HashSet<String>()

        for (app in launchableApps) {
            if (!seenIds.add(app.id)) continue
            val pkg = app.packageName.orEmpty()
            val normalizedKey = "${app.label.lowercase()} ${app.category.lowercase()} ${pkg.lowercase()} app"
            entries.add(
                UnifiedSearchEntry(
                    id = "app:${app.id}",
                    title = app.label,
                    subtitle = "${app.category} · ${pkg.ifBlank { "System Shortcut" }}",
                    source = SearchEntrySource.PACKAGE_MANAGER_APP,
                    normalizedSearchKey = normalizedKey,
                    icon = app.icon,
                    iconBitmap = app.iconBitmap,
                    launchableApp = app
                )
            )
        }

        try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
            for (info in resolveInfos) {
                val actInfo = info.activityInfo ?: continue
                val pkg = actInfo.packageName ?: continue
                if (pkg == context.packageName) continue
                val appId = "pkg.$pkg"
                if (!seenIds.add(appId)) continue

                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isBlank()) continue
                val launchIntent = pm.getLaunchIntentForPackage(pkg) ?: Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val syntheticApp = LaunchableApp(
                    id = appId,
                    label = label,
                    category = "Installed App",
                    packageName = pkg,
                    icon = Icons.Outlined.Android,
                    fallbackIntent = launchIntent
                )
                entries.add(
                    UnifiedSearchEntry(
                        id = "app:$appId",
                        title = label,
                        subtitle = "Installed App · $pkg",
                        source = SearchEntrySource.PACKAGE_MANAGER_APP,
                        normalizedSearchKey = "${label.lowercase()} installed app ${pkg.lowercase()}",
                        icon = Icons.Outlined.Android,
                        launchableApp = syntheticApp
                    )
                )
            }
        } catch (_: Exception) {
        }

        return entries.sortedBy { it.title.lowercase() }
    }

    private fun queryMediaStoreCategory(
        context: Context,
        collectionUri: Uri,
        categoryLabel: String,
        documentsOnly: Boolean = false
    ): List<FileExplorerNode> {
        val nodes = ArrayList<FileExplorerNode>()
        val resolver = context.contentResolver
        val internalRoot = DeviceFileExplorerEngine.getInternalStorageRootPath().trimEnd('/')
        val hasRelPath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val projection = if (hasRelPath) {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.RELATIVE_PATH
            )
        } else {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED
            )
        }
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        val seenKeys = HashSet<String>()

        try {
            resolver.query(collectionUri, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val modCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val relCol = if (hasRelPath) cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1

                while (cursor.moveToNext() && nodes.size < MAX_MEDIASTORE_CATEGORY_ITEMS) {
                    val rowId = if (idCol >= 0) cursor.getLong(idCol) else continue
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                    if (displayName.isBlank() || displayName.startsWith(".")) continue
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else DeviceFileExplorerEngine.inferMimeFromExtension(displayName)
                    if (documentsOnly && !isDocumentMimeOrExtension(mimeType, displayName)) continue
                    val relPath = if (relCol >= 0) cursor.getString(relCol).orEmpty().trim('/') else categoryLabel
                    if (!seenKeys.add("${relPath.lowercase()}/${displayName.lowercase()}")) continue

                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val modifiedMillis = if (modCol >= 0) cursor.getLong(modCol) * 1000L else 0L
                    val itemUri = Uri.withAppendedPath(collectionUri, rowId.toString())
                    val absPath = if (relPath.isBlank() || relPath == categoryLabel) {
                        "$internalRoot/$displayName"
                    } else {
                        "$internalRoot/$relPath/$displayName"
                    }

                    nodes.add(
                        FileExplorerNode(
                            id = "media:$rowId:$displayName",
                            name = displayName,
                            uri = itemUri,
                            isDirectory = false,
                            mimeType = mimeType,
                            sizeBytes = sizeBytes,
                            lastModifiedMillis = modifiedMillis,
                            source = SearchEntrySource.MEDIA_STORE_FILE,
                            relativePath = relPath.ifBlank { categoryLabel },
                            absolutePath = absPath
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return nodes
    }

    private fun queryAppLocalExplorerNodes(context: Context): List<FileExplorerNode> {
        val nodes = ArrayList<FileExplorerNode>()
        val seen = HashSet<String>()
        val roots = listOfNotNull(
            "App Files" to context.filesDir,
            context.getExternalFilesDir(null)?.let { "External App" to it },
            "Cache" to context.cacheDir
        )
        for ((folderLabel, dir) in roots) {
            try {
                dir.walkTopDown().maxDepth(3).filter { it.isFile && !it.name.startsWith(".") }.take(80).forEach { file: File ->
                    if (!seen.add(file.absolutePath)) return@forEach
                    val mime = DeviceFileExplorerEngine.inferMimeFromExtension(file.name)
                    nodes.add(
                        FileExplorerNode(
                            id = "fs:${file.absolutePath}",
                            name = file.name,
                            uri = Uri.fromFile(file),
                            isDirectory = false,
                            mimeType = mime,
                            sizeBytes = file.length(),
                            lastModifiedMillis = file.lastModified(),
                            source = SearchEntrySource.DEVICE_FILE_SYSTEM,
                            relativePath = folderLabel,
                            absolutePath = file.absolutePath
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }
        return nodes.sortedByDescending { it.lastModifiedMillis }
    }

    private fun isDocumentMimeOrExtension(mimeType: String?, fileName: String): Boolean {
        val lowerMime = mimeType.orEmpty().lowercase()
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return lowerMime.startsWith("text/") ||
            lowerMime.contains("pdf") ||
            lowerMime.contains("document") ||
            lowerMime.contains("spreadsheet") ||
            lowerMime.contains("presentation") ||
            lowerMime.contains("zip") ||
            ext in setOf("pdf", "txt", "md", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "apkg", "colpkg", "epub", "zip", "apk")
    }

    private fun persistDiscoveredFileCache(context: Context, entries: List<UnifiedSearchEntry>) {
        try {
            val fileEntries = entries
                .filter { it.source != SearchEntrySource.PACKAGE_MANAGER_APP && it.contentUri != null }
                .take(MAX_CACHED_DISCOVERED_FILES)
            val serialized = fileEntries.joinToString("\n") { e ->
                listOf(
                    e.id.replace("|", "_").replace("\n", ""),
                    e.title.replace("|", "_").replace("\n", ""),
                    e.subtitle.replace("|", "_").replace("\n", ""),
                    e.source.name,
                    e.contentUri.toString().replace("|", "").replace("\n", ""),
                    (e.mimeType ?: "").replace("|", "").replace("\n", ""),
                    e.sizeBytes.toString(),
                    (e.filePath ?: "").replace("|", "").replace("\n", ""),
                    (e.parentDirectoryPath ?: "").replace("|", "").replace("\n", ""),
                    if (e.isDirectory) "1" else "0"
                ).joinToString("|")
            }
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_DISCOVERED_FILE_CACHE, serialized)
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun loadDiscoveredFileCache(context: Context): List<UnifiedSearchEntry> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DISCOVERED_FILE_CACHE, "")
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        val entries = ArrayList<UnifiedSearchEntry>()
        for (line in raw.lineSequence()) {
            val parts = line.split("|")
            if (parts.size < 10) continue
            try {
                val id = parts[0]
                val title = parts[1]
                val subtitle = parts[2]
                val source = SearchEntrySource.valueOf(parts[3])
                val uri = Uri.parse(parts[4])
                val mime = parts[5].ifBlank { null }
                val size = parts[6].toLongOrNull() ?: 0L
                val filePath = parts[7].ifBlank { null }
                val parentDir = parts[8].ifBlank { null }
                val isDir = parts[9] == "1"
                entries.add(
                    UnifiedSearchEntry(
                        id = id,
                        title = title,
                        subtitle = subtitle,
                        source = source,
                        normalizedSearchKey = "${title.lowercase()} ${subtitle.lowercase()} ${mime.orEmpty().lowercase()} ${if (isDir) "folder" else "file"}",
                        icon = if (isDir) Icons.Outlined.Folder else DeviceFileExplorerEngine.iconForFile(false, mime, title),
                        contentUri = uri,
                        mimeType = mime,
                        sizeBytes = size,
                        filePath = filePath,
                        parentDirectoryPath = parentDir,
                        isDirectory = isDir
                    )
                )
            } catch (_: Exception) {
            }
        }
        return entries
    }

    fun openSearchEntry(
        context: Context,
        entry: UnifiedSearchEntry,
        onNotice: (String) -> Unit
    ) {
        if (entry.source == SearchEntrySource.PACKAGE_MANAGER_APP && entry.launchableApp != null) {
            DeviceLauncherHelper.launchApp(context, entry.launchableApp, onNotice)
            return
        }
        DeviceFileExplorerEngine.openFileSafely(
            context = context,
            uri = entry.contentUri,
            absolutePath = entry.filePath,
            mimeType = entry.mimeType,
            displayName = entry.title,
            onNotice = onNotice
        )
    }

    fun openFileNode(
        context: Context,
        node: FileExplorerNode,
        onNotice: (String) -> Unit
    ) {
        DeviceFileExplorerEngine.openFileSafely(
            context = context,
            uri = node.uri,
            absolutePath = node.absolutePath,
            mimeType = node.mimeType,
            displayName = node.name,
            onNotice = onNotice
        )
    }

    fun iconForMimeType(mimeType: String?, fileName: String): ImageVector {
        return DeviceFileExplorerEngine.iconForFile(false, mimeType, fileName)
    }

    fun formatMimeAndSize(mimeType: String?, sizeBytes: Long): String {
        return DeviceFileExplorerEngine.formatMimeAndSize(mimeType, sizeBytes)
    }
}
