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
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.VideoFile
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

enum class SearchEntrySource(val badge: String) {
    PACKAGE_MANAGER_APP("APP"),
    MEDIA_STORE_FILE("MEDIA"),
    SAF_DOCUMENT("SAF")
}

/**
 * Single unified in-memory index entry representing either an installed app from [PackageManager]
 * or a local file from [MediaStore] / Storage Access Framework ([DocumentsContract]).
 * Precomputes [normalizedSearchKey] once during indexing so real-time filtering as text is typed
 * is an O(N) zero-allocation substring check with negligible CPU or battery impact.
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
    val sizeBytes: Long = 0L
)

/**
 * Battery-conscious, modular Unified Search Index Plug-In:
 * - Can be turned ON or OFF at any time (`setPluginEnabled`). When turned OFF, the in-memory index
 *   is immediately cleared to zero entries and no background indexing occurs.
 * - Indexes installed apps via [PackageManager] (`queryIntentActivities`) and files via [MediaStore]
 *   plus user-linked Storage Access Framework (SAF) document trees/files into a single in-memory
 *   `List<UnifiedSearchEntry>`.
 * - Performs indexing once on a background IO coroutine and caches the single in-memory list for
 *   instant real-time filtering as the user types.
 */
object UnifiedSearchIndexPlugin {

    private const val PREFS_NAME = "neu_anki_search_plugin_prefs"
    private const val KEY_PLUGIN_ENABLED = "search_index_plugin_enabled_v1"
    private const val KEY_INCLUDE_FILES = "search_index_include_files_v1"
    private const val KEY_SAF_TREE_URIS = "search_index_saf_tree_uris_v1"
    private const val KEY_SAF_DOC_URIS = "search_index_saf_doc_uris_v1"

    private const val MAX_MEDIASTORE_ITEMS = 120
    private const val MAX_SAF_ITEMS_PER_TREE = 80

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

