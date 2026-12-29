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
    val isGlassTheme: Boolean = false,
    val glassBorder: Color = Color.Transparent,
    val glassOverlay: Color = Color.Transparent,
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
    ThemeColorOption("liquid_glass", "Liquid Glass", "Translucent luminous glass surfaces", Color(0xFF4F8FF7), Color(0xFFDCEBFF)),
    ThemeColorOption("frosted_glass", "Frosted Glass", "Soft matte ice-glass finish", Color(0xFF5D7A99), Color(0xFFE6EDF5)),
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
        "liquid_glass" -> {
            if (isDark) {
                darkColorScheme(
                    primary = Color(0xFF7CC4FF),
                    onPrimary = Color(0xFF042642),
                    primaryContainer = Color(0x99203A5C),
                    onPrimaryContainer = Color(0xFFEAF5FF),
                    secondary = Color(0xFF9ED6FF),
                    secondaryContainer = Color(0x881D3149),
                    onSecondaryContainer = Color(0xFFDCEEFF),
                    background = Color(0xFF0A1422),
                    onBackground = Color(0xFFF1F6FD),
                    surface = Color(0xCC122136),
                    onSurface = Color(0xFFF1F6FD),
                    surfaceVariant = Color(0xB31B2F4B),
                    onSurfaceVariant = Color(0xFFC0D4EC),
                    outline = Color(0x6689B8F0),
                    outlineVariant = Color(0x4475A5DE),
                ) to DarkExtendedColors.copy(
                    outgoingBubble = Color(0xD92B6CD4),
                    onOutgoingBubble = Color(0xFFFFFFFF),
                    incomingBubble = Color(0xBA1A2D46),
                    onIncomingBubble = Color(0xFFF1F6FD),
                    surfaceElevated = Color(0xC7162840),
                    isGlassTheme = true,
                    glassBorder = Color(0x52B7DBFF),
                    glassOverlay = Color(0x1EFFFFFF),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF286FE5),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xCCDCEEFF),
                    onPrimaryContainer = Color(0xFF0E2F66),
                    secondary = Color(0xFF3E78A8),
                    secondaryContainer = Color(0xC7E5F2FF),
                    onSecondaryContainer = Color(0xFF15385A),
                    background = Color(0xFFE8F1FC),
                    onBackground = Color(0xFF0E1B2D),
                    surface = Color(0xCCF7FBFF),
                    onSurface = Color(0xFF0E1B2D),
                    surfaceVariant = Color(0xB8E6F0FC),
                    onSurfaceVariant = Color(0xFF3B506B),
                    outline = Color(0x6687A8D6),
                    outlineVariant = Color(0x449CB7DD),
                ) to LightExtendedColors.copy(
                    outgoingBubble = Color(0xE03174E8),
                    onOutgoingBubble = Color.White,
                    incomingBubble = Color(0xD9FFFFFF),
                    onIncomingBubble = Color(0xFF0E1B2D),
                    surfaceElevated = Color(0xD4F8FCFF),
                    isGlassTheme = true,
                    glassBorder = Color(0xA6FFFFFF),
                    glassOverlay = Color(0x38FFFFFF),
                )
            }
        }
        "frosted_glass" -> {
            if (isDark) {
                darkColorScheme(
                    primary = Color(0xFFA6C0DE),
                    onPrimary = Color(0xFF102033),
                    primaryContainer = Color(0xA8263445),
                    onPrimaryContainer = Color(0xFFE8EFF7),
                    secondary = Color(0xFFB8C9DC),
                    secondaryContainer = Color(0x99232E3C),
                    onSecondaryContainer = Color(0xFFDCE4EE),
                    background = Color(0xFF11161D),
                    onBackground = Color(0xFFECF1F7),
                    surface = Color(0xCC1B222C),
                    onSurface = Color(0xFFECF1F7),
                    surfaceVariant = Color(0xB827313F),
                    onSurfaceVariant = Color(0xFFBBC7D6),
                    outline = Color(0x559BB0C9),
                    outlineVariant = Color(0x388AA0B8),
                ) to DarkExtendedColors.copy(
                    outgoingBubble = Color(0xD14A6B8E),
                    onOutgoingBubble = Color(0xFFF6F9FC),
                    incomingBubble = Color(0xBF252E3B),
                    onIncomingBubble = Color(0xFFECF1F7),
                    surfaceElevated = Color(0xC9212935),
                    isGlassTheme = true,
                    glassBorder = Color(0x3CDDE7F2),
                    glassOverlay = Color(0x14FFFFFF),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF476382),
                    onPrimary = Color.White,
                    primaryContainer = Color(0xCCDFE7F0),
                    onPrimaryContainer = Color(0xFF1E2D3D),
                    secondary = Color(0xFF5D738C),
                    secondaryContainer = Color(0xC7E7EDF4),
                    onSecondaryContainer = Color(0xFF283747),
                    background = Color(0xFFECEFF4),
                    onBackground = Color(0xFF16202B),
                    surface = Color(0xCFF5F7FA),
                    onSurface = Color(0xFF16202B),
                    surfaceVariant = Color(0xBFE6EBF2),
                    onSurfaceVariant = Color(0xFF4B5B6E),
                    outline = Color(0x5991A4BA),
                    outlineVariant = Color(0x3D9AAEC4),
                ) to LightExtendedColors.copy(
                    outgoingBubble = Color(0xDE4D6B8C),
                    onOutgoingBubble = Color.White,
                    incomingBubble = Color(0xD6F8FAFC),
                    onIncomingBubble = Color(0xFF16202B),
                    surfaceElevated = Color(0xD9F4F7FA),
                    isGlassTheme = true,
                    glassBorder = Color(0x99FFFFFF),
                    glassOverlay = Color(0x2EFFFFFF),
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
