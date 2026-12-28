package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class NearChatExtendedColors(
    val connectedSignal: Color,
    val ephemeralAccent: Color,
    val ephemeralContainer: Color,
    val outgoingBubble: Color,
    val onOutgoingBubble: Color,
    val incomingBubble: Color,
    val onIncomingBubble: Color,
    val surfaceElevated: Color,
)

data class ThemeColorOption(
    val id: String,
    val name: String,
    val subtitle: String,
    val primaryColor: Color,
    val containerColor: Color,
)

val AppThemeOptions = listOf(
    ThemeColorOption("cobalt", "Slate Blue", "Calm neutral UI with one balanced accent", Color(0xFF3366CC), Color(0xFFEAF0FB)),
    ThemeColorOption("emerald", "Sage Green", "Quiet natural green accent", Color(0xFF10966B), Color(0xFFE3F5EE)),
    ThemeColorOption("violet", "Soft Indigo", "Refined privacy-first accent", Color(0xFF6B5CE7), Color(0xFFECEAFD)),
    ThemeColorOption("amber", "Warm Ochre", "Soft warm sunlit accent", Color(0xFFC27803), Color(0xFFFEF3D6)),
    ThemeColorOption("rose", "Muted Rose", "Subtle expressive berry accent", Color(0xFFC23B6F), Color(0xFFFCE8EF)),
    ThemeColorOption("cyan", "Mist Teal", "Crisp cool coastal accent", Color(0xFF13849B), Color(0xFFE0F3F7)),
    ThemeColorOption("amoled", "AMOLED Pitch", "Pure black minimal contrast", Color(0xFF7CA4F0), Color(0xFF141820)),
)

private val LightExtendedColors = NearChatExtendedColors(
    connectedSignal = SignalMintLight,
    ephemeralAccent = EphemeralAmberLight,
    ephemeralContainer = EphemeralAmberContainerLight,
    outgoingBubble = CobaltPrimary,
    onOutgoingBubble = OnCobaltPrimary,
    incomingBubble = LightSurface,
    onIncomingBubble = LightOnSurface,
    surfaceElevated = LightSurface,
)

private val DarkExtendedColors = NearChatExtendedColors(
    connectedSignal = SignalMintDark,
    ephemeralAccent = EphemeralAmberDark,
    ephemeralContainer = EphemeralAmberContainerDark,
    outgoingBubble = CobaltContainerDark,
    onOutgoingBubble = OnCobaltContainerDark,
    incomingBubble = DarkSurfaceVariant,
    onIncomingBubble = DarkOnSurface,
    surfaceElevated = DarkSurface,
)

val LocalNearChatColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = OnCobaltPrimary,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = OnCobaltContainer,
    secondary = SlateSecondary,
    onSecondary = OnSlateSecondary,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = OnSlateContainer,
    tertiary = MintTertiary,
    onTertiary = OnMintTertiary,
    tertiaryContainer = MintContainer,
    onTertiaryContainer = OnMintContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = CobaltPrimaryDark,
    onPrimary = OnCobaltPrimaryDark,
    primaryContainer = CobaltContainerDark,
    onPrimaryContainer = OnCobaltContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = OnSlateSecondaryDark,
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = OnSlateContainerDark,
    tertiary = MintTertiaryDark,
    onTertiary = OnMintTertiaryDark,
    tertiaryContainer = MintContainerDark,
    onTertiaryContainer = OnMintContainerDark,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
)

val NearChatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

