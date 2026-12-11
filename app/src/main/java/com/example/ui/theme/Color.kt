package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * User-selectable theme colors specification.
 * Serialized into `LauncherProfile.themeMode` as `"CUSTOM:#BG,#PRI,#SEC,#TXT"` so the user
 * has complete control over their launcher & Anki study colors without unwanted preset themes.
 */
@Immutable
data class CustomThemeColors(
    val backgroundHex: String = "#141517",
    val primaryHex: String = "#D8DCE2",
    val secondaryHex: String = "#9AA0A8",
    val textHex: String = "#ECEFF4"
) {
    fun serialize(): String =
        "CUSTOM:${normalizeHex(backgroundHex)},${normalizeHex(primaryHex)},${normalizeHex(secondaryHex)},${normalizeHex(textHex)}"

    companion object {
        val Monochrome = CustomThemeColors(
            backgroundHex = "#141517",
            primaryHex = "#D8DCE2",
            secondaryHex = "#9AA0A8",
            textHex = "#ECEFF4"
        )
        val Default = Monochrome

        fun parse(raw: String?): CustomThemeColors {
            if (raw.isNullOrBlank()) return Default
            if (raw.startsWith("CUSTOM:", ignoreCase = true)) {
                val parts = raw.substringAfter(":").split(",")
                if (parts.size >= 4) {
                    return CustomThemeColors(
                        backgroundHex = normalizeHex(parts[0], Default.backgroundHex),
                        primaryHex = normalizeHex(parts[1], Default.primaryHex),
                        secondaryHex = normalizeHex(parts[2], Default.secondaryHex),
                        textHex = normalizeHex(parts[3], Default.textHex)
                    )
                }
            }
            // Migrate any legacy string gracefully to user-customizable colors (defaulting to Monochrome)
            return when (raw) {
                "MONOCHROME", "SAGE_DARK" -> Monochrome
                "WARM_STONE" -> CustomThemeColors(
                    backgroundHex = "#DDD5C7",
                    primaryHex = "#8F5B3C",
                    secondaryHex = "#56735E",
                    textHex = "#2B2620"
                )
                "AMBER_NIGHT" -> CustomThemeColors(
                    backgroundHex = "#1C1713",
                    primaryHex = "#D19248",
                    secondaryHex = "#8E9E71",
                    textHex = "#DFD2C3"
                )
                "NORDIC_DUSK" -> CustomThemeColors(
                    backgroundHex = "#1C2127",
                    primaryHex = "#6B99B8",
                    secondaryHex = "#A388B5",
                    textHex = "#D4DCE4"
                )
                "OLED_ECO" -> CustomThemeColors(
                    backgroundHex = "#121110",
                    primaryHex = "#B59A73",
                    secondaryHex = "#A87765",
                    textHex = "#D4CEC4"
                )
                else -> Default
            }
        }

        fun normalizeHex(input: String, fallback: String = "#D8DCE2"): String {
            val cleaned = input.trim().removePrefix("#").uppercase()
            val validHex = cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'A'..'F' }
            return if (validHex) "#$cleaned" else fallback
        }

        fun hexToColor(hex: String, fallback: Color = Color(0xFFD8DCE2)): Color {
            val norm = normalizeHex(hex, "")
            if (norm.length != 7) return fallback
            return try {
                val rgb = norm.substring(1).toLong(16)
                val r = ((rgb shr 16) and 0xFF).toInt()
                val g = ((rgb shr 8) and 0xFF).toInt()
                val b = (rgb and 0xFF).toInt()
                Color(r, g, b)
            } catch (_: Exception) {
                fallback
            }
        }

        fun colorToHex(color: Color): String {
            val r = (color.red * 255f).roundToInt().coerceIn(0, 255)
            val g = (color.green * 255f).roundToInt().coerceIn(0, 255)
            val b = (color.blue * 255f).roundToInt().coerceIn(0, 255)
            return String.format("#%02X%02X%02X", r, g, b)
        }
    }
}

data class ColorSwatchOption(
    val name: String,
    val hex: String
)

