package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class NeuThemeMode(val label: String, val subtitle: String) {
    SAGE_DARK("Forest Sage", "Low-blue-light dark sage for eye comfort"),
    WARM_STONE("Warm E-Stone", "Daylight paper-stone with zero glare"),
    OLED_ECO("OLED Obsidian", "Deep obsidian for maximum battery life")
}

@Immutable
data class NeuPalette(
    val mode: NeuThemeMode,
    val background: Color,
    val surface: Color,
    val surfaceRecessed: Color,
    val lightShadow: Color,
    val darkShadow: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val borderSubtle: Color,
    val againColor: Color,
    val hardColor: Color,
    val goodColor: Color,
    val easyColor: Color,
    val isDark: Boolean
)

val SageDarkPalette = NeuPalette(
    mode = NeuThemeMode.SAGE_DARK,
    background = Color(0xFF1E2522),
    surface = Color(0xFF232B27),
    surfaceRecessed = Color(0xFF181E1B),
    lightShadow = Color(0xFF2E3833),
    darkShadow = Color(0xFF111614),
    primary = Color(0xFF7DA98C),
    secondary = Color(0xFFD8A46B),
    tertiary = Color(0xFF78A3B2),
    textPrimary = Color(0xFFE7EFEA),
    textSecondary = Color(0xFFAAB8B0),
    textMuted = Color(0xFF6E7D75),
    borderSubtle = Color(0xFF333F3A),
    againColor = Color(0xFFD9776C),
    hardColor = Color(0xFFD8A46B),
    goodColor = Color(0xFF7DA98C),
    easyColor = Color(0xFF78A3B2),
    isDark = true
)

val WarmStonePalette = NeuPalette(
    mode = NeuThemeMode.WARM_STONE,
    background = Color(0xFFE4DFD7),
    surface = Color(0xFFE9E4DC),
    surfaceRecessed = Color(0xFFD8D2C8),
    lightShadow = Color(0xFFF7F4EE),
    darkShadow = Color(0xFFC2BCB2),
    primary = Color(0xFF476E58),
    secondary = Color(0xFFB86B43),
    tertiary = Color(0xFF3F6A78),
    textPrimary = Color(0xFF232A26),
    textSecondary = Color(0xFF525D57),
    textMuted = Color(0xFF7B857F),
    borderSubtle = Color(0xFFD0C9BE),
    againColor = Color(0xFFB84A3E),
    hardColor = Color(0xFFB86B43),
    goodColor = Color(0xFF476E58),
    easyColor = Color(0xFF3F6A78),
    isDark = false
)

val OledEcoPalette = NeuPalette(
    mode = NeuThemeMode.OLED_ECO,
    background = Color(0xFF0E1210),
    surface = Color(0xFF141A17),
    surfaceRecessed = Color(0xFF090C0B),
    lightShadow = Color(0xFF1E2622),
    darkShadow = Color(0xFF050706),
    primary = Color(0xFF669E80),
    secondary = Color(0xFFC6925A),
    tertiary = Color(0xFF648F9E),
    textPrimary = Color(0xFFDCE5DF),
    textSecondary = Color(0xFF93A39A),
    textMuted = Color(0xFF5A6860),
    borderSubtle = Color(0xFF232D28),
    againColor = Color(0xFFC96B60),
    hardColor = Color(0xFFC6925A),
    goodColor = Color(0xFF669E80),
    easyColor = Color(0xFF648F9E),
    isDark = true
)

fun paletteForMode(modeName: String): NeuPalette = when (modeName) {
    NeuThemeMode.WARM_STONE.name -> WarmStonePalette
    NeuThemeMode.OLED_ECO.name -> OledEcoPalette
    else -> SageDarkPalette
}
