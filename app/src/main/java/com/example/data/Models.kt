package com.example.data

import android.content.Intent
import androidx.compose.ui.graphics.vector.ImageVector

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
    val lastReviewDate: String = ""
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
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class LaunchableApp(
    val id: String,
    val label: String,
    val category: String,
    val packageName: String?,
    val icon: ImageVector,
    val fallbackIntent: Intent
)

data class BatteryTelemetry(
    val percentage: Int = 92,
    val charging: Boolean = false,
    val temperatureCelsius: Float = 27.5f,
    val voltageMv: Int = 4120
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
