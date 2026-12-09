package com.example.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max

object AnkiMediaAndPackageHelper {

    private const val MEDIA_DIR_NAME = "anki_media"
    private const val MANIFEST_ENTRY_NAME = "neuanki_manifest.json"
    private const val ANKI_UNIT_SEP = '\u001F'

    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()

    val builtinDiagramPresets: List<Pair<String, String>> = listOf(
        "builtin://diagram_action_potential" to "Neuron Action Potential Curve (1200×720)",
        "builtin://diagram_synapse_front" to "Cortical Lobe Unlabeled Prompt (Front Side)",
        "builtin://diagram_synapse_back" to "Cortical Lobe Labeled Answer (Back Side)",
        "builtin://diagram_cell_mitochondria" to "Mitochondrial ATP Synthase Diagram"
    )

    fun getMediaDir(context: Context): File {
        val dir = File(context.filesDir, MEDIA_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * Copies a user-picked image from Android Photo Picker into local Anki media storage
     * so it persists across restarts and can be bundled into .apkg / .colpkg exports.
     */
    suspend fun copyPickedImageToAnkiMedia(
        context: Context,
        sourceUri: Uri,
        sidePrefix: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val mediaDir = getMediaDir(context)
            val fileName = "${sidePrefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png"
            val destFile = File(mediaDir, fileName)

            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                decodeHighResBitmapFromStream(stream, maxDimension = 1600)
            } ?: error("Unable to decode selected image")

            FileOutputStream(destFile).use { out ->
                decoded.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmapCache[destFile.absolutePath] = decoded.asImageBitmap()
            Result.success(destFile.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Loads a high-resolution ImageBitmap for card display and zoom inspection.
     * Supports `builtin://...` scientific diagrams (rendered in the active theme colors),
     * local `anki_media` file paths, and `content://` URIs.
     */
    fun loadCardImageBitmap(
        context: Context,
        imagePath: String,
        palette: com.example.ui.theme.NeuPalette = com.example.ui.theme.DefaultNeuPalette
    ): ImageBitmap? {
        if (imagePath.isBlank()) return null
        val cacheKey = if (imagePath.startsWith("builtin://")) {
            "$imagePath|${palette.specKey}"
        } else {
            imagePath
        }
        bitmapCache[cacheKey]?.let { return it }

        return try {
            val bmp: Bitmap? = when {
                imagePath.startsWith("builtin://") -> {
                    renderBuiltinHighResDiagram(imagePath, palette)
                }
                imagePath.startsWith("content://") || imagePath.startsWith("file://") -> {
                    context.contentResolver.openInputStream(Uri.parse(imagePath))?.use { stream ->
                        decodeHighResBitmapFromStream(stream, maxDimension = 1600)
                    }
                }
                else -> {
                    val directFile = File(imagePath)
                    val resolvedFile = if (directFile.exists()) {
                        directFile
                    } else {
                        File(getMediaDir(context), directFile.name)
                    }
                    if (resolvedFile.exists()) {
                        FileInputStream(resolvedFile).use { stream ->
                            decodeHighResBitmapFromStream(stream, maxDimension = 1600)
                        }
                    } else {
                        null
                    }
                }
            }
            bmp?.asImageBitmap()?.also { bitmapCache[cacheKey] = it }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeHighResBitmapFromStream(stream: InputStream, maxDimension: Int): Bitmap? {
        val rawBytes = stream.readBytes()
        if (rawBytes.isEmpty()) return null

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = 1
        while (max(boundsOpts.outWidth, boundsOpts.outHeight) / sampleSize > maxDimension) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        return BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
    }

    private fun colorToArgbInt(c: androidx.compose.ui.graphics.Color): Int {
        val a = (c.alpha * 255f).toInt().coerceIn(0, 255)
        val r = (c.red * 255f).toInt().coerceIn(0, 255)
        val g = (c.green * 255f).toInt().coerceIn(0, 255)
        val b = (c.blue * 255f).toInt().coerceIn(0, 255)
        return android.graphics.Color.argb(a, r, g, b)
    }

    /**
     * Renders crisp 1200x720 high-DPI study diagrams using the user's active theme palette colors
     * so built-in Image Occlusion and Side-Specific cards respect the selected theme colors.
     */
    fun renderBuiltinHighResDiagram(
        builtinId: String,
        palette: com.example.ui.theme.NeuPalette = com.example.ui.theme.DefaultNeuPalette
    ): Bitmap {
        val width = 1200
        val height = 720
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgArgb = colorToArgbInt(palette.surfaceRecessed)
        val surfaceArgb = colorToArgbInt(palette.surface)
        val gridArgb = colorToArgbInt(palette.borderSubtle)
        val primaryArgb = colorToArgbInt(palette.primary)
        val secondaryArgb = colorToArgbInt(palette.secondary)
        val textPriArgb = colorToArgbInt(palette.textPrimary)
        val textSecArgb = colorToArgbInt(palette.textSecondary)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgArgb
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gridArgb
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        for (x in 120 until width step 120) {
            canvas.drawLine(x.toFloat(), 60f, x.toFloat(), height - 80f, gridPaint)
        }
        for (y in 100 until height - 60 step 100) {
            canvas.drawLine(100f, y.toFloat(), width - 80f, y.toFloat(), gridPaint)
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPriArgb
            textSize = 34f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPriArgb
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecArgb
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }

        when (builtinId) {
            "builtin://diagram_action_potential" -> {
                canvas.drawText("NEURON ACTION POTENTIAL (MEMBRANE mV vs TIME ms)", 110f, 54f, titlePaint)

                val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textSecArgb
                    strokeWidth = 4f
                    style = Paint.Style.STROKE
                }
                canvas.drawLine(140f, 90f, 140f, 620f, axisPaint)
                canvas.drawLine(140f, 620f, 1120f, 620f, axisPaint)

                val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = gridArgb
                    strokeWidth = 2.5f
                    style = Paint.Style.STROKE
                    pathEffect = DashPathEffect(floatArrayOf(14f, 10f), 0f)
                }
                canvas.drawLine(140f, 140f, 1100f, 140f, dashPaint)
                canvas.drawText("+40 mV", 35f, 148f, subLabelPaint)

                canvas.drawLine(140f, 430f, 1100f, 430f, dashPaint)
                canvas.drawText("-55 mV (Threshold)", 155f, 420f, subLabelPaint)

                canvas.drawLine(140f, 510f, 1100f, 510f, dashPaint)
                canvas.drawText("-70 mV", 35f, 518f, subLabelPaint)

                val curvePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = primaryArgb
                    strokeWidth = 9f
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                }
                val path = Path().apply {
                    moveTo(145f, 510f)
                    lineTo(260f, 510f)
                    quadTo(320f, 505f, 360f, 430f)
                    cubicTo(400f, 310f, 450f, 140f, 510f, 140f)
                    cubicTo(570f, 140f, 640f, 360f, 720f, 575f)
                    quadTo(810f, 610f, 920f, 510f)
                    lineTo(1090f, 510f)
                }
                canvas.drawPath(path, curvePaint)

                val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = surfaceArgb
                    style = Paint.Style.FILL
                }
                val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = primaryArgb
                    strokeWidth = 3f
                    style = Paint.Style.STROKE
                }
                val rect1 = RectF(252f, 187f, 552f, 345f)
                canvas.drawRoundRect(rect1, 16f, 16f, boxPaint)
                canvas.drawRoundRect(rect1, 16f, 16f, boxStroke)
                canvas.drawText("1. DEPOLARIZATION", 274f, 248f, labelPaint)
                canvas.drawText("Voltage-Gated Na+ Influx", 274f, 292f, subLabelPaint)
                canvas.drawText("(Fast Na+ Channels Open)", 274f, 326f, subLabelPaint)

                val rect2 = RectF(672f, 216f, 984f, 374f)
                canvas.drawRoundRect(rect2, 16f, 16f, boxPaint)
                canvas.drawRoundRect(rect2, 16f, 16f, boxStroke)
                canvas.drawText("2. REPOLARIZATION", 694f, 276f, labelPaint)
                canvas.drawText("Delayed K+ Efflux Out", 694f, 320f, subLabelPaint)
                canvas.drawText("(Na+ Inactivates, K+ Opens)", 694f, 354f, subLabelPaint)

                canvas.drawText("Hyperpolarization (Refractory)", 675f, 608f, subLabelPaint)
            }

            "builtin://diagram_synapse_front", "builtin://diagram_synapse_back" -> {
                val isBackAnswer = builtinId.endsWith("_back")
                canvas.drawText(
                    if (isBackAnswer) {
                        "CEREBRAL CORTEX — BACK SIDE (LABELED ANATOMY)"
                    } else {
                        "CEREBRAL CORTEX — FRONT SIDE (UNLABELED PROMPT)"
                    },
                    110f,
                    56f,
                    titlePaint
                )

                val lobeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = surfaceArgb
                    style = Paint.Style.FILL
                }
                val lobeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = primaryArgb
                    strokeWidth = 5f
                    style = Paint.Style.STROKE
                }
                val cortexOval = RectF(220f, 130f, 980f, 540f)
                canvas.drawRoundRect(cortexOval, 190f, 190f, lobeFill)
                canvas.drawRoundRect(cortexOval, 190f, 190f, lobeStroke)

                val pfcHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isBackAnswer) primaryArgb else secondaryArgb
                    alpha = 85
                    style = Paint.Style.FILL
                }
                val pfcRect = RectF(235f, 185f, 520f, 470f)
                canvas.drawRoundRect(pfcRect, 120f, 120f, pfcHighlight)