object ThemeColorSwatches {
    val backgroundSwatches: List<ColorSwatchOption> = listOf(
        ColorSwatchOption("Mono Graphite", "#141517"),
        ColorSwatchOption("Obsidian", "#111214"),
        ColorSwatchOption("Mono Paper", "#E5E7EB"),
        ColorSwatchOption("Moss Dark", "#1B211E"),
        ColorSwatchOption("Warm Umber", "#1C1713"),
        ColorSwatchOption("Fjord Slate", "#1A2028"),
        ColorSwatchOption("Plum Night", "#201A24"),
        ColorSwatchOption("Deep Pine", "#14201B"),
        ColorSwatchOption("Warm E-Paper", "#DDD5C7"),
        ColorSwatchOption("Soft Linen", "#E7E2D8")
    )

    val primarySwatches: List<ColorSwatchOption> = listOf(
        ColorSwatchOption("Mono Silver", "#D8DCE2"),
        ColorSwatchOption("Mono Ash", "#B4BAC3"),
        ColorSwatchOption("Eucalyptus", "#72A382"),
        ColorSwatchOption("Amber Gold", "#D19248"),
        ColorSwatchOption("Fjord Blue", "#6B99B8"),
        ColorSwatchOption("Terracotta", "#C46D5E"),
        ColorSwatchOption("Lavender", "#9E84B8"),
        ColorSwatchOption("Seafoam Teal", "#5EA39A"),
        ColorSwatchOption("Warm Flax", "#B89B72"),
        ColorSwatchOption("Soft Ivory", "#D8D2C5")
    )

    val secondarySwatches: List<ColorSwatchOption> = listOf(
        ColorSwatchOption("Mono Pewter", "#9AA0A8"),
        ColorSwatchOption("Mono Slate", "#7A8089"),
        ColorSwatchOption("Warm Ochre", "#C79663"),
        ColorSwatchOption("Sage Leaf", "#82A67C"),
        ColorSwatchOption("Aurora Violet", "#A388B5"),
        ColorSwatchOption("Glacier Cyan", "#6FA3B5"),
        ColorSwatchOption("Coral Clay", "#C77567"),
        ColorSwatchOption("Honey Bronze", "#BA8C52")
    )

    val textSwatches: List<ColorSwatchOption> = listOf(
        ColorSwatchOption("Mono Frost", "#ECEFF4"),
        ColorSwatchOption("Mono Mist", "#C9CED6"),
        ColorSwatchOption("Mono Ink", "#18191C"),
        ColorSwatchOption("Sage Cream", "#D7E0DA"),
        ColorSwatchOption("Warm Flax", "#DFD2C3"),
        ColorSwatchOption("Glacier Mist", "#D4DCE4"),
        ColorSwatchOption("Soft Linen", "#EAE4D8"),
        ColorSwatchOption("Espresso Ink", "#2B2620")
    )
}

@Immutable
data class NeuPalette(
    val specKey: String,
    val customColors: CustomThemeColors,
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
    val batteryHighColor: Color,
    val batteryMediumColor: Color,
    val batteryLowColor: Color,
    val batteryChargingColor: Color,
    val iconFilterDark: Color,
    val iconFilterLight: Color,
    val isDark: Boolean
)

private fun blendColors(c1: Color, c2: Color, ratioC2: Float): Color {
    val t = ratioC2.coerceIn(0f, 1f)
    val inv = 1f - t
    return Color(
        red = (c1.red * inv + c2.red * t).coerceIn(0f, 1f),
        green = (c1.green * inv + c2.green * t).coerceIn(0f, 1f),
        blue = (c1.blue * inv + c2.blue * t).coerceIn(0f, 1f),
        alpha = 1f
    )
}

private fun shiftLuminance(color: Color, delta: Float): Color {
    return Color(
        red = (color.red + delta).coerceIn(0f, 1f),
        green = (color.green + delta).coerceIn(0f, 1f),
        blue = (color.blue + delta).coerceIn(0f, 1f),
        alpha = 1f
    )
}

private fun relativeLuminance(color: Color): Float =
    0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue

/**
 * Dynamically builds a complete neuromorphic palette where every surface, bevel shadow,
 * text hierarchy, SM-2 rating button, and app-icon duotone color filter respects the user's
 * selected theme colors.
 */
