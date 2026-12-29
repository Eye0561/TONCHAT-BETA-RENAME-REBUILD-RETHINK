package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNearChatColors

/**
 * Ambient layered gradient backdrop for Liquid Glass and Frosted Glass themes,
 * falling back cleanly to the solid Material 3 background for classic palettes.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val extended = LocalNearChatColors.current
    val baseBg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg),
    ) {
        if (extended.isGlassTheme) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.14f),
                            baseBg,
                            secondary.copy(alpha = 0.12f),
                        ),
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.24f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.14f),
                        radius = size.maxDimension * 0.48f,
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.14f),
                    radius = size.maxDimension * 0.48f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tertiary.copy(alpha = 0.18f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.42f),
                        radius = size.maxDimension * 0.42f,
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.42f),
                    radius = size.maxDimension * 0.42f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondary.copy(alpha = 0.20f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.32f, size.height * 0.86f),
                        radius = size.maxDimension * 0.44f,
                    ),
                    center = Offset(size.width * 0.32f, size.height * 0.86f),
                    radius = size.maxDimension * 0.44f,
                )
            }
        }
        content()
    }
}

@Composable
fun glassScaffoldContainerColor(): Color {
    val extended = LocalNearChatColors.current
    return if (extended.isGlassTheme) Color.Transparent else MaterialTheme.colorScheme.background
}

@Composable
fun glassBarContainerColor(): Color {
    val extended = LocalNearChatColors.current
    return if (extended.isGlassTheme) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.surface
    }
}

@Composable
fun glassCardColors(
    isSelected: Boolean = false,
    accent: Boolean = false,
): CardColors {
    val extended = LocalNearChatColors.current
    val baseContainer = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extended.isGlassTheme) 0.56f else 0.45f)
        accent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extended.isGlassTheme) 0.62f else 1f)
        extended.isGlassTheme -> MaterialTheme.colorScheme.surface.copy(alpha = 0.68f)
        else -> MaterialTheme.colorScheme.surface
    }
    return CardDefaults.cardColors(containerColor = baseContainer)
}

@Composable
fun glassCardBorder(isSelected: Boolean = false): BorderStroke? {
    val extended = LocalNearChatColors.current
    return when {
        isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
        extended.isGlassTheme -> BorderStroke(1.dp, extended.glassBorder)
        else -> null
    }
}

@Composable
fun glassCardElevation(isSelected: Boolean = false): androidx.compose.material3.CardElevation {
    val extended = LocalNearChatColors.current
    return CardDefaults.cardElevation(
        defaultElevation = if (isSelected || extended.isGlassTheme) 0.dp else 1.dp
    )
}

@Composable
fun glassOutlinedFieldColors(): TextFieldColors {
    val extended = LocalNearChatColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = if (extended.isGlassTheme) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.70f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        unfocusedContainerColor = if (extended.isGlassTheme) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.58f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        focusedBorderColor = if (extended.isGlassTheme) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
        } else {
            MaterialTheme.colorScheme.primary
        },
        unfocusedBorderColor = if (extended.isGlassTheme) {
            extended.glassBorder
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
    )
}
