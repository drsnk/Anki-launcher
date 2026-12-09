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
    val themeMode: String = "SAGE_DARK",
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

enum class NavigationControlStyle(
    val code: String,
    val label: String,
    val description: String
) {
    CLASSIC_HOME_BUTTON(
        code = "CLASSIC_HOME",
        label = "Classic Home Button",
        description = "Pill-shaped Home button with downward alphabet snap & hold menu"
    ),
    TACTILE_SIDE_WHEEL(
        code = "TACTILE_WHEEL",
        label = "Tactile Side Wheel",
        description = "Neumorphic 3D knurled rotary thumbwheel with inertia, clutch A–Z jump & inward menu"
    );

    companion object {
        fun fromCode(raw: String?): NavigationControlStyle =
            entries.firstOrNull {
                it.code.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: TACTILE_SIDE_WHEEL
    }
}

enum class WheelPersona(
    val code: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String
) {
    HOME(
        code = "HOME",
        label = "Home Persona",
        shortLabel = "Home & Apps",
        subtitle = "Controls app list, A–Z index & quick launcher when on Home"
    ),
    ANKI(
        code = "ANKI",
        label = "Anki Studio Persona",
        shortLabel = "Anki Studio",
        subtitle = "Controls study cards, decks/subdecks & card actions in Anki"
    );

    companion object {
        fun fromCode(raw: String?): WheelPersona =
            entries.firstOrNull {
                it.code.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: HOME
    }
}

enum class WheelGestureSlot(
    val code: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val isRotaryStep: Boolean
) {
    VERTICAL_SCROLL(
        code = "VERTICAL_SCROLL",
        label = "Vertical Scroll / Flick",
        shortLabel = "Scroll / Flick",
        description = "Smooth Y-axis thumbwheel rotation with momentum inertia",
        isRotaryStep = true
    ),
    CLUTCH_HOLD_DRAG(
        code = "CLUTCH_HOLD_DRAG",
        label = "Hold + Vertical Drag (Clutch)",
        shortLabel = "Hold + Drag (Clutch)",
        description = "Press and hold 400ms then drag vertically on the wheel",
        isRotaryStep = true
    ),
    SINGLE_TAP(
        code = "SINGLE_TAP",
        label = "Single Tap",
        shortLabel = "Single Tap",
        description = "Single quick tap on the knurled wheel equator",
        isRotaryStep = false
    ),
    DOUBLE_TAP(
        code = "DOUBLE_TAP",
        label = "Double Tap",
        shortLabel = "Double Tap",
        description = "Two rapid taps on the knurled wheel",
        isRotaryStep = false
    ),
    LONG_PRESS(
        code = "LONG_PRESS",
        label = "Long Press (400ms+)",
        shortLabel = "Long Press",
        description = "Hold for 400ms+ and release without dragging",
        isRotaryStep = false
    ),
    INWARD_SWIPE(
        code = "INWARD_SWIPE",
        label = "Horizontal Swipe Inward",
        shortLabel = "Inward Swipe",
        description = "Swipe horizontally inward from the wheel toward screen center",
        isRotaryStep = false
    );

    fun availableActionsFor(persona: WheelPersona): List<WheelAction> {
        val personaFiltered = WheelAction.entries.filter { action ->
            action == WheelAction.NONE ||
                (persona == WheelPersona.HOME && action.supportsHome) ||
                (persona == WheelPersona.ANKI && action.supportsAnki)
        }
        return if (isRotaryStep) {
            // Put NONE first, then rotary-native actions, then any discrete action
            val rotaryFirst = personaFiltered.filter { it == WheelAction.NONE || it.isRotaryNative }
            val remaining = personaFiltered.filterNot { it == WheelAction.NONE || it.isRotaryNative }
            rotaryFirst + remaining
        } else {
            personaFiltered
        }
    }

    companion object {
        fun fromCode(raw: String?): WheelGestureSlot? =
            entries.firstOrNull {
                it.code.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            }
    }
}

enum class WheelAction(
    val code: String,
    val label: String,
    val shortBadge: String,
    val description: String,
    val supportsHome: Boolean,
    val supportsAnki: Boolean,
    val isRotaryNative: Boolean = false
) {
    NONE(
        code = "NONE",
        label = "None (Disabled)",
        shortBadge = "NONE",
        description = "Disable this wheel gesture completely",
        supportsHome = true,
        supportsAnki = true,
        isRotaryNative = true
    ),
    SCROLL_APPS(
        code = "SCROLL_APPS",
        label = "Scroll Installed Apps",
        shortBadge = "APPS",
        description = "Step through installed apps in alphabetical order",
        supportsHome = true,
        supportsAnki = false,
        isRotaryNative = true
    ),
    JUMP_ALPHABET_AZ(
        code = "JUMP_ALPHABET_AZ",
        label = "Jump Alphabetically (A–Z)",
        shortBadge = "A–Z",
        description = "Jump across starting alphabet letters A–Z",
        supportsHome = true,
        supportsAnki = false,
        isRotaryNative = true
    ),
    LAUNCH_HIGHLIGHTED_APP(
        code = "LAUNCH_HIGHLIGHTED_APP",
        label = "Launch Centered App",
        shortBadge = "OPEN APP",
        description = "Launch the app currently highlighted on the wheel equator",
        supportsHome = true,
        supportsAnki = false
    ),
    SCROLL_ANKI_CARDS(
        code = "SCROLL_ANKI_CARDS",
        label = "Scroll Study Cards",
        shortBadge = "CARDS",
        description = "Scroll forward and backward through flashcards in the active deck",
        supportsHome = false,
        supportsAnki = true,
        isRotaryNative = true
    ),
    SCROLL_ANKI_DECKS(
        code = "SCROLL_ANKI_DECKS",
        label = "Scroll Decks & Subdecks",
        shortBadge = "DECKS",
        description = "Scroll across Anki deck names and subdecks",
        supportsHome = false,
        supportsAnki = true,
        isRotaryNative = true
    ),
    FLIP_ANKI_CARD(
        code = "FLIP_ANKI_CARD",
        label = "Flip Active Flashcard",
        shortBadge = "FLIP",
        description = "Flip between Front prompt and Back answer of the study card",
        supportsHome = false,
        supportsAnki = true
    ),
    REVEAL_ANKI_HINT(
        code = "REVEAL_ANKI_HINT",
        label = "Reveal Card Hint",
        shortBadge = "HINT",
        description = "Reveal the hint on the current flashcard",
        supportsHome = false,
        supportsAnki = true
    ),
    RATE_CARD_GOOD(
        code = "RATE_CARD_GOOD",
        label = "Quick Rate Card: Good",
        shortBadge = "GOOD",
        description = "Rate the active flashcard as Good (or flip first if unflipped)",
        supportsHome = false,
        supportsAnki = true
    ),
    RATE_CARD_AGAIN(
        code = "RATE_CARD_AGAIN",
        label = "Quick Rate Card: Again",
        shortBadge = "AGAIN",
        description = "Rate the active flashcard as Again (or flip first if unflipped)",
        supportsHome = false,
        supportsAnki = true
    ),
    ADD_ANKI_CARD(
        code = "ADD_ANKI_CARD",
        label = "Add New Flashcard (+)",
        shortBadge = "+CARD",
        description = "Open the Anki flashcard creation editor",
        supportsHome = true,
        supportsAnki = true
    ),
    OPEN_ANKI_PACKAGE_HUB(
        code = "OPEN_ANKI_PACKAGE_HUB",
        label = "Open .apkg / .colpkg Hub",
        shortBadge = ".APKG",
        description = "Open the Anki package import & export studio",
        supportsHome = true,
        supportsAnki = true
    ),
    BACK_ACTION(
        code = "BACK_ACTION",
        label = "Universal Back / Close",
        shortBadge = "BACK",
        description = "Close open drawers/menus or step back to Home",
        supportsHome = true,
        supportsAnki = true
    ),
    GO_HOME(
        code = "GO_HOME",
        label = "Return to Home Screen",
        shortBadge = "HOME",
        description = "Return to the primary Home screen and reset scroll",
        supportsHome = true,
        supportsAnki = true
    ),
    OPEN_RADIAL_MENU(
        code = "OPEN_RADIAL_MENU",
        label = "Open Quick Radial Menu",
        shortBadge = "RADIAL",
        description = "Open the quick radial wheel action drawer",
        supportsHome = true,
        supportsAnki = true
    ),
    SWITCH_PERSONA(
        code = "SWITCH_PERSONA",
        label = "Switch Home ↔ Anki Persona",
        shortBadge = "PERSONA",
        description = "Toggle directly between Home Launcher and Anki Studio",
        supportsHome = true,
        supportsAnki = true
    ),
    OPEN_RECENT_APPS(
        code = "OPEN_RECENT_APPS",
        label = "Open Recent Apps Menu",
        shortBadge = "RECENTS",
        description = "Open the recent apps & quick options popover",
        supportsHome = true,
        supportsAnki = true
    ),
    OPEN_QUICK_SETTINGS(
        code = "OPEN_QUICK_SETTINGS",
        label = "Open Quick Settings Hub",
        shortBadge = "Q-SET",
        description = "Open 5G, Torch, Reading Light & system tiles",
        supportsHome = true,
        supportsAnki = true
    ),
    OPEN_LAUNCHER_SETTINGS(
        code = "OPEN_LAUNCHER_SETTINGS",
        label = "Open Launcher Settings",
        shortBadge = "CONFIG",
        description = "Open the Launcher Settings sheet",
        supportsHome = true,
        supportsAnki = true
    );

    companion object {
        fun fromCode(raw: String?): WheelAction? =
            entries.firstOrNull {
                it.code.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            }

        fun defaultHomeMappings(): Map<WheelGestureSlot, WheelAction> = mapOf(
            WheelGestureSlot.VERTICAL_SCROLL to SCROLL_APPS,
            WheelGestureSlot.CLUTCH_HOLD_DRAG to JUMP_ALPHABET_AZ,
            WheelGestureSlot.SINGLE_TAP to LAUNCH_HIGHLIGHTED_APP,
            WheelGestureSlot.DOUBLE_TAP to BACK_ACTION,
            WheelGestureSlot.LONG_PRESS to GO_HOME,
            WheelGestureSlot.INWARD_SWIPE to OPEN_RADIAL_MENU
        )

        fun defaultAnkiMappings(): Map<WheelGestureSlot, WheelAction> = mapOf(
            WheelGestureSlot.VERTICAL_SCROLL to SCROLL_ANKI_CARDS,
            WheelGestureSlot.CLUTCH_HOLD_DRAG to SCROLL_ANKI_DECKS,
            WheelGestureSlot.SINGLE_TAP to FLIP_ANKI_CARD,
            WheelGestureSlot.DOUBLE_TAP to BACK_ACTION,
            WheelGestureSlot.LONG_PRESS to GO_HOME,
            WheelGestureSlot.INWARD_SWIPE to OPEN_RADIAL_MENU
        )
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}