fun buildCustomNeuPalette(custom: CustomThemeColors): NeuPalette {
    val bg = CustomThemeColors.hexToColor(custom.backgroundHex, Color(0xFF1B211E))
    val pri = CustomThemeColors.hexToColor(custom.primaryHex, Color(0xFF72A382))
    val sec = CustomThemeColors.hexToColor(custom.secondaryHex, Color(0xFFC79663))
    val rawText = CustomThemeColors.hexToColor(custom.textHex, Color(0xFFD7E0DA))

    val isDark = relativeLuminance(bg) < 0.48f

    // Ensure text remains legible if user switches from dark to light background without changing text swatch
    val textLum = relativeLuminance(rawText)
    val effectiveTextPrimary = when {
        isDark && textLum < 0.35f -> blendColors(rawText, Color(0xFFE6E1D8), 0.78f)
        !isDark && textLum > 0.65f -> blendColors(rawText, Color(0xFF24201C), 0.78f)
        else -> rawText
    }

    val surface = if (isDark) {
        blendColors(shiftLuminance(bg, 0.032f), pri, 0.04f)
    } else {
        blendColors(shiftLuminance(bg, 0.035f), pri, 0.03f)
    }

    val surfaceRecessed = if (isDark) {
        shiftLuminance(bg, -0.035f)
    } else {
        shiftLuminance(bg, -0.055f)
    }

    val lightShadow = if (isDark) {
        blendColors(shiftLuminance(bg, 0.075f), pri, 0.08f)
    } else {
        shiftLuminance(bg, 0.085f)
    }

    val darkShadow = if (isDark) {
        shiftLuminance(bg, -0.07f)
    } else {
        shiftLuminance(bg, -0.14f)
    }

    val tertiary = blendColors(pri, sec, 0.5f)
    val textSecondary = blendColors(effectiveTextPrimary, bg, 0.34f)
    val textMuted = blendColors(effectiveTextPrimary, bg, 0.56f)
    val borderSubtle = blendColors(surface, pri, 0.22f)

    // SM-2 rating colors derived harmoniously from the user's primary & secondary theme colors
    val againColor = blendColors(sec, Color(0xFFC95B50), 0.58f)
    val hardColor = sec
    val goodColor = pri
    val easyColor = tertiary

    // Theme-harmonized battery indicator colors (muted semantic hues blended into the active theme palette)
    val batteryHighColor = if (isDark) {
        blendColors(pri, Color(0xFF6BBF8A), 0.55f)
    } else {
        blendColors(pri, Color(0xFF2F7D4E), 0.62f)
    }
    val batteryMediumColor = if (isDark) {
        blendColors(sec, Color(0xFFD9A44B), 0.60f)
    } else {
        blendColors(sec, Color(0xFFA86F1B), 0.64f)
    }
    val batteryLowColor = if (isDark) {
        blendColors(againColor, Color(0xFFD95B52), 0.62f)
    } else {
        blendColors(againColor, Color(0xFFB53B33), 0.66f)
    }
    val batteryChargingColor = if (isDark) {
        blendColors(pri, Color(0xFF6CC4B2), 0.58f)
    } else {
        blendColors(pri, Color(0xFF287D6D), 0.62f)
    }

    // App Icon Duotone Filter colors strictly derived from the user's selected theme colors
    val iconFilterDark = if (isDark) {
        blendColors(surfaceRecessed, pri, 0.25f)
    } else {
        blendColors(pri, effectiveTextPrimary, 0.32f)
    }
    val iconFilterLight = if (isDark) {
        blendColors(pri, effectiveTextPrimary, 0.28f)
    } else {
        blendColors(bg, pri, 0.22f)
    }

    return NeuPalette(
        specKey = custom.serialize(),
        customColors = custom,
        background = bg,
        surface = surface,
        surfaceRecessed = surfaceRecessed,
        lightShadow = lightShadow,
        darkShadow = darkShadow,
        primary = pri,
        secondary = sec,
        tertiary = tertiary,
        textPrimary = effectiveTextPrimary,
        textSecondary = textSecondary,
        textMuted = textMuted,
        borderSubtle = borderSubtle,
        againColor = againColor,
        hardColor = hardColor,
        goodColor = goodColor,
        easyColor = easyColor,
        batteryHighColor = batteryHighColor,
        batteryMediumColor = batteryMediumColor,
        batteryLowColor = batteryLowColor,
        batteryChargingColor = batteryChargingColor,
        iconFilterDark = iconFilterDark,
        iconFilterLight = iconFilterLight,
        isDark = isDark
    )
}

val DefaultNeuPalette: NeuPalette = buildCustomNeuPalette(CustomThemeColors.Default)

fun paletteForMode(modeSpec: String?): NeuPalette =
    buildCustomNeuPalette(CustomThemeColors.parse(modeSpec))
