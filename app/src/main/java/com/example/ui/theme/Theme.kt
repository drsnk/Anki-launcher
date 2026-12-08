package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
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

val LocalNeuPalette = staticCompositionLocalOf { SageDarkPalette }
val LocalBatteryEcoMode = staticCompositionLocalOf { false }

@Composable
fun NeuAnkiTheme(
    palette: NeuPalette = SageDarkPalette,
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
            onPrimary = Color.White,
            secondary = palette.secondary,
            onSecondary = Color.White,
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
            .border(1.dp, accentBorder ?: palette.borderSubtle, shape)
    }
    return this
        .drawBehind {
            val radiusPx = cornerRadius.toPx()
            val offsetPx = elevation.toPx()
            val cr = CornerRadius(radiusPx, radiusPx)

            // Bottom-Right deep shadow
            drawRoundRect(
                color = palette.darkShadow.copy(alpha = if (palette.isDark) 0.72f else 0.55f),
                topLeft = Offset(offsetPx * 0.75f, offsetPx * 0.75f),
                size = size,
                cornerRadius = cr
            )
            // Top-Left warm light highlight
            drawRoundRect(
                color = palette.lightShadow.copy(alpha = if (palette.isDark) 0.55f else 0.85f),
                topLeft = Offset(-offsetPx * 0.55f, -offsetPx * 0.55f),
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
            // Crisp specular edge highlight
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        accentBorder ?: palette.lightShadow.copy(alpha = 0.8f),
                        accentBorder?.copy(alpha = 0.35f) ?: palette.darkShadow.copy(alpha = 0.4f)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                ),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = cr,
                style = Stroke(width = 1.2.dp.toPx())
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
            .border(1.dp, accentBorder ?: palette.borderSubtle, shape)
    }
    return this
        .clip(shape)
        .drawBehind {
            val radiusPx = cornerRadius.toPx()
            val cr = CornerRadius(radiusPx, radiusPx)
            val strokePx = 2.2.dp.toPx()

            drawRoundRect(
                color = wellColor,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = cr
            )
            // Inner shadow gradient (top-left dark -> bottom-right light)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.darkShadow.copy(alpha = if (palette.isDark) 0.85f else 0.65f),
                        accentBorder ?: palette.lightShadow.copy(alpha = if (palette.isDark) 0.5f else 0.85f)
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