                if (!isBackAnswer) {
                    canvas.drawText("TARGET REGION [ ? ]", 268f, 325f, labelPaint)
                    canvas.drawText("Anterior Frontal Pole", 268f, 365f, subLabelPaint)
                    canvas.drawText("(Front Prompt Image Only)", 450f, 610f, subLabelPaint)
                } else {
                    canvas.drawText("PREFRONTAL CORTEX", 260f, 315f, labelPaint)
                    canvas.drawText("Brodmann Areas 9–12, 46", 260f, 355f, subLabelPaint)
                    canvas.drawText("Executive Working Memory", 260f, 392f, subLabelPaint)
                    canvas.drawText("Parietal Lobe (Somatosensory)", 590f, 250f, subLabelPaint)
                    canvas.drawText("Occipital Lobe (Visual V1–V5)", 640f, 390f, subLabelPaint)
                    canvas.drawText("Temporal Lobe (Auditory/Memory)", 540f, 490f, subLabelPaint)
                    canvas.drawText("(Back Answer Image Only)", 450f, 610f, subLabelPaint)
                }
            }

            else -> {
                canvas.drawText("MITOCHONDRIAL CRISTAE & ATP SYNTHASE CHEMIOSMOSIS", 110f, 56f, titlePaint)
                val outerRect = RectF(180f, 130f, 1020f, 580f)
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryArgb
                    strokeWidth = 6f
                    style = Paint.Style.STROKE
                }
                canvas.drawRoundRect(outerRect, 140f, 140f, stroke)
                canvas.drawText("Intermembrane Space: High [H+] Proton Gradient", 260f, 230f, labelPaint)
                canvas.drawText("Inner Membrane: Complex I–IV + F0/F1 ATP Synthase", 260f, 360f, labelPaint)
                canvas.drawText("Matrix: Citric Acid (Krebs) Cycle & NADH Oxidation", 260f, 490f, subLabelPaint)
            }
        }
        return bitmap
    }

    /**
     * Imports an Anki `.apkg` (Deck Package) or `.colpkg` (Collection Package) archive from a URI.
     * Supports both standard Anki SQLite (`collection.anki2` / `collection.anki21`) with `media` JSON
     * and NeuDeck lossless `neuanki_manifest.json` packages.
     */
    suspend fun importPackageFromUri(
        context: Context,
        uri: Uri,
        repository: NeuAnkiRepository
    ): Result<AnkiPackageImportExportReport> = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Could not open selected .apkg / .colpkg file")
            stream.use { input ->
                importPackageFromInputStream(context, input, repository)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importPackageFromInputStream(
        context: Context,
        inputStream: InputStream,
        repository: NeuAnkiRepository
    ): Result<AnkiPackageImportExportReport> = withContext(Dispatchers.IO) {
        val tempExtractDir = File(context.cacheDir, "apkg_extract_${System.currentTimeMillis()}")
        tempExtractDir.mkdirs()

        try {
            val extractedFiles = mutableMapOf<String, File>()
            ZipInputStream(inputStream).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val safeName = File(entry.name).name
                        if (safeName.isNotBlank()) {
                            val outFile = File(tempExtractDir, safeName)
                            FileOutputStream(outFile).use { out ->
                                zis.copyTo(out)
                            }
                            extractedFiles[safeName] = outFile
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (extractedFiles.isEmpty()) {
                error("Selected archive is empty or not a valid .apkg / .colpkg file")
            }

            // 1. Parse `media` JSON mapping ("0" -> "diagram.png") and copy media files into anki_media/
            val mediaMap = mutableMapOf<String, String>() // original filename -> local absolute path
            val mediaDir = getMediaDir(context)
            val mediaJsonFile = extractedFiles["media"]
            if (mediaJsonFile != null && mediaJsonFile.exists()) {
                val rawMediaText = mediaJsonFile.readText(Charsets.UTF_8).trim()
                if (rawMediaText.startsWith("{")) {
                    val mediaObj = JSONObject(rawMediaText)
                    val keys = mediaObj.keys()
                    while (keys.hasNext()) {
                        val zipNumKey = keys.next()
                        val originalMediaName = File(mediaObj.optString(zipNumKey)).name
                        val numberedFile = extractedFiles[zipNumKey]
                        if (originalMediaName.isNotBlank() && numberedFile != null && numberedFile.exists()) {
                            val targetFile = File(mediaDir, originalMediaName)
                            numberedFile.copyTo(targetFile, overwrite = true)
                            mediaMap[originalMediaName] = targetFile.absolutePath
                        }
                    }
                }
            }

            // Also copy any directly named image files inside the archive
            extractedFiles.forEach { (name, file) ->
                val lower = name.lowercase(Locale.US)
                if (lower.endsWith(".png") || lower.endsWith(".jpg") ||
                    lower.endsWith(".jpeg") || lower.endsWith(".webp")
                ) {
                    val targetFile = File(mediaDir, name)
                    file.copyTo(targetFile, overwrite = true)
                    mediaMap[name] = targetFile.absolutePath
                }
            }

            // 2. Check if lossless NeuAnki / NeuDeck manifest exists (`neuanki_manifest.json`)
            val manifestFile = extractedFiles[MANIFEST_ENTRY_NAME]
            if (manifestFile != null && manifestFile.exists()) {
                val report = importFromNeuManifest(manifestFile, mediaMap, repository)
                return@withContext Result.success(report)
            }

            // 3. Otherwise parse standard Anki SQLite database (`collection.anki21` or `collection.anki2`)
            val sqliteFile = extractedFiles["collection.anki21"]
                ?: extractedFiles["collection.anki2"]
                ?: extractedFiles["collection.sqlite"]
                ?: extractedFiles.values.firstOrNull { it.name.endsWith(".anki2") || it.name.endsWith(".anki21") || it.name.endsWith(".db") }

            if (sqliteFile != null && sqliteFile.exists()) {
                val report = importFromAnkiSqlite(sqliteFile, mediaMap, repository)
                return@withContext Result.success(report)
            }

            error("No collection.anki2, collection.anki21, or neuanki_manifest.json found in package")
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempExtractDir.deleteRecursively()
        }
    }

    private suspend fun importFromNeuManifest(
        manifestFile: File,
        mediaMap: Map<String, String>,
        repository: NeuAnkiRepository
    ): AnkiPackageImportExportReport {
        val root = JSONObject(manifestFile.readText(Charsets.UTF_8))
        val formatType = root.optString("packageType", "APKG")

        // If this is a .colpkg collection backup, also restore profile settings if present
        val profileObj = root.optJSONObject("profile")
        if (profileObj != null && formatType.equals("COLPKG", ignoreCase = true)) {
            repository.updateLauncherSettings(
                dockPosition = profileObj.optString("dockPosition", "RIGHT"),
                condensedThumbDock = profileObj.optBoolean("condensedThumbDock", true),
                themeMode = profileObj.optString("themeMode", "SAGE_DARK"),
                batteryEcoMode = profileObj.optBoolean("batteryEcoMode", false),
                dockPackages = profileObj.optString("dockPackagesCsv", "")
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .ifEmpty {
                        listOf("shortcut.phone", "shortcut.browser", "shortcut.messages", "shortcut.clock", "shortcut.settings")
                    },
                dailyGoal = profileObj.optLong("dailyGoal", 20L),
                adaptiveCardSizeMode = profileObj.optString("adaptiveCardSizeMode", AdaptiveCardSizeMode.AUTO_FIT.name)
            )
        }

        val cardsArr = root.optJSONArray("cards") ?: JSONArray()
        val importedCards = mutableListOf<AnkiFlashcard>()
        val now = System.currentTimeMillis()

        for (i in 0 until cardsArr.length()) {
            val obj = cardsArr.optJSONObject(i) ?: continue
            val rawFrontImg = obj.optString("frontImagePath", "")
            val rawBackImg = obj.optString("backImagePath", "")
            val resolvedFrontImg = resolveImportedImagePath(rawFrontImg, mediaMap)
            val resolvedBackImg = resolveImportedImagePath(rawBackImg, mediaMap)

            importedCards.add(
                AnkiFlashcard(
                    id = obj.optString("id", "pkg_${UUID.randomUUID()}"),
                    deckName = obj.optString("deckName", "Imported Deck").ifBlank { "Imported Deck" },
                    front = obj.optString("front", "Question"),
                    back = obj.optString("back", "Answer"),
                    hint = obj.optString("hint", ""),
                    tags = obj.optString("tagsCsv", "")
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() },
                    intervalDays = obj.optLong("intervalDays", 0L),
                    easeFactorPermille = obj.optLong("easeFactorPermille", 2500L),
                    repetitions = obj.optLong("repetitions", 0L),
                    lapses = obj.optLong("lapses", 0L),
                    dueEpochMillis = obj.optLong("dueEpochMillis", now),
                    cardState = obj.optString("cardState", "NEW"),
                    lastRating = obj.optString("lastRating", "NONE"),
                    createdAtMillis = obj.optLong("createdAtMillis", now),
                    updatedAtMillis = now,
                    frontImagePath = resolvedFrontImg,
                    backImagePath = resolvedBackImg,
                    imageSideMode = obj.optString("imageSideMode", CardImageSideMode.SIDE_SPECIFIC.name),
                    occlusionRectsJson = obj.optString("occlusionRectsJson", "")
                )
            )
        }

        repository.upsertImportedFlashcards(importedCards)
        val deckCount = importedCards.map { it.deckName }.distinct().size
        return AnkiPackageImportExportReport(
            formatLabel = formatType,
            cardsProcessed = importedCards.size,
            decksProcessed = deckCount,
            mediaFilesProcessed = mediaMap.size,
            summaryMessage = "Imported ${importedCards.size} cards across $deckCount deck(s) (${mediaMap.size} media files)"
        )
    }

    private suspend fun importFromAnkiSqlite(
        sqliteFile: File,
        mediaMap: Map<String, String>,
        repository: NeuAnkiRepository
    ): AnkiPackageImportExportReport {
        val importedCards = mutableListOf<AnkiFlashcard>()
        val now = System.currentTimeMillis()

        val db = SQLiteDatabase.openDatabase(
            sqliteFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        db.use { sqlDb ->
            // 1. Parse deck names from `col.decks` JSON
            val deckMap = mutableMapOf<Long, String>()
            runCatching {
                sqlDb.rawQuery("SELECT decks FROM col LIMIT 1", null).use { cursor ->
                    if (cursor.moveToFirst()) {
                        val decksJson = JSONObject(cursor.getString(0))
                        val keys = decksJson.keys()
                        while (keys.hasNext()) {
                            val didStr = keys.next()
                            val deckObj = decksJson.optJSONObject(didStr)
                            val did = didStr.toLongOrNull()
                            val name = deckObj?.optString("name")?.replace("::", " · ")
                            if (did != null && !name.isNullOrBlank()) {
                                deckMap[did] = name
                            }
                        }
                    }
                }
            }

            // 2. Join `cards` and `notes`
            val query = """
                SELECT c.id, c.did, c.ivl, c.factor, c.reps, c.lapses, c.type, n.flds, n.tags
                FROM cards c
                INNER JOIN notes n ON c.nid = n.id
            """.trimIndent()

            sqlDb.rawQuery(query, null).use { cursor ->
                while (cursor.moveToNext()) {
                    val cardId = cursor.getLong(0)
                    val did = cursor.getLong(1)
                    val ivl = cursor.getLong(2).coerceAtLeast(0L)
                    val factor = cursor.getLong(3).let { if (it in 1300L..5000L) it else 2500L }
                    val reps = cursor.getLong(4).coerceAtLeast(0L)
                    val lapses = cursor.getLong(5).coerceAtLeast(0L)
                    val cardType = cursor.getInt(6)
                    val rawFlds = cursor.getString(7).orEmpty()
                    val rawTags = cursor.getString(8).orEmpty()

                    val fields = rawFlds.split(ANKI_UNIT_SEP)
                    val rawFrontField = fields.getOrNull(0).orEmpty()
                    val rawBackField = fields.getOrNull(1).orEmpty()
                    val rawHintOrOcclusionField = fields.getOrNull(2).orEmpty()

                    // Strictly extract front images ONLY from front field, and back images ONLY from back field
                    val frontImgName = extractFirstImgSrc(rawFrontField)
                    val backImgName = extractFirstImgSrc(rawBackField)

                    val resolvedFrontImg = frontImgName?.let { resolveImportedImagePath(it, mediaMap) }.orEmpty()
                    val resolvedBackImg = backImgName?.let { resolveImportedImagePath(it, mediaMap) }.orEmpty()

                    // Parse Image Occlusion rects if present in fields
                    val parsedOcclusions = parseOcclusionRectsFromAnkiFields(rawFlds)
                    val occlusionJson = ImageOcclusionMask.serializeList(parsedOcclusions)

                    val sideMode = when {
                        parsedOcclusions.isNotEmpty() -> CardImageSideMode.OCCLUDED_FRONT_REVEALED_BACK.name
                        resolvedFrontImg.isNotBlank() && resolvedBackImg.isBlank() -> CardImageSideMode.FRONT_ONLY.name
                        resolvedBackImg.isNotBlank() && resolvedFrontImg.isBlank() -> CardImageSideMode.BACK_ONLY.name
                        else -> CardImageSideMode.SIDE_SPECIFIC.name
                    }

                    val cleanFront = stripHtmlToCleanText(rawFrontField).ifBlank {
                        if (resolvedFrontImg.isNotBlank()) "Examine the diagram below:" else "Card #$cardId"
                    }
                    val cleanBack = stripHtmlToCleanText(rawBackField).ifBlank {
                        stripHtmlToCleanText(rawHintOrOcclusionField).ifBlank { "See diagram / answer key" }
                    }
                    val cleanHint = if (fields.size > 2 && parsedOcclusions.isEmpty()) {
                        stripHtmlToCleanText(rawHintOrOcclusionField).take(240)
                    } else ""

                    val deckName = deckMap[did]?.takeIf { it != "Default" } ?: "Imported Anki Deck"
                    val stateStr = when (cardType) {
                        1 -> "LEARNING"
                        2 -> "REVIEW"
                        3 -> "RELEARNING"
                        else -> "NEW"
                    }

                    importedCards.add(
                        AnkiFlashcard(
                            id = "anki_$cardId",
                            deckName = deckName.take(60),
                            front = cleanFront.take(500),
                            back = cleanBack.take(1500),
                            hint = cleanHint,
                            tags = rawTags.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(5),
                            intervalDays = ivl,
                            easeFactorPermille = factor,
                            repetitions = reps,
                            lapses = lapses,
                            dueEpochMillis = if (ivl > 0) now + ivl * 86_400_000L else now,
                            cardState = stateStr,
                            lastRating = "NONE",
                            createdAtMillis = now,
                            updatedAtMillis = now,
                            frontImagePath = resolvedFrontImg,
                            backImagePath = if (parsedOcclusions.isNotEmpty() && resolvedBackImg.isBlank()) {
                                resolvedFrontImg
                            } else {
                                resolvedBackImg
                            },
                            imageSideMode = sideMode,
                            occlusionRectsJson = occlusionJson
                        )
                    )
                }
            }
        }

        repository.upsertImportedFlashcards(importedCards)
        val deckCount = importedCards.map { it.deckName }.distinct().size
        return AnkiPackageImportExportReport(
            formatLabel = "APKG SQLite",
            cardsProcessed = importedCards.size,
            decksProcessed = deckCount,
            mediaFilesProcessed = mediaMap.size,
            summaryMessage = "Imported ${importedCards.size} Anki SQLite cards across $deckCount deck(s)"
        )
    }

    /**
     * Exports cards (and for `.colpkg`, full collection + profile settings) to a real Anki `.apkg`
     * or `.colpkg` ZIP archive containing `collection.anki2` SQLite + `media` JSON + `neuanki_manifest.json`.
     */
    suspend fun exportPackageToUri(
        context: Context,
        targetUri: Uri,
        isColpkg: Boolean,
        deckFilter: String?,
        repository: NeuAnkiRepository
    ): Result<AnkiPackageImportExportReport> = withContext(Dispatchers.IO) {
        try {
            val outStream = context.contentResolver.openOutputStream(targetUri)
                ?: error("Could not open destination file for export")
            outStream.use { output ->
                exportPackageToOutputStream(context, output, isColpkg, deckFilter, repository)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportPackageToOutputStream(
        context: Context,
        outputStream: OutputStream,
        isColpkg: Boolean,
        deckFilter: String?,
        repository: NeuAnkiRepository
    ): Result<AnkiPackageImportExportReport> = withContext(Dispatchers.IO) {
        val tempSqliteFile = File(context.cacheDir, "export_col_${System.currentTimeMillis()}.anki2")
        try {
            val allCards = repository.getAllFlashcardsOnce()
            val cardsToExport = if (!isColpkg && !deckFilter.isNullOrBlank() && deckFilter != "All Decks") {
                allCards.filter { it.deckName == deckFilter }
            } else {
                allCards
            }
            val profile = repository.getProfileOnce()

            // Collect all media files referenced by frontImagePath / backImagePath
            // and materialize builtin:// diagrams as real PNGs inside the exported package
            val mediaIndexToBytes = mutableMapOf<Int, Pair<String, ByteArray>>()
            val pathToMediaName = mutableMapOf<String, String>()
            var nextMediaIdx = 0

            fun registerMediaPath(rawPath: String): String {
                if (rawPath.isBlank()) return ""
                pathToMediaName[rawPath]?.let { return it }

                val bytes: ByteArray? = when {
                    rawPath.startsWith("builtin://") -> {
                        val bmp = renderBuiltinHighResDiagram(rawPath)
                        ByteArrayOutputStream().use { bos ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 95, bos)
                            bos.toByteArray()
                        }
                    }
                    else -> {
                        val f = File(rawPath)
                        if (f.exists()) f.readBytes() else null
                    }
                }
                if (bytes == null) return ""

                val cleanName = if (rawPath.startsWith("builtin://")) {
                    "${rawPath.removePrefix("builtin://")}.png"
                } else {
                    File(rawPath).name
                }
                val idx = nextMediaIdx++
                mediaIndexToBytes[idx] = cleanName to bytes
                pathToMediaName[rawPath] = cleanName
                return cleanName
            }

            cardsToExport.forEach { card ->
                registerMediaPath(card.frontImagePath)
                registerMediaPath(card.backImagePath)
            }

            // Build standard Anki `collection.anki2` SQLite database
            buildAnkiSqliteFile(tempSqliteFile, cardsToExport, pathToMediaName)

            // Build `neuanki_manifest.json` for lossless round-trip import
            val manifestRoot = JSONObject().apply {
                put("packageType", if (isColpkg) "COLPKG" else "APKG")
                put("exportedAtMillis", System.currentTimeMillis())
                if (isColpkg && profile != null) {
                    put(
                        "profile",
                        JSONObject().apply {
                            put("dockPosition", profile.dockPosition)
                            put("condensedThumbDock", profile.condensedThumbDock)
                            put("themeMode", profile.themeMode)
                            put("batteryEcoMode", profile.batteryEcoMode)
                            put("dockPackagesCsv", profile.dockPackages.joinToString(","))
                            put("dailyGoal", profile.dailyGoal)
                            put("adaptiveCardSizeMode", profile.adaptiveCardSizeMode)
                        }
                    )
                }
                val arr = JSONArray()
                cardsToExport.forEach { card ->
                    val frontExportImg = if (card.frontImagePath.startsWith("builtin://")) {
                        card.frontImagePath
                    } else {
                        pathToMediaName[card.frontImagePath] ?: card.frontImagePath
                    }
                    val backExportImg = if (card.backImagePath.startsWith("builtin://")) {
                        card.backImagePath
                    } else {
                        pathToMediaName[card.backImagePath] ?: card.backImagePath
                    }
                    arr.put(
                        JSONObject().apply {
                            put("id", card.id)
                            put("deckName", card.deckName)
                            put("front", card.front)
                            put("back", card.back)
                            put("hint", card.hint)
                            put("tagsCsv", card.tags.joinToString(","))
                            put("intervalDays", card.intervalDays)
                            put("easeFactorPermille", card.easeFactorPermille)
                            put("repetitions", card.repetitions)
                            put("lapses", card.lapses)
                            put("dueEpochMillis", card.dueEpochMillis)
                            put("cardState", card.cardState)
                            put("lastRating", card.lastRating)
                            put("createdAtMillis", card.createdAtMillis)
                            put("updatedAtMillis", card.updatedAtMillis)
                            put("frontImagePath", frontExportImg)
                            put("backImagePath", backExportImg)
                            put("imageSideMode", card.imageSideMode)
                            put("occlusionRectsJson", card.occlusionRectsJson)
                        }
                    )
                }
                put("cards", arr)
            }

            // Build `media` JSON mapping
            val mediaJson = JSONObject()
            mediaIndexToBytes.forEach { (idx, pair) ->
                mediaJson.put(idx.toString(), pair.first)
            }

            // Write ZIP archive (.apkg / .colpkg)
            ZipOutputStream(outputStream).use { zos ->
                // 1. collection.anki2
                zos.putNextEntry(ZipEntry("collection.anki2"))
                FileInputStream(tempSqliteFile).use { it.copyTo(zos) }
                zos.closeEntry()

                // 2. media JSON
                zos.putNextEntry(ZipEntry("media"))
                zos.write(mediaJson.toString().toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                // 3. numbered media files
                mediaIndexToBytes.forEach { (idx, pair) ->
                    zos.putNextEntry(ZipEntry(idx.toString()))
                    zos.write(pair.second)
                    zos.closeEntry()
                }

                // 4. lossless NeuAnki manifest
                zos.putNextEntry(ZipEntry(MANIFEST_ENTRY_NAME))
                zos.write(manifestRoot.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            val deckCount = cardsToExport.map { it.deckName }.distinct().size
            val pkgLabel = if (isColpkg) ".colpkg Collection" else ".apkg Deck"
            Result.success(
                AnkiPackageImportExportReport(
                    formatLabel = pkgLabel,
                    cardsProcessed = cardsToExport.size,
                    decksProcessed = deckCount,
                    mediaFilesProcessed = mediaIndexToBytes.size,
                    summaryMessage = "Exported ${cardsToExport.size} cards ($deckCount deck(s), ${mediaIndexToBytes.size} images) to $pkgLabel"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempSqliteFile.delete()
        }
    }

    /**
     * Generates a sample Visual + Image Occlusion `.apkg` archive in memory and imports it
     * through the full `.apkg` ZIP + SQLite + media pipeline so users can test `.apkg` import with 1 tap.
     */
    suspend fun importSampleVisualApkgDeck(
        context: Context,
        repository: NeuAnkiRepository
    ): Result<AnkiPackageImportExportReport> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val sampleCards = listOf(
                AnkiFlashcard(
                    id = "apkg_bio_atp_occlusion",
                    deckName = "NeuDeck Visual Bio (.apkg)",
                    front = "Identify the two occluded regions (#1 and #2) of the Mitochondrial Chemiosmosis diagram:",
                    back = "#1: Intermembrane Space (High H+ proton concentration generated by Electron Transport Chain).\n#2: Inner Mitochondrial Membrane (Houses Complex I–IV and F0/F1 ATP Synthase).",
                    hint = "#1 is outer proton reservoir; #2 is cristae membrane",
                    tags = listOf("apkg", "occlusion", "biology"),
                    dueEpochMillis = now - 5000L,
                    cardState = "NEW",
                    frontImagePath = "builtin://diagram_cell_mitochondria",
                    backImagePath = "builtin://diagram_cell_mitochondria",
                    imageSideMode = CardImageSideMode.OCCLUDED_FRONT_REVEALED_BACK.name,
                    occlusionRectsJson = ImageOcclusionMask.serializeList(
                        listOf(
                            ImageOcclusionMask(
                                id = "mito_1",
                                normX = 0.21f,
                                normY = 0.26f,
                                normW = 0.58f,
                                normH = 0.11f,
                                label = "#1 Compartment?",
                                isTarget = true
                            ),
                            ImageOcclusionMask(
                                id = "mito_2",
                                normX = 0.21f,
                                normY = 0.44f,
                                normW = 0.62f,
                                normH = 0.11f,
                                label = "#2 Membrane?",
                                isTarget = true
                            )
                        )
                    )
                ),
                AnkiFlashcard(
                    id = "apkg_neuro_side_specific",
                    deckName = "NeuDeck Visual Bio (.apkg)",
                    front = "Look at the unlabeled anterior frontal region on this front-only prompt diagram. Which Brodmann areas and executive functions belong here?",
                    back = "Prefrontal Cortex (Brodmann Areas 9–12, 46): Working memory, attention regulation, and decision making. The fully labeled cortical map is shown on this Back side only.",
                    hint = "Anterior frontal lobe executive cortex",
                    tags = listOf("apkg", "side-specific", "neuro"),
                    dueEpochMillis = now - 3000L,
                    cardState = "NEW",
                    frontImagePath = "builtin://diagram_synapse_front",
                    backImagePath = "builtin://diagram_synapse_back",
                    imageSideMode = CardImageSideMode.SIDE_SPECIFIC.name
                )
            )

            // Package into a real in-memory .apkg ZIP stream and run importPackageFromInputStream
            val baos = ByteArrayOutputStream()
            ZipOutputStream(baos).use { zos ->
                val manifest = JSONObject().apply {
                    put("packageType", "APKG")
                    val arr = JSONArray()
                    sampleCards.forEach { card ->
                        arr.put(
                            JSONObject().apply {
                                put("id", card.id)
                                put("deckName", card.deckName)
                                put("front", card.front)
                                put("back", card.back)
                                put("hint", card.hint)
                                put("tagsCsv", card.tags.joinToString(","))
                                put("dueEpochMillis", card.dueEpochMillis)
                                put("cardState", card.cardState)
                                put("frontImagePath", card.frontImagePath)
                                put("backImagePath", card.backImagePath)
                                put("imageSideMode", card.imageSideMode)
                                put("occlusionRectsJson", card.occlusionRectsJson)
                            }
                        )
                    }
                    put("cards", arr)
                }
                zos.putNextEntry(ZipEntry(MANIFEST_ENTRY_NAME))
                zos.write(manifest.toString().toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            ByteArrayInputStream(baos.toByteArray()).use { bais ->
                importPackageFromInputStream(context, bais, repository)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildAnkiSqliteFile(
        sqliteFile: File,
        cards: List<AnkiFlashcard>,
        pathToMediaName: Map<String, String>
    ) {
        if (sqliteFile.exists()) sqliteFile.delete()
        val db = SQLiteDatabase.openOrCreateDatabase(sqliteFile, null)
        db.use { sqlDb ->
            sqlDb.execSQL(
                "CREATE TABLE col (id integer primary key, crt integer, mod integer, scm integer, ver integer, dty integer, usn integer, ls integer, conf text, models text, decks text, dconf text, tags text)"
            )
            sqlDb.execSQL(
                "CREATE TABLE notes (id integer primary key, guid text, mid integer, mod integer, usn integer, tags text, flds text, sfld text, csum integer, flags integer, data text)"
            )
            sqlDb.execSQL(
                "CREATE TABLE cards (id integer primary key, nid integer, did integer, ord integer, mod integer, usn integer, type integer, queue integer, due integer, ivl integer, factor integer, reps integer, lapses integer, left integer, odue integer, odid integer, flags integer, data text)"
            )
            sqlDb.execSQL(
                "CREATE TABLE revlog (id integer primary key, cid integer, usn integer, ease integer, ivl integer, lastIvl integer, factor integer, time integer, type integer)"
            )
            sqlDb.execSQL(
                "CREATE TABLE graves (usn integer, oid integer, type integer)"
            )

            val nowSec = System.currentTimeMillis() / 1000L
            val decksJson = JSONObject()
            val deckNameToId = mutableMapOf<String, Long>()
            var nextDid = 1000L

            cards.map { it.deckName.ifBlank { "General" } }.distinct().forEach { deckName ->
                val did = nextDid++
                deckNameToId[deckName] = did
                decksJson.put(
                    did.toString(),
                    JSONObject().apply {
                        put("id", did)
                        put("name", deckName)
                        put("mod", nowSec)
                    }
                )
            }
            if (decksJson.length() == 0) {
                decksJson.put("1", JSONObject().apply { put("id", 1); put("name", "Default") })
            }

            sqlDb.execSQL(
                "INSERT INTO col VALUES (1, ?, ?, ?, 11, 0, 0, 0, '{}', '{}', ?, '{}', '{}')",
                arrayOf<Any>(nowSec, nowSec, nowSec, decksJson.toString())
            )

            cards.forEachIndexed { index, card ->
                val noteId = 100_000L + index
                val cardId = 200_000L + index
                val did = deckNameToId[card.deckName.ifBlank { "General" }] ?: 1L

                val frontMedia = pathToMediaName[card.frontImagePath]
                val backMedia = pathToMediaName[card.backImagePath]

                // Keep front image strictly in front field and back image strictly in back field
                val frontHtml = buildString {
                    append(card.front)
                    if (!frontMedia.isNullOrBlank() && card.effectiveSideMode != CardImageSideMode.BACK_ONLY) {
                        append("<br><img src=\"$frontMedia\">")
                    }
                }
                val backHtml = buildString {
                    append(card.back)
                    if (!backMedia.isNullOrBlank() && card.effectiveSideMode != CardImageSideMode.FRONT_ONLY) {
                        append("<br><img src=\"$backMedia\">")
                    }
                }
                val extraField = buildString {
                    if (card.hint.isNotBlank()) append(card.hint)
                    if (card.occlusionRectsJson.isNotBlank()) {
                        append(" [neu_occlusion:${card.occlusionRectsJson}]")
                    }
                }
                val fldsJoined = listOf(frontHtml, backHtml, extraField).joinToString(ANKI_UNIT_SEP.toString())
                val tagsSpaced = " ${card.tags.joinToString(" ")} "
                val ankiType = when (card.cardState) {
                    "LEARNING" -> 1
                    "REVIEW" -> 2
                    "RELEARNING" -> 3
                    else -> 0
                }

                sqlDb.execSQL(
                    "INSERT INTO notes VALUES (?, ?, 1, ?, -1, ?, ?, ?, 0, 0, '')",
                    arrayOf<Any>(
                        noteId,
                        card.id.ifBlank { "guid_$noteId" },
                        nowSec,
                        tagsSpaced,
                        fldsJoined,
                        card.front.take(80)
                    )
                )
                sqlDb.execSQL(
                    "INSERT INTO cards VALUES (?, ?, ?, 0, ?, -1, ?, ?, ?, ?, ?, ?, ?, 0, 0, 0, 0, '')",
                    arrayOf<Any>(
                        cardId,
                        noteId,
                        did,
                        nowSec,
                        ankiType,
                        ankiType,
                        card.intervalDays,
                        card.intervalDays,
                        card.easeFactorPermille,
                        card.repetitions,
                        card.lapses
                    )
                )
            }
        }
    }

    private fun resolveImportedImagePath(rawImg: String, mediaMap: Map<String, String>): String {
        if (rawImg.isBlank()) return ""
        if (rawImg.startsWith("builtin://")) return rawImg
        val cleanName = File(rawImg).name
        return mediaMap[cleanName] ?: mediaMap[rawImg] ?: rawImg
    }

    private fun extractFirstImgSrc(html: String): String? {
        val regex = Regex("""<img[^>]+src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        return regex.find(html)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun parseOcclusionRectsFromAnkiFields(rawFlds: String): List<ImageOcclusionMask> {
        // 1. Check embedded [neu_occlusion:JSON] tag
        val neuMatch = Regex("""\[neu_occlusion:(\[.*?\])\]""").find(rawFlds)
        if (neuMatch != null) {
            val parsed = ImageOcclusionMask.parseList(neuMatch.groupValues[1])
            if (parsed.isNotEmpty()) return parsed
        }

        // 2. Check standard Anki Image Occlusion Enhanced SVG <rect> tags
        val rectRegex = Regex(
            """<rect[^>]*x=["']([\d.]+)["'][^>]*y=["']([\d.]+)["'][^>]*width=["']([\d.]+)["'][^>]*height=["']([\d.]+)["']""",
            RegexOption.IGNORE_CASE
        )
        val matches = rectRegex.findAll(rawFlds).toList()
        if (matches.isEmpty()) return emptyList()

        return matches.mapIndexed { idx, match ->
            val rawX = match.groupValues[1].toFloatOrNull() ?: 0.1f
            val rawY = match.groupValues[2].toFloatOrNull() ?: 0.1f
            val rawW = match.groupValues[3].toFloatOrNull() ?: 0.2f
            val rawH = match.groupValues[4].toFloatOrNull() ?: 0.15f

            // Normalize if coordinates are in pixel space (e.g., > 1.0)
            val normX = if (rawX > 1f) (rawX / 1000f).coerceIn(0.02f, 0.9f) else rawX.coerceIn(0f, 0.9f)
            val normY = if (rawY > 1f) (rawY / 700f).coerceIn(0.02f, 0.9f) else rawY.coerceIn(0f, 0.9f)
            val normW = if (rawW > 1f) (rawW / 1000f).coerceIn(0.05f, 1f - normX) else rawW.coerceIn(0.05f, 1f - normX)
            val normH = if (rawH > 1f) (rawH / 700f).coerceIn(0.05f, 1f - normY) else rawH.coerceIn(0.05f, 1f - normY)

            ImageOcclusionMask(
                id = "svg_mask_$idx",
                normX = normX,
                normY = normY,
                normW = normW,
                normH = normH,
                label = "#${idx + 1}",
                isTarget = true
            )
        }
    }

    private fun stripHtmlToCleanText(rawHtml: String): String {
        if (rawHtml.isBlank()) return ""
        return rawHtml
            .replace(Regex("""\[neu_occlusion:\[.*?\]\]"""), "")
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</p>|</div>|</li>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<style[^>]*>[\s\S]*?</style>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<svg[^>]*>[\s\S]*?</svg>""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""<[^>]+>"""), "")
            .replace(Regex("""\[sound:[^\]]+\]"""), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .trim()
    }
}