fun buildThemePalettes(
    theme: String,
    darkTheme: Boolean,
): Pair<ColorScheme, NearChatExtendedColors> {
    val cleanTheme = theme.lowercase().trim()
    val isAmoled = cleanTheme == "amoled"
    val isDark = darkTheme || isAmoled

    return when (cleanTheme) {
        "emerald" -> {
            if (isDark) {
                darkColorScheme(
                    primary = Color(0xFF34D399),
                    onPrimary = Color(0xFF003825),
                    primaryContainer = Color(0xFF064E3B),
                    onPrimaryContainer = Color(0xFFD1FAE5),
                    secondary = Color(0xFFA7F3D0),
                    surface = DarkSurface,
                    background = DarkBackground,
                ) to DarkExtendedColors.copy(
                    outgoingBubble = Color(0xFF064E3B),
                    onOutgoingBubble = Color(0xFFD1FAE5),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF0E9F6E),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFD1FAE5),
                    onPrimaryContainer = Color(0xFF022C22),
                    secondary = Color(0xFF047857),
                    surface = LightSurface,
                    background = LightBackground,
                ) to LightExtendedColors.copy(
                    outgoingBubble = Color(0xFF0E9F6E),
                    onOutgoingBubble = Color.White,
                )
            }
        }
        "violet" -> {
            if (isDark) {
                darkColorScheme(
                    primary = Color(0xFFA78BFA),
                    onPrimary = Color(0xFF2E1065),
                    primaryContainer = Color(0xFF5B21B6),
                    onPrimaryContainer = Color(0xFFEDE9FE),
                    secondary = Color(0xFFC4B5FD),
                    surface = DarkSurface,
                    background = DarkBackground,
                ) to DarkExtendedColors.copy(
                    outgoingBubble = Color(0xFF5B21B6),
                    onOutgoingBubble = Color(0xFFEDE9FE),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF7C3AED),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFEDE9FE),
                    onPrimaryContainer = Color(0xFF2E1065),
                    secondary = Color(0xFF6D28D9),
                    surface = LightSurface,
                    background = LightBackground,
                ) to LightExtendedColors.copy(
                    outgoingBubble = Color(0xFF7C3AED),
                    onOutgoingBubble = Color.White,
                )
            }
        }
        "amber" -> {
            if (isDark) {
                darkColorScheme(
                    primary = Color(0xFFFBBF24),
                    onPrimary = Color(0xFF451A03),
                    primaryContainer = Color(0xFF78350F),
                    onPrimaryContainer = Color(0xFFFEF3C7),
                    secondary = Color(0xFFFDE68A),
                    surface = DarkSurface,
                    background = DarkBackground,
                ) to DarkExtendedColors.copy(
                    outgoingBubble = Color(0xFF78350F),
                    onOutgoingBubble = Color(0xFFFEF3C7),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFFD97706),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFFEF3C7),
                    onPrimaryContainer = Color(0xFF451A03),
                    secondary = Color(0xFFB45309),
                    surface = LightSurface,
                    background = LightBackground,
                ) to LightExtendedColors.copy(
                    outgoingBubble = Color(0xFFD97706),
                    onOutgoingBubble = Color.White,
                )
            }
        }
        "rose" -> {
            if (isDark) {
                darkColorScheme(
                    primary = Color(0xFFFB7185),
                    onPrimary = Color(0xFF4C0519),
                    primaryContainer = Color(0xFF881337),
                    onPrimaryContainer = Color(0xFFFFE4E6),
                    secondary = Color(0xFFFECDD3),
                    surface = DarkSurface,
                    background = DarkBackground,
                ) to DarkExtendedColors.copy(
                    outgoingBubble = Color(0xFF881337),
                    onOutgoingBubble = Color(0xFFFFE4E6),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFFE11D48),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFFFE4E6),
                    onPrimaryContainer = Color(0xFF4C0519),
                    secondary = Color(0xFFBE123C),
                    surface = LightSurface,
                    background = LightBackground,
                ) to LightExtendedColors.copy(
                    outgoingBubble = Color(0xFFE11D48),
                    onOutgoingBubble = Color.White,
                )
            }
        }
        "cyan" -> {
            if (isDark) {
                darkColorScheme(
                    primary = Color(0xFF38BDF8),
                    onPrimary = Color(0xFF082F49),
                    primaryContainer = Color(0xFF155E75),
                    onPrimaryContainer = Color(0xFFCFFAFE),
                    secondary = Color(0xFFBAE6FD),
                    surface = DarkSurface,
                    background = DarkBackground,
                ) to DarkExtendedColors.copy(
                    outgoingBubble = Color(0xFF155E75),
                    onOutgoingBubble = Color(0xFFCFFAFE),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF0891B2),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xFFCFFAFE),
                    onPrimaryContainer = Color(0xFF164E63),
                    secondary = Color(0xFF0E7490),
                    surface = LightSurface,
                    background = LightBackground,
                ) to LightExtendedColors.copy(
                    outgoingBubble = Color(0xFF0891B2),
                    onOutgoingBubble = Color.White,
                )
            }
        }
        "amoled" -> {
            darkColorScheme(
                primary = Color(0xFF38BDF8),
                onPrimary = Color(0xFF082F49),
                primaryContainer = Color(0xFF0F172A),
                onPrimaryContainer = Color(0xFFE0F2FE),
                secondary = Color(0xFF38BDF8),
                surface = Color(0xFF050505),
                onSurface = Color(0xFFF8FAFC),
                surfaceVariant = Color(0xFF121212),
                onSurfaceVariant = Color(0xFF94A3B8),
                background = Color.Black,
                onBackground = Color(0xFFF8FAFC),
                outline = Color(0xFF1E293B),
            ) to DarkExtendedColors.copy(
                surfaceElevated = Color(0xFF0A0A0A),
                incomingBubble = Color(0xFF121212),
                outgoingBubble = Color(0xFF0284C7),
                onOutgoingBubble = Color.White,
            )
        }
        else -> {
            if (isDark) {
                DarkColorScheme to DarkExtendedColors
            } else {
                LightColorScheme to LightExtendedColors
            }
        }
    }
}

@Composable
fun NearChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    appTheme: String = "cobalt",
    content: @Composable () -> Unit,
) {
    val (scheme, extended) = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        val dynScheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        val ext = if (darkTheme) DarkExtendedColors else LightExtendedColors
        dynScheme to ext
    } else {
        buildThemePalettes(appTheme, darkTheme)
    }

    CompositionLocalProvider(LocalNearChatColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = NearChatTypography,
            shapes = NearChatShapes,
            content = content,
        )
    }
}
