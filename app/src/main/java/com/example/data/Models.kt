package com.example.data

import android.content.Intent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import org.json.JSONArray
import org.json.JSONObject

enum class DockSide {
    LEFT, RIGHT;

    companion object {
        fun fromRaw(raw: String?): DockSide =
            entries.firstOrNull { it.name == raw } ?: RIGHT
    }
}

enum class ReviewRating(val label: String) {
    AGAIN("Again"),
    HARD("Hard"),
    GOOD("Good"),
    EASY("Easy")
}

enum class CardImageSideMode(val label: String, val shortTag: String) {
    SIDE_SPECIFIC("Side-Specific (Front Image on Front, Back Image on Back)", "SIDE-SPECIFIC"),
    OCCLUDED_FRONT_REVEALED_BACK("Image Occlusion (Masked on Front → Revealed on Back)", "IMAGE OCCLUSION"),
    FRONT_ONLY("Front Prompt Side Only", "FRONT ONLY"),
    BACK_ONLY("Back Answer Side Only", "BACK ONLY");

    companion object {
        fun fromRaw(raw: String?): CardImageSideMode =
            entries.firstOrNull { it.name == raw } ?: SIDE_SPECIFIC
    }
}

enum class AdaptiveCardSizeMode(val label: String) {
    AUTO_FIT("Auto Fit"),
    COMPACT("Compact"),
    EXPANDED("Expanded");

    companion object {
        fun fromRaw(raw: String?): AdaptiveCardSizeMode =
            entries.firstOrNull { it.name == raw } ?: AUTO_FIT
    }
}

