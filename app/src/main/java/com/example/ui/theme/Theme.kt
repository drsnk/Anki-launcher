package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalNeuPalette = compositionLocalOf { DefaultNeuPalette }
val LocalBatteryEcoMode = compositionLocalOf { false }

@Composable
fun NeuAnkiTheme(
    palette: NeuPalette = DefaultNeuPalette,
    batteryEcoMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.background,
            secondary = palette.secondary,
            onSecondary = palette.background,
            tertiary = palette.tertiary,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceRecessed,
            onSurfaceVariant = palette.textSecondary,
            error = palette.againColor
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.background,
            secondary = palette.secondary,
            onSecondary = palette.background,
            tertiary = palette.tertiary,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceRecessed,
            onSurfaceVariant = palette.textSecondary,
            error = palette.againColor
        )
    }

    CompositionLocalProvider(
        LocalNeuPalette provides palette,
        LocalBatteryEcoMode provides batteryEcoMode
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}

/**
 * High-performance Neuromorphic Raised Surface modifier.
 * Uses hardware-accelerated vector drawBehind primitives instead of expensive blur masks
 * to achieve tactile dual-shadow extrusion with minimal GPU & battery impact.
 */
fun Modifier.neuRaised(
    palette: NeuPalette,
    cornerRadius: Dp = 20.dp,
    elevation: Dp = 6.dp,
    ecoMode: Boolean = false,
    surfaceColor: Color = palette.surface,
    accentBorder: Color? = null
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    if (ecoMode) {
        return this
            .clip(shape)
            .background(surfaceColor, shape)
            .border(1.dp, (accentBorder ?: palette.borderSubtle).copy(alpha = 0.75f), shape)
    }
    return this
        .drawBehind {
            val radiusPx = cornerRadius.toPx()
            val offsetPx = elevation.toPx()
            val cr = CornerRadius(radiusPx, radiusPx)

            // Bottom-Right soft matte shadow
            drawRoundRect(
                color = palette.darkShadow.copy(alpha = if (palette.isDark) 0.58f else 0.45f),
                topLeft = Offset(offsetPx * 0.7f, offsetPx * 0.7f),
                size = size,
                cornerRadius = cr
            )
            // Top-Left warm low-glare highlight
            drawRoundRect(
                color = palette.lightShadow.copy(alpha = if (palette.isDark) 0.42f else 0.68f),
                topLeft = Offset(-offsetPx * 0.5f, -offsetPx * 0.5f),
                size = size,
                cornerRadius = cr
            )
            // Main tactile body with subtle diagonal bevel gradient
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        surfaceColor,
                        palette.background
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                ),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = cr
            )
            // Soft matte edge highlight (reduced glare for eye comfort)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        accentBorder?.copy(alpha = 0.75f) ?: palette.lightShadow.copy(alpha = 0.62f),
                        accentBorder?.copy(alpha = 0.28f) ?: palette.darkShadow.copy(alpha = 0.32f)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                ),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = cr,
                style = Stroke(width = 1.1.dp.toPx())
            )
        }
        .clip(shape)
}

/**
 * High-performance Neuromorphic Recessed / Pressed Well modifier.
 * Renders an inset shadow well for active buttons, search bars, and flashcard wells.
 */
fun Modifier.neuPressed(
    palette: NeuPalette,
    cornerRadius: Dp = 18.dp,
    ecoMode: Boolean = false,
    wellColor: Color = palette.surfaceRecessed,
    accentBorder: Color? = null
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    if (ecoMode) {
        return this
            .clip(shape)
            .background(wellColor, shape)
            .border(1.dp, (accentBorder ?: palette.borderSubtle).copy(alpha = 0.75f), shape)
    }
    return this
        .clip(shape)
        .drawBehind {
            val radiusPx = cornerRadius.toPx()
            val cr = CornerRadius(radiusPx, radiusPx)
            val strokePx = 1.8.dp.toPx()

            drawRoundRect(
                color = wellColor,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = cr
            )
            // Soft inner shadow gradient (top-left dark -> bottom-right warm matte highlight)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.darkShadow.copy(alpha = if (palette.isDark) 0.72f else 0.52f),
                        accentBorder?.copy(alpha = 0.75f) ?: palette.lightShadow.copy(alpha = if (palette.isDark) 0.42f else 0.68f)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                ),
                topLeft = Offset(strokePx / 2f, strokePx / 2f),
                size = Size(size.width - strokePx, size.height - strokePx),
                cornerRadius = cr,
                style = Stroke(width = strokePx)
            )
        }
}
