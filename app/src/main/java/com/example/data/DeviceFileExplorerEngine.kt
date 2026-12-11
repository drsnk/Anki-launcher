package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FileSortOrder(val label: String) {
    NAME("Name"),
    DATE_NEWEST("Newest"),
    SIZE_LARGEST("Size"),
    TYPE("Type")
}

data class StorageVolumeStats(
    val rootPath: String,
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long,
    val usedFraction: Float
)

/**
 * Full-featured, Play-Policy-Compliant Android Device File Explorer & Files Search Plug-In Engine:
 * - Browses the full device directory hierarchy (`/storage/emulated/0`, system root `/`, app workspace,
 *   and linked Storage Access Framework trees) by combining direct `java.io.File` directory inspection
 *   with `MediaStore.Files` (`RELATIVE_PATH`) entries and persistent SAF directory trees—requiring zero
 *   restricted storage permissions.
 * - Powers the launcher's modular Files Plug-In for Spotlight-style device-wide file & folder search.
 * - Opens local files safely through `FileProvider` content URIs (`Intent.ACTION_VIEW`).
 */
object DeviceFileExplorerEngine {

    private const val MAX_MEDIASTORE_INDEX_SCAN = 600
    private const val MAX_FS_INDEX_SCAN = 350
    private const val MAX_FS_RECURSION_DEPTH = 4
    private const val MAX_SAF_ITEMS_PER_TREE = 220
    private const val MAX_SAF_RECURSION_DEPTH = 4

    fun getInternalStorageRootPath(): String {
        return try {
            Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
        } catch (_: Exception) {
            "/storage/emulated/0"
        }
    }