data class ImageOcclusionMask(
    val id: String,
    val normX: Float,
    val normY: Float,
    val normW: Float,
    val normH: Float,
    val label: String = "?",
    val isTarget: Boolean = true
) {
    companion object {
        fun parseList(json: String?): List<ImageOcclusionMask> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val x = obj.optDouble("x", 0.1).toFloat().coerceIn(0f, 0.95f)
                        val y = obj.optDouble("y", 0.1).toFloat().coerceIn(0f, 0.95f)
                        val w = obj.optDouble("w", 0.25).toFloat().coerceIn(0.04f, 1f - x)
                        val h = obj.optDouble("h", 0.16).toFloat().coerceIn(0.04f, 1f - y)
                        add(
                            ImageOcclusionMask(
                                id = obj.optString("id", "mask_$i"),
                                normX = x,
                                normY = y,
                                normW = w,
                                normH = h,
                                label = obj.optString("label", "#${i + 1}").ifBlank { "#${i + 1}" },
                                isTarget = obj.optBoolean("target", true)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun serializeList(masks: List<ImageOcclusionMask>): String {
            if (masks.isEmpty()) return ""
            val arr = JSONArray()
            masks.forEach { mask ->
                val obj = JSONObject().apply {
                    put("id", mask.id)
                    put("x", mask.normX.toDouble())
                    put("y", mask.normY.toDouble())
                    put("w", mask.normW.toDouble())
                    put("h", mask.normH.toDouble())
                    put("label", mask.label)
                    put("target", mask.isTarget)
                }
                arr.put(obj)
            }
            return arr.toString()
        }
    }
}

data class LauncherProfile(
    val id: String = "local_profile",
    val dockPosition: String = "RIGHT",
    val condensedThumbDock: Boolean = true,
    val themeMode: String = "MONOCHROME",
    val batteryEcoMode: Boolean = false,
    val dockPackages: List<String> = listOf(
        "shortcut.phone",
        "shortcut.browser",
        "shortcut.messages",
        "shortcut.clock",
        "shortcut.settings"
    ),
    val dailyGoal: Long = 20L,
    val reviewedToday: Long = 0L,
    val streakDays: Long = 1L,
    val lastReviewDate: String = "",
    val adaptiveCardSizeMode: String = AdaptiveCardSizeMode.AUTO_FIT.name
)

data class AnkiFlashcard(
    val id: String = "",
    val deckName: String = "General",
    val front: String = "",
    val back: String = "",
    val hint: String = "",
    val tags: List<String> = emptyList(),
    val intervalDays: Long = 0L,
    val easeFactorPermille: Long = 2500L,
    val repetitions: Long = 0L,
    val lapses: Long = 0L,
    val dueEpochMillis: Long = 0L,
    val cardState: String = "NEW",
    val lastRating: String = "NONE",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val frontImagePath: String = "",
    val backImagePath: String = "",
    val imageSideMode: String = CardImageSideMode.SIDE_SPECIFIC.name,
    val occlusionRectsJson: String = ""
) {
    val occlusionMasks: List<ImageOcclusionMask>
        get() = ImageOcclusionMask.parseList(occlusionRectsJson)

    val effectiveSideMode: CardImageSideMode
        get() {
            val parsed = CardImageSideMode.fromRaw(imageSideMode)
            return if (occlusionRectsJson.isNotBlank() && parsed == CardImageSideMode.SIDE_SPECIFIC && backImagePath.isBlank()) {
                CardImageSideMode.OCCLUDED_FRONT_REVEALED_BACK
            } else {
                parsed
            }
        }

    /**
     * Strictly resolves the image path that should be displayed on the active side of the card
     * (Front when [isFlipped] == false, Back when [isFlipped] == true) so front-only images
     * never leak onto the back side and back-only images never appear on the front side.
     */
    fun imagePathForSide(isFlipped: Boolean): String? {
        return when (effectiveSideMode) {
            CardImageSideMode.FRONT_ONLY -> {
                if (!isFlipped) frontImagePath.takeIf { it.isNotBlank() } else null
            }
            CardImageSideMode.BACK_ONLY -> {
                if (isFlipped) backImagePath.ifBlank { frontImagePath }.takeIf { it.isNotBlank() } else null
            }
            CardImageSideMode.OCCLUDED_FRONT_REVEALED_BACK -> {
                if (!isFlipped) {
                    frontImagePath.ifBlank { backImagePath }.takeIf { it.isNotBlank() }
                } else {
                    backImagePath.ifBlank { frontImagePath }.takeIf { it.isNotBlank() }
                }
            }
            CardImageSideMode.SIDE_SPECIFIC -> {
                if (!isFlipped) {
                    frontImagePath.takeIf { it.isNotBlank() }
                } else {
                    backImagePath.takeIf { it.isNotBlank() }
                }
            }
        }
    }

    /**
     * Whether opaque Image Occlusion masks should be rendered over the image on the current side.
     */
    fun shouldMaskOcclusionsOnSide(isFlipped: Boolean): Boolean {
        return !isFlipped && occlusionMasks.isNotEmpty()
    }

    /**
     * Whether revealed Image Occlusion callout boxes should be highlighted on the back side.
     */
    fun shouldHighlightRevealedOcclusionsOnSide(isFlipped: Boolean): Boolean {
        return isFlipped && occlusionMasks.isNotEmpty() &&
            effectiveSideMode == CardImageSideMode.OCCLUDED_FRONT_REVEALED_BACK
    }
}

data class AnkiPackageImportExportReport(
    val formatLabel: String,
    val cardsProcessed: Int,
    val decksProcessed: Int,
    val mediaFilesProcessed: Int,
    val summaryMessage: String
)

data class LaunchableApp(
    val id: String,
    val label: String,
    val category: String,
    val packageName: String?,
    val icon: ImageVector,
    val fallbackIntent: Intent,
    val iconBitmap: ImageBitmap? = null
)

data class BatteryTelemetry(
    val percentage: Int = 92,
    val charging: Boolean = false,
    val temperatureCelsius: Float = 27.5f,
    val voltageMv: Int = 4120
)

enum class QuickLaunchIconSize(
    val code: String,
    val shortLabel: String,
    val badgeLabel: String,
    val spanCells: Int
) {
    SMALL("S", "1×1 (S)", "1×1", 1),
    MEDIUM("M", "2×2 (M)", "2×2", 2),
    XLARGE("XL", "3×3 (XL)", "3×3", 3);

    companion object {
        fun fromCode(raw: String?): QuickLaunchIconSize {
            if (raw.isNullOrBlank()) return MEDIUM
            return when (raw.trim().uppercase()) {
                "S", "SMALL", "1X1", "1" -> SMALL
                "M", "MEDIUM", "2X2", "2" -> MEDIUM
                "L", "LARGE", "XL", "XLARGE", "3X3", "3" -> XLARGE
                else -> entries.firstOrNull {
                    it.code.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
                } ?: MEDIUM
            }
        }
    }
}

enum class QuickLaunchGridMode(val code: String, val label: String, val columns: Int) {
    ADAPTIVE_BENTO("METRO_6", "6-Col Metro", 6);

    companion object {
        fun fromCode(raw: String?): QuickLaunchGridMode = ADAPTIVE_BENTO
    }
}

data class QuickLaunchAppItem(
    val appId: String,
    val size: QuickLaunchIconSize = QuickLaunchIconSize.MEDIUM
)

enum class DockShapeStyle(
    val code: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    CIRCULAR_PILL(
        code = "CIRCULAR_PILL",
        label = "Circular Pill Dock · Circular Buttons",
        shortLabel = "Circular Pill",
        description = "Capsule pill-shaped dock housing with circular 1:1 buttons"
    ),
    RECTANGULAR_SQUARE(
        code = "RECTANGULAR_SQUARE",
        label = "Rectangular Dock · Square Buttons",
        shortLabel = "Rectangular Square",
        description = "Crisp rectangular dock housing with square buttons"
    );

    companion object {
        fun fromCode(raw: String?): DockShapeStyle =
            entries.firstOrNull {
                it.code.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: CIRCULAR_PILL
    }
}

enum class IconPaddingPreset(
    val label: String,
    val shortBadge: String,
    val dpValue: Int
) {
    NONE("Full-Bleed (0dp)", "0dp", 0),
    SUBTLE("Subtle (3dp)", "3dp", 3),
    BALANCED("Balanced (6dp)", "6dp", 6),
    CLASSIC("Classic (10dp)", "10dp", 10);
}

enum class AppDrawerViewMode(
    val code: String,
    val label: String,
    val shortBadge: String
) {
    LIST("LIST", "List View", "LIST"),
    ICONS("ICONS", "Icons Grid", "ICONS");

    companion object {
        fun fromCode(raw: String?): AppDrawerViewMode =
            entries.firstOrNull {
                it.code.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: LIST
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}