    /**
     * Enables or disables the Search Index Plug-In.
     * When turned OFF, immediately releases the in-memory index list for zero memory/battery footprint.
     */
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
            onNotice?.invoke("Search Index Plug-In turned OFF (in-memory index released)")
        } else {
            refreshIndexAsync(context, forceRebuild = true)
            onNotice?.invoke("Search Index Plug-In turned ON (indexing apps & files)")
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
            if (enabled) "MediaStore & SAF file indexing enabled"
            else "App-only indexing enabled (MediaStore & SAF paused)"
        )
    }

    /**
     * Persists a Storage Access Framework (SAF) directory tree URI granted by the user via
     * `ActivityResultContracts.OpenDocumentTree` and folds its documents into the unified in-memory index.
     */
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
        onNotice?.invoke("Linked SAF folder into unified search index")
    }

    /**
     * Persists a single Storage Access Framework (SAF) document URI selected via
     * `ActivityResultContracts.OpenDocument` into the unified in-memory index.
     */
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
        val updatedDocs = (existingDocs + docUri.toString()).distinct().takeLast(60)
        prefs.edit().putString(KEY_SAF_DOC_URIS, updatedDocs.joinToString(";")).apply()

        if (_isPluginEnabled.value) {
            refreshIndexAsync(context, forceRebuild = true)
        }
        onNotice?.invoke("Added SAF file to unified search index")
    }

    fun clearLinkedSafSources(context: Context, onNotice: ((String) -> Unit)? = null) {
        _linkedSafTreeUris.value = emptyList()
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SAF_TREE_URIS)
            .remove(KEY_SAF_DOC_URIS)
            .apply()
        if (_isPluginEnabled.value) {
            refreshIndexAsync(context, forceRebuild = true)
        }
        onNotice?.invoke("Cleared linked SAF folders from search index")
    }

    /**
     * Filters the single in-memory index in real-time as text is typed.
     * Uses precomputed lowercase [UnifiedSearchEntry.normalizedSearchKey] for zero-lag filtering.
     */
    fun filterInRealTime(
        entries: List<UnifiedSearchEntry>,
        rawQuery: String
    ): List<UnifiedSearchEntry> {
        val cleaned = rawQuery.trim().lowercase()
        if (cleaned.isEmpty()) return entries
        val tokens = cleaned.split(" ").filter { it.isNotEmpty() }
        return entries
            .filter { entry ->
                tokens.all { token -> entry.normalizedSearchKey.contains(token) }
            }
            .sortedWith(
                compareBy<UnifiedSearchEntry> { entry ->
                    // Prioritize prefix matches on title, then apps before files
                    val titleLower = entry.title.lowercase()
                    when {
                        titleLower == cleaned -> 0
                        titleLower.startsWith(cleaned) -> 1
                        entry.source == SearchEntrySource.PACKAGE_MANAGER_APP -> 2
                        else -> 3
                    }
                }.thenBy { it.title.lowercase() }
            )
    }

    /**
     * Lightweight, single-pass background indexer that queries:
     * 1. [PackageManager] (`queryIntentActivities`) + `DeviceLauncherHelper` for installed apps.
     * 2. [MediaStore] (`MediaStore.Files` / `MediaStore.Downloads`) for accessible media & documents.
     * 3. Storage Access Framework ([DocumentsContract]) for any user-linked SAF folders or documents.
     * Combines all results into a single in-memory list (`_unifiedIndex`).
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
                    val resultList = ArrayList<UnifiedSearchEntry>(180)

                    // 1. PackageManager Installed Apps Query
                    val packageApps = queryInstalledAppsViaPackageManager(appContext)
                    resultList.addAll(packageApps)

                    // 2. MediaStore & Storage Access Framework (SAF) File Queries
                    if (_isFileIndexingEnabled.value) {
                        val mediaStoreEntries = queryMediaStoreFilesLightweight(appContext)
                        resultList.addAll(mediaStoreEntries)

                        val safEntries = queryStorageAccessFrameworkFiles(appContext)
                        resultList.addAll(safEntries)
                    }

                    resultList.distinctBy { it.id }
                }
                _unifiedIndex.value = combined
                indexBuiltOnce = true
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

        // Index all launchable apps resolved via PackageManager / DeviceLauncherHelper
        for (app in launchableApps) {
            if (!seenIds.add(app.id)) continue
            val pkg = app.packageName.orEmpty()
            val normalizedKey = "${app.label.lowercase()} ${app.category.lowercase()} ${pkg.lowercase()}"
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

        // Direct PackageManager queryIntentActivities pass to guarantee any newly installed package is indexed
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

    /**
     * Queries [MediaStore] using a capped, indexed projection (`DISPLAY_NAME`, `MIME_TYPE`, `SIZE`)
     * without requiring broad storage permissions.
     */
    private fun queryMediaStoreFilesLightweight(context: Context): List<UnifiedSearchEntry> {
        val results = ArrayList<UnifiedSearchEntry>()
        val resolver = context.contentResolver

        val collectionUris = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
            }
            add(MediaStore.Files.getContentUri("external"))
        }

        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.SIZE
        )
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
        val seenNames = HashSet<String>()

        for (baseUri in collectionUris) {
            if (results.size >= MAX_MEDIASTORE_ITEMS) break
            try {
                resolver.query(
                    baseUri,
                    projection,
                    null,
                    null,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                    val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                    val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)

                    while (cursor.moveToNext() && results.size < MAX_MEDIASTORE_ITEMS) {
                        val rowId = if (idCol >= 0) cursor.getLong(idCol) else continue
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                        if (displayName.isBlank() || displayName.startsWith(".")) continue
                        if (!seenNames.add(displayName.lowercase())) continue

                        val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                        val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                        val itemUri = Uri.withAppendedPath(baseUri, rowId.toString())

                        results.add(
                            UnifiedSearchEntry(
                                id = "media:$rowId:$displayName",
                                title = displayName,
                                subtitle = "MediaStore · ${formatMimeAndSize(mimeType, sizeBytes)}",
                                source = SearchEntrySource.MEDIA_STORE_FILE,
                                normalizedSearchKey = "${displayName.lowercase()} ${mimeType.orEmpty().lowercase()} mediastore file",
                                icon = iconForMimeType(mimeType, displayName),
                                contentUri = itemUri,
                                mimeType = mimeType,
                                sizeBytes = sizeBytes
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // MediaStore query may return empty if no public/app-owned files exist yet
            }
        }

        // Also index any local Anki package/media files in the app's own workspace directory so file search works out of the box
        try {
            val appFiles = (context.filesDir.listFiles().orEmpty().toList() +
                context.cacheDir.listFiles().orEmpty().toList())
                .filter { it.isFile && !it.name.startsWith(".") }
                .take(30)
            for (file in appFiles) {
                if (!seenNames.add(file.name.lowercase())) continue
                val mime = inferMimeFromExtension(file.name)
                results.add(
                    UnifiedSearchEntry(
                        id = "media:local:${file.name}",
                        title = file.name,
                        subtitle = "MediaStore / Local · ${formatMimeAndSize(mime, file.length())}",
                        source = SearchEntrySource.MEDIA_STORE_FILE,
                        normalizedSearchKey = "${file.name.lowercase()} ${mime.lowercase()} file local",
                        icon = iconForMimeType(mime, file.name),
                        contentUri = Uri.fromFile(file),
                        mimeType = mime,
                        sizeBytes = file.length()
                    )
                )
            }
        } catch (_: Exception) {
        }

        return results
    }

    /**
     * Queries user-linked Storage Access Framework (SAF) directory trees and documents via
     * [DocumentsContract] using lightweight column projections.
     */
    private fun queryStorageAccessFrameworkFiles(context: Context): List<UnifiedSearchEntry> {
        val results = ArrayList<UnifiedSearchEntry>()
        val resolver = context.contentResolver
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        // 1. Query linked SAF directory trees
        for (treeUriStr in _linkedSafTreeUris.value) {
            try {
                val treeUri = Uri.parse(treeUriStr)
                val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)

                var countInTree = 0
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val docIdCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                    while (cursor.moveToNext() && countInTree < MAX_SAF_ITEMS_PER_TREE) {
                        val docId = if (docIdCol >= 0) cursor.getString(docIdCol) else continue
                        val name = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                        if (name.isBlank()) continue
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                        val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                        results.add(
                            UnifiedSearchEntry(
                                id = "saf:$docUri",
                                title = name,
                                subtitle = "SAF · ${formatMimeAndSize(mime, size)}",
                                source = SearchEntrySource.SAF_DOCUMENT,
                                normalizedSearchKey = "${name.lowercase()} ${mime.orEmpty().lowercase()} saf document file",
                                icon = iconForMimeType(mime, name),
                                contentUri = docUri,
                                mimeType = mime,
                                sizeBytes = size
                            )
                        )
                        countInTree++
                    }
                }
            } catch (_: Exception) {
            }
        }

        // 2. Query individually linked SAF document URIs
        val rawDocUris = prefs.getString(KEY_SAF_DOC_URIS, "").orEmpty()
            .split(";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        for (docUriStr in rawDocUris) {
            try {
                val docUri = Uri.parse(docUriStr)
                resolver.query(docUri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                        val name = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else docUri.lastPathSegment.orEmpty()
                        if (name.isNotBlank()) {
                            val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                            val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                            results.add(
                                UnifiedSearchEntry(
                                    id = "saf:$docUri",
                                    title = name,
                                    subtitle = "SAF File · ${formatMimeAndSize(mime, size)}",
                                    source = SearchEntrySource.SAF_DOCUMENT,
                                    normalizedSearchKey = "${name.lowercase()} ${mime.orEmpty().lowercase()} saf document file",
                                    icon = iconForMimeType(mime, name),
                                    contentUri = docUri,
                                    mimeType = mime,
                                    sizeBytes = size
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        return results
    }

    /**
     * Opens any indexed entry: launches the app via [DeviceLauncherHelper] for apps,
     * or opens the document via `Intent.ACTION_VIEW` with `FLAG_GRANT_READ_URI_PERMISSION` for files.
     */
    fun openSearchEntry(
        context: Context,
        entry: UnifiedSearchEntry,
        onNotice: (String) -> Unit
    ) {
        val app = entry.launchableApp
        if (app != null) {
            DeviceLauncherHelper.launchApp(context, app, onNotice)
            return
        }

        val uri = entry.contentUri
        if (uri != null) {
            try {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, entry.mimeType ?: "*/*")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(viewIntent)
                onNotice("Opening ${entry.title}")
                return
            } catch (_: Exception) {
                try {
                    val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(fallbackIntent)
                    onNotice("Opening ${entry.title}")
                    return
                } catch (_: Exception) {
                    onNotice("Indexed file: ${entry.title} (${entry.subtitle})")
                    return
                }
            }
        }
        onNotice("Selected ${entry.title}")
    }

    private fun iconForMimeType(mimeType: String?, fileName: String): ImageVector {
        val lowerMime = mimeType.orEmpty().lowercase()
        val lowerName = fileName.lowercase()
        return when {
            lowerMime == DocumentsContract.Document.MIME_TYPE_DIR -> Icons.Outlined.Folder
            lowerMime.startsWith("image/") || lowerName.endsWith(".png") || lowerName.endsWith(".jpg") -> Icons.Outlined.Image
            lowerMime.startsWith("audio/") || lowerName.endsWith(".mp3") || lowerName.endsWith(".wav") -> Icons.Outlined.AudioFile
            lowerMime.startsWith("video/") || lowerName.endsWith(".mp4") -> Icons.Outlined.VideoFile
            lowerMime.contains("pdf") || lowerName.endsWith(".pdf") || lowerName.endsWith(".txt") || lowerName.endsWith(".md") -> Icons.Outlined.Description
            else -> Icons.Outlined.InsertDriveFile
        }
    }

    private fun inferMimeFromExtension(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".pdf") -> "application/pdf"
            lower.endsWith(".apkg") || lower.endsWith(".colpkg") || lower.endsWith(".zip") -> "application/zip"
            lower.endsWith(".txt") || lower.endsWith(".md") -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    private fun formatMimeAndSize(mimeType: String?, sizeBytes: Long): String {
        val typeLabel = when {
            mimeType == DocumentsContract.Document.MIME_TYPE_DIR -> "Folder"
            mimeType.isNullOrBlank() -> "File"
            else -> mimeType.substringAfterLast("/").uppercase()
        }
        if (sizeBytes <= 0L) return typeLabel
        val kb = sizeBytes / 1024.0
        val sizeStr = if (kb < 1024.0) {
            String.format("%.1f KB", kb)
        } else {
            String.format("%.1f MB", kb / 1024.0)
        }
        return "$typeLabel · $sizeStr"
    }
}