    fun readInternalStorageStats(): StorageVolumeStats {
        val rootPath = getInternalStorageRootPath()
        return try {
            val target = File(rootPath).takeIf { it.exists() } ?: Environment.getDataDirectory()
            val stat = StatFs(target.absolutePath)
            val total = stat.totalBytes.coerceAtLeast(1L)
            val free = stat.availableBytes.coerceIn(0L, total)
            val used = (total - free).coerceAtLeast(0L)
            StorageVolumeStats(
                rootPath = rootPath,
                totalBytes = total,
                freeBytes = free,
                usedBytes = used,
                usedFraction = (used.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            )
        } catch (_: Exception) {
            StorageVolumeStats(
                rootPath = rootPath,
                totalBytes = 0L,
                freeBytes = 0L,
                usedBytes = 0L,
                usedFraction = 0f
            )
        }
    }

    /**
     * Lists all directories and files at [directoryPath] just like a normal Android File Explorer:
     * 1. Reads real `java.io.File.listFiles()` children (folders, subfolders, readable system & storage files).
     * 2. If [directoryPath] is inside Internal Storage (`/storage/emulated/0`), also merges matching
     *    `MediaStore.Files` items and virtual subfolders from `RELATIVE_PATH` so Scoped Storage files
     *    appear right in their real folders without needing broad storage permissions.
     */
    suspend fun listDirectoryUnified(
        context: Context,
        directoryPath: String,
        showHidden: Boolean = false,
        sortOrder: FileSortOrder = FileSortOrder.NAME
    ): List<FileExplorerNode> = withContext(Dispatchers.IO) {
        val normalizedDir = directoryPath.trimEnd('/').ifEmpty { "/" }
        val internalRoot = getInternalStorageRootPath().trimEnd('/')
        val byName = LinkedHashMap<String, FileExplorerNode>()

        // 1. Direct filesystem directory listing
        try {
            val dir = File(normalizedDir)
            val children = dir.listFiles()
            if (children != null) {
                for (child in children) {
                    val name = child.name
                    if (name.isBlank()) continue
                    if (!showHidden && name.startsWith(".")) continue
                    val isDir = child.isDirectory
                    val childCount = if (isDir) {
                        try {
                            child.listFiles()?.count { showHidden || !it.name.startsWith(".") } ?: -1
                        } catch (_: Exception) {
                            -1
                        }
                    } else {
                        -1
                    }
                    val mime = if (isDir) DocumentsContract.Document.MIME_TYPE_DIR else inferMimeFromExtension(name)
                    val path = child.absolutePath
                    val key = "${if (isDir) "d" else "f"}:${name.lowercase()}"
                    byName[key] = FileExplorerNode(
                        id = if (isDir) "dir:$path" else "fs:$path",
                        name = name,
                        uri = Uri.fromFile(child),
                        isDirectory = isDir,
                        mimeType = mime,
                        sizeBytes = if (isDir) 0L else child.length(),
                        lastModifiedMillis = child.lastModified(),
                        source = SearchEntrySource.DEVICE_FILE_SYSTEM,
                        relativePath = toDisplayRelativePath(normalizedDir, internalRoot),
                        absolutePath = path,
                        childCount = childCount
                    )
                }
            }
        } catch (_: Exception) {
        }

        // 2. Merge MediaStore.Files entries belonging to this folder (and its direct subfolders)
        if (normalizedDir == internalRoot || normalizedDir.startsWith("$internalRoot/")) {
            val relPrefix = if (normalizedDir == internalRoot) {
                ""
            } else {
                normalizedDir.removePrefix("$internalRoot/").trim('/') + "/"
            }
            val mediaNodes = queryMediaStoreForRelativeDirectory(
                context = context,
                internalRoot = internalRoot,
                relativePrefix = relPrefix,
                showHidden = showHidden
            )
            for (node in mediaNodes) {
                val key = "${if (node.isDirectory) "d" else "f"}:${node.name.lowercase()}"
                val existing = byName[key]
                if (existing == null) {
                    byName[key] = node
                } else if (!node.isDirectory && existing.source == SearchEntrySource.DEVICE_FILE_SYSTEM) {
                    // Prefer MediaStore content:// URI for guaranteed zero-permission opening while preserving path
                    byName[key] = node.copy(
                        absolutePath = existing.absolutePath,
                        lastModifiedMillis = maxOf(existing.lastModifiedMillis, node.lastModifiedMillis),
                        sizeBytes = if (node.sizeBytes > 0L) node.sizeBytes else existing.sizeBytes
                    )
                } else if (node.isDirectory && existing.isDirectory && existing.childCount <= 0 && node.childCount > 0) {
                    byName[key] = existing.copy(childCount = node.childCount)
                }
            }
        }

        sortNodes(byName.values.toList(), sortOrder)
    }

    /**
     * Queries Android's system-wide `MediaStore.Files` table for items located inside [relativePrefix]
     * and synthesizes immediate child folders if Scoped Storage hides them from `File.listFiles()`.
     */
    private fun queryMediaStoreForRelativeDirectory(
        context: Context,
        internalRoot: String,
        relativePrefix: String,
        showHidden: Boolean
    ): List<FileExplorerNode> {
        val result = ArrayList<FileExplorerNode>()
        val subfolderCounts = HashMap<String, Int>()
        val filesUri = MediaStore.Files.getContentUri("external")

        val hasRelativePathCol = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val projection = if (hasRelativePathCol) {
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

        val selection: String?
        val selectionArgs: Array<String>?
        if (hasRelativePathCol && relativePrefix.isNotEmpty()) {
            selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            selectionArgs = arrayOf("$relativePrefix%")
        } else {
            selection = null
            selectionArgs = null
        }

        try {
            context.contentResolver.query(
                filesUri,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val modCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val relCol = if (hasRelativePathCol) cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1

                var scanned = 0
                while (cursor.moveToNext() && scanned < 800) {
                    scanned++
                    val rowId = if (idCol >= 0) cursor.getLong(idCol) else continue
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                    if (displayName.isBlank()) continue
                    if (!showHidden && displayName.startsWith(".")) continue

                    val rawRel = if (relCol >= 0) cursor.getString(relCol).orEmpty().trimStart('/') else ""
                    val normalizedRel = if (rawRel.isEmpty()) "" else rawRel.trimEnd('/') + "/"

                    if (normalizedRel.equals(relativePrefix, ignoreCase = true)) {
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else inferMimeFromExtension(displayName)
                        val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                        val modified = if (modCol >= 0) cursor.getLong(modCol) * 1000L else 0L
                        val itemUri = Uri.withAppendedPath(filesUri, rowId.toString())
                        val absPath = if (relativePrefix.isEmpty()) {
                            "$internalRoot/$displayName"
                        } else {
                            "$internalRoot/${relativePrefix.trimEnd('/')}/$displayName"
                        }
                        result.add(
                            FileExplorerNode(
                                id = "media:$rowId:$displayName",
                                name = displayName,
                                uri = itemUri,
                                isDirectory = false,
                                mimeType = mime,
                                sizeBytes = size,
                                lastModifiedMillis = modified,
                                source = SearchEntrySource.MEDIA_STORE_FILE,
                                relativePath = relativePrefix.trimEnd('/').ifEmpty { "Internal Storage" },
                                absolutePath = absPath
                            )
                        )
                    } else if (relativePrefix.isEmpty() || normalizedRel.startsWith(relativePrefix, ignoreCase = true)) {
                        val remainder = normalizedRel.drop(relativePrefix.length)
                        val nextFolder = remainder.substringBefore('/').trim()
                        if (nextFolder.isNotBlank() && (showHidden || !nextFolder.startsWith("."))) {
                            subfolderCounts[nextFolder] = (subfolderCounts[nextFolder] ?: 0) + 1
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        for ((folderName, count) in subfolderCounts) {
            val folderAbsPath = if (relativePrefix.isEmpty()) {
                "$internalRoot/$folderName"
            } else {
                "$internalRoot/${relativePrefix.trimEnd('/')}/$folderName"
            }
            result.add(
                FileExplorerNode(
                    id = "dir:$folderAbsPath",
                    name = folderName,
                    uri = Uri.fromFile(File(folderAbsPath)),
                    isDirectory = true,
                    mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                    sizeBytes = 0L,
                    lastModifiedMillis = try { File(folderAbsPath).lastModified() } catch (_: Exception) { 0L },
                    source = SearchEntrySource.DEVICE_FILE_SYSTEM,
                    relativePath = relativePrefix.trimEnd('/').ifEmpty { "Internal Storage" },
                    absolutePath = folderAbsPath,
                    childCount = count
                )
            )
        }

        return result
    }

    /**
     * Live on-demand Spotlight deep search across the entire device's `MediaStore.Files` database
     * and readable Internal Storage top folders. Parameterized SQL `LIKE` query keeps RAM and battery
     * tiny even on devices with tens of thousands of files.
     */
    suspend fun queryDeviceFilesOnDemand(
        context: Context,
        rawQuery: String,
        limit: Int = 60
    ): List<UnifiedSearchEntry> = withContext(Dispatchers.IO) {
        val cleaned = rawQuery.trim()
        if (cleaned.length < 2) return@withContext emptyList()

        val results = ArrayList<UnifiedSearchEntry>()
        val seenKeys = HashSet<String>()
        val internalRoot = getInternalStorageRootPath().trimEnd('/')
        val filesUri = MediaStore.Files.getContentUri("external")
        val hasRelativePath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        val projection = if (hasRelativePath) {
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

        val likeArg = "%$cleaned%"
        val selection = if (hasRelativePath) {
            "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        } else {
            "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
        }
        val selectionArgs = if (hasRelativePath) arrayOf(likeArg, likeArg) else arrayOf(likeArg)

        try {
            context.contentResolver.query(
                filesUri,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val relCol = if (hasRelativePath) cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1

                while (cursor.moveToNext() && results.size < limit) {
                    val rowId = if (idCol >= 0) cursor.getLong(idCol) else continue
                    val name = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                    if (name.isBlank() || name.startsWith(".")) continue
                    val relPath = if (relCol >= 0) cursor.getString(relCol).orEmpty().trim('/') else "Device"
                    val dedupKey = "${relPath.lowercase()}/${name.lowercase()}"
                    if (!seenKeys.add(dedupKey)) continue

                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else inferMimeFromExtension(name)
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val itemUri = Uri.withAppendedPath(filesUri, rowId.toString())
                    val parentAbsPath = if (relPath.isBlank() || relPath == "Device") {
                        internalRoot
                    } else {
                        "$internalRoot/$relPath"
                    }

                    results.add(
                        UnifiedSearchEntry(
                            id = "media:$rowId:$name",
                            title = name,
                            subtitle = "$relPath · ${formatMimeAndSize(mime, size)}",
                            source = SearchEntrySource.MEDIA_STORE_FILE,
                            normalizedSearchKey = "${name.lowercase()} ${relPath.lowercase()} ${mime.orEmpty().lowercase()} file",
                            icon = iconForFile(false, mime, name),
                            contentUri = itemUri,
                            mimeType = mime,
                            sizeBytes = size,
                            filePath = "$parentAbsPath/$name",
                            parentDirectoryPath = parentAbsPath,
                            isDirectory = false
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }

        results
    }

    /**
     * Master Files Search Plug-In Indexer:
     * Combines (1) Device-wide `MediaStore.Files` + folder discovery, (2) Readable Internal Storage
     * filesystem tree (`File` walk bounded to 4 levels), (3) App Workspace files, and (4) Recursive
     * user-linked SAF trees into a fast in-memory Spotlight index list.
     */
    fun scanAllDeviceFilesForSearchPlugin(
        context: Context,
        linkedSafTreeUris: List<String>,
        linkedSafDocUris: List<String>
    ): List<UnifiedSearchEntry> {
        val entries = ArrayList<UnifiedSearchEntry>(320)
        val seenIds = HashSet<String>()
        val seenFolders = HashSet<String>()
        val internalRoot = getInternalStorageRootPath().trimEnd('/')

        fun addUnique(entry: UnifiedSearchEntry) {
            if (seenIds.add(entry.id)) {
                entries.add(entry)
            }
        }

        // 1. Device-wide MediaStore.Files scan (all folders across shared storage)
        val filesUri = MediaStore.Files.getContentUri("external")
        val hasRelativePath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val projection = if (hasRelativePath) {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.RELATIVE_PATH
            )
        } else {
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.SIZE
            )
        }
        try {
            context.contentResolver.query(
                filesUri,
                projection,
                null,
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val relCol = if (hasRelativePath) cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1

                var count = 0
                while (cursor.moveToNext() && count < MAX_MEDIASTORE_INDEX_SCAN) {
                    val rowId = if (idCol >= 0) cursor.getLong(idCol) else continue
                    val name = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                    if (name.isBlank() || name.startsWith(".")) continue
                    val relPath = if (relCol >= 0) cursor.getString(relCol).orEmpty().trim('/') else ""
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else inferMimeFromExtension(name)
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val itemUri = Uri.withAppendedPath(filesUri, rowId.toString())
                    val parentDir = if (relPath.isBlank()) internalRoot else "$internalRoot/$relPath"
                    val displayRel = relPath.ifBlank { "Internal Storage" }

                    addUnique(
                        UnifiedSearchEntry(
                            id = "media:$rowId:$name",
                            title = name,
                            subtitle = "$displayRel · ${formatMimeAndSize(mime, size)}",
                            source = SearchEntrySource.MEDIA_STORE_FILE,
                            normalizedSearchKey = "${name.lowercase()} ${displayRel.lowercase()} ${mime.orEmpty().lowercase()} file",
                            icon = iconForFile(false, mime, name),
                            contentUri = itemUri,
                            mimeType = mime,
                            sizeBytes = size,
                            filePath = "$parentDir/$name",
                            parentDirectoryPath = parentDir,
                            isDirectory = false
                        )
                    )
                    count++

                    // Also register the containing folder so users can search for folders (e.g. "Download", "DCIM", "Camera")
                    if (relPath.isNotBlank() && seenFolders.add(parentDir.lowercase())) {
                        val folderName = relPath.substringAfterLast('/')
                        addUnique(
                            UnifiedSearchEntry(
                                id = "dir:$parentDir",
                                title = folderName,
                                subtitle = "Folder · $relPath",
                                source = SearchEntrySource.DEVICE_FILE_SYSTEM,
                                normalizedSearchKey = "${folderName.lowercase()} ${relPath.lowercase()} folder directory",
                                icon = Icons.Outlined.Folder,
                                contentUri = Uri.fromFile(File(parentDir)),
                                mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                                filePath = parentDir,
                                parentDirectoryPath = parentDir,
                                isDirectory = true
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }

        // 2. Bounded direct filesystem BFS over Internal Storage (/storage/emulated/0) + App Storage
        val fsRoots = listOfNotNull(
            File(internalRoot).takeIf { it.exists() && it.isDirectory },
            context.filesDir,
            context.getExternalFilesDir(null)
        )
        var fsCount = 0
        for (root in fsRoots) {
            if (fsCount >= MAX_FS_INDEX_SCAN) break
            val queue = ArrayDeque<Pair<File, Int>>()
            queue.add(root to 0)
            while (queue.isNotEmpty() && fsCount < MAX_FS_INDEX_SCAN) {
                val (currentDir, depth) = queue.removeFirst()
                val children = try {
                    currentDir.listFiles()
                } catch (_: Exception) {
                    null
                } ?: continue

                for (child in children) {
                    if (fsCount >= MAX_FS_INDEX_SCAN) break
                    val name = child.name
                    if (name.isBlank() || name.startsWith(".")) continue
                    val abs = child.absolutePath
                    // Skip noisy Android app cache/obb sandboxes during background indexing
                    if (abs.contains("/Android/data") || abs.contains("/Android/obb")) continue

                    val relDisplay = toDisplayRelativePath(currentDir.absolutePath, internalRoot)
                    if (child.isDirectory) {
                        if (seenFolders.add(abs.lowercase())) {
                            addUnique(
                                UnifiedSearchEntry(
                                    id = "dir:$abs",
                                    title = name,
                                    subtitle = "Folder · $relDisplay/$name",
                                    source = SearchEntrySource.DEVICE_FILE_SYSTEM,
                                    normalizedSearchKey = "${name.lowercase()} ${relDisplay.lowercase()} folder directory",
                                    icon = Icons.Outlined.Folder,
                                    contentUri = Uri.fromFile(child),
                                    mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                                    filePath = abs,
                                    parentDirectoryPath = abs,
                                    isDirectory = true
                                )
                            )
                            fsCount++
                        }
                        if (depth + 1 < MAX_FS_RECURSION_DEPTH) {
                            queue.add(child to (depth + 1))
                        }
                    } else if (child.isFile) {
                        val mime = inferMimeFromExtension(name)
                        addUnique(
                            UnifiedSearchEntry(
                                id = "fs:$abs",
                                title = name,
                                subtitle = "$relDisplay · ${formatMimeAndSize(mime, child.length())}",
                                source = SearchEntrySource.DEVICE_FILE_SYSTEM,
                                normalizedSearchKey = "${name.lowercase()} ${relDisplay.lowercase()} ${mime.orEmpty().lowercase()} file",
                                icon = iconForFile(false, mime, name),
                                contentUri = Uri.fromFile(child),
                                mimeType = mime,
                                sizeBytes = child.length(),
                                filePath = abs,
                                parentDirectoryPath = currentDir.absolutePath,
                                isDirectory = false
                            )
                        )
                        fsCount++
                    }
                }
            }
        }

        // 3. Recursive Storage Access Framework (SAF) directory trees + individually linked documents
        val safProjection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        for (treeUriStr in linkedSafTreeUris) {
            try {
                val treeUri = Uri.parse(treeUriStr)
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val rootName = UnifiedSearchIndexPlugin.resolveSafTreeDisplayName(context, treeUri)
                val queue = ArrayDeque<Triple<String, String, Int>>()
                queue.add(Triple(rootDocId, rootName, 0))
                var countInTree = 0

                while (queue.isNotEmpty() && countInTree < MAX_SAF_ITEMS_PER_TREE) {
                    val (docId, pathLabel, depth) = queue.removeFirst()
                    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                    context.contentResolver.query(childrenUri, safProjection, null, null, null)?.use { cursor ->
                        val docIdCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                        while (cursor.moveToNext() && countInTree < MAX_SAF_ITEMS_PER_TREE) {
                            val childDocId = if (docIdCol >= 0) cursor.getString(docIdCol) else continue
                            val name = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                            if (name.isBlank() || name.startsWith(".")) continue
                            val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                            val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)

                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                addUnique(
                                    UnifiedSearchEntry(
                                        id = "safdir:$docUri",
                                        title = name,
                                        subtitle = "SAF Folder · $pathLabel/$name",
                                        source = SearchEntrySource.SAF_DOCUMENT,
                                        normalizedSearchKey = "${name.lowercase()} ${pathLabel.lowercase()} saf folder directory",
                                        icon = Icons.Outlined.Folder,
                                        contentUri = docUri,
                                        mimeType = mime,
                                        filePath = "$pathLabel/$name",
                                        safTreeUriString = treeUriStr,
                                        safDocumentId = childDocId,
                                        isDirectory = true
                                    )
                                )
                                countInTree++
                                if (depth + 1 < MAX_SAF_RECURSION_DEPTH) {
                                    queue.add(Triple(childDocId, "$pathLabel/$name", depth + 1))
                                }
                            } else {
                                addUnique(
                                    UnifiedSearchEntry(
                                        id = "saf:$docUri",
                                        title = name,
                                        subtitle = "SAF · $pathLabel · ${formatMimeAndSize(mime, size)}",
                                        source = SearchEntrySource.SAF_DOCUMENT,
                                        normalizedSearchKey = "${name.lowercase()} ${pathLabel.lowercase()} ${mime.orEmpty().lowercase()} saf file",
                                        icon = iconForFile(false, mime, name),
                                        contentUri = docUri,
                                        mimeType = mime,
                                        sizeBytes = size,
                                        filePath = "$pathLabel/$name",
                                        safTreeUriString = treeUriStr,
                                        safDocumentId = docId,
                                        isDirectory = false
                                    )
                                )
                                countInTree++
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        for (docUriStr in linkedSafDocUris) {
            try {
                val docUri = Uri.parse(docUriStr)
                context.contentResolver.query(docUri, safProjection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                        val name = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else docUri.lastPathSegment.orEmpty()
                        if (name.isNotBlank()) {
                            val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else inferMimeFromExtension(name)
                            val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                            addUnique(
                                UnifiedSearchEntry(
                                    id = "saf:$docUri",
                                    title = name,
                                    subtitle = "SAF File · ${formatMimeAndSize(mime, size)}",
                                    source = SearchEntrySource.SAF_DOCUMENT,
                                    normalizedSearchKey = "${name.lowercase()} ${mime.orEmpty().lowercase()} saf file",
                                    icon = iconForFile(false, mime, name),
                                    contentUri = docUri,
                                    mimeType = mime,
                                    sizeBytes = size,
                                    isDirectory = false
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        return entries
    }

    /**
     * Safely opens any file via ContentResolver URI or FileProvider-backed `file://` path.
     */
    fun openFileSafely(
        context: Context,
        uri: Uri?,
        absolutePath: String?,
        mimeType: String?,
        displayName: String,
        onNotice: (String) -> Unit
    ) {
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() && it != "*/*" }
            ?: inferMimeFromExtension(displayName)
            ?: "*/*"

        val targetUri: Uri? = when {
            uri != null && uri.scheme == "content" -> uri
            absolutePath != null -> {
                val file = File(absolutePath)
                if (file.exists() && file.isFile) {
                    try {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    } catch (_: Exception) {
                        uri
                    }
                } else {
                    uri
                }
            }
            uri != null && uri.scheme == "file" -> {
                val file = uri.path?.let { File(it) }
                if (file != null && file.exists()) {
                    try {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    } catch (_: Exception) {
                        uri
                    }
                } else {
                    uri
                }
            }
            else -> uri
        }

        if (targetUri == null) {
            onNotice("File unavailable: $displayName")
            return
        }

        try {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(targetUri, resolvedMime)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            try {
                val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(targetUri, "*/*")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(fallbackIntent, "Open $displayName").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (_: Exception) {
                onNotice("No app installed to open $displayName")
            }
        }
    }

    fun sortNodes(nodes: List<FileExplorerNode>, sortOrder: FileSortOrder): List<FileExplorerNode> {
        return when (sortOrder) {
            FileSortOrder.NAME -> nodes.sortedWith(
                compareByDescending<FileExplorerNode> { it.isDirectory }
                    .thenBy { it.name.lowercase() }
            )
            FileSortOrder.DATE_NEWEST -> nodes.sortedWith(
                compareByDescending<FileExplorerNode> { it.isDirectory }
                    .thenByDescending { it.lastModifiedMillis }
                    .thenBy { it.name.lowercase() }
            )
            FileSortOrder.SIZE_LARGEST -> nodes.sortedWith(
                compareByDescending<FileExplorerNode> { it.isDirectory }
                    .thenByDescending { it.sizeBytes }
                    .thenBy { it.name.lowercase() }
            )
            FileSortOrder.TYPE -> nodes.sortedWith(
                compareByDescending<FileExplorerNode> { it.isDirectory }
                    .thenBy { it.name.substringAfterLast('.', "").lowercase() }
                    .thenBy { it.name.lowercase() }
            )
        }
    }

    fun toDisplayRelativePath(absPath: String, internalRoot: String = getInternalStorageRootPath().trimEnd('/')): String {
        val clean = absPath.trimEnd('/')
        return when {
            clean == internalRoot -> "Internal Storage"
            clean.startsWith("$internalRoot/") -> clean.removePrefix("$internalRoot/")
            clean.isEmpty() || clean == "/" -> "/"
            else -> clean
        }
    }

    fun iconForFile(isDirectory: Boolean, mimeType: String?, fileName: String): ImageVector {
        if (isDirectory) return Icons.Outlined.Folder
        val lowerMime = mimeType.orEmpty().lowercase()
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when {
            lowerMime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp") -> Icons.Outlined.Image
            lowerMime.startsWith("audio/") || ext in setOf("mp3", "wav", "ogg", "m4a", "flac", "aac") -> Icons.Outlined.AudioFile
            lowerMime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "webm", "avi") -> Icons.Outlined.VideoFile
            lowerMime.contains("pdf") || ext == "pdf" -> Icons.Outlined.PictureAsPdf
            ext in setOf("zip", "rar", "7z", "tar", "gz", "apkg", "colpkg") -> Icons.Outlined.FolderZip
            ext == "apk" -> Icons.Outlined.Android
            ext in setOf("kt", "java", "py", "js", "ts", "json", "xml", "html", "css", "sh", "md", "yaml", "yml") -> Icons.Outlined.Code
            lowerMime.startsWith("text/") || ext in setOf("txt", "csv", "doc", "docx", "rtf", "epub") -> Icons.Outlined.Description
            else -> Icons.Outlined.InsertDriveFile
        }
    }

    fun inferMimeFromExtension(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isBlank() || ext == fileName.lowercase()) return "application/octet-stream"
        val systemMime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        if (!systemMime.isNullOrBlank()) return systemMime
        return when (ext) {
            "md", "txt", "log", "csv" -> "text/plain"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "pdf" -> "application/pdf"
            "apkg", "colpkg", "zip" -> "application/zip"
            "apk" -> "application/vnd.android.package-archive"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "mp3" -> "audio/mpeg"
            "mp4" -> "video/mp4"
            else -> "application/octet-stream"
        }
    }

    fun formatMimeAndSize(mimeType: String?, sizeBytes: Long): String {
        val shortType = mimeType
            ?.substringAfter("/")
            ?.substringBefore(";")
            ?.uppercase(Locale.getDefault())
            ?.take(10)
            ?.ifBlank { "FILE" } ?: "FILE"
        val sizeText = formatBytes(sizeBytes)
        return if (sizeText.isNotEmpty()) "$shortType · $sizeText" else shortType
    }

    fun formatBytes(sizeBytes: Long): String {
        return when {
            sizeBytes <= 0L -> ""
            sizeBytes < 1024L -> "${sizeBytes} B"
            sizeBytes < 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f KB", sizeBytes / 1024f)
            sizeBytes < 1024L * 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f MB", sizeBytes / (1024f * 1024f))
            else -> String.format(Locale.getDefault(), "%.2f GB", sizeBytes / (1024f * 1024f * 1024f))
        }
    }

    fun formatRelativeDate(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        val now = System.currentTimeMillis()
        val diff = now - epochMillis
        return when {
            diff < 24L * 60L * 60L * 1000L && diff >= 0L ->
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMillis))
            else ->
                SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMillis))
        }
    }
}
