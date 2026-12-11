package dev.reifold.app.core.design.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private val White = Color(0xFFFFFFFF)
private val Ink = Color(0xFF151A22)
private val InkMuted = Color(0xFF59616D)
private val Slate = Color(0xFF53657E)
private val SlateSoft = Color(0xFFDCE3EE)
private val SlateOnDark = Color(0xFFA9BBD3)
private val ErrorRed = Color(0xFFC34D54)
private val ErrorRedSoft = Color(0xFFFBE7E8)
private val ErrorRedOnDark = Color(0xFFF0B4B8)

internal val LightScheme = lightColorScheme(
    primary = Slate,
    onPrimary = White,
    primaryContainer = SlateSoft,
    onPrimaryContainer = Ink,
    inversePrimary = SlateOnDark,
    secondary = Color(0xFF4A5563),
    onSecondary = White,
    secondaryContainer = Color(0xFFE6EAF0),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF3D6B8F),
    onTertiary = White,
    tertiaryContainer = Color(0xFFDCE7F1),
    onTertiaryContainer = Ink,
    error = ErrorRed,
    onError = White,
    errorContainer = ErrorRedSoft,
    onErrorContainer = Color(0xFF5C1A1E),
    background = White,
    onBackground = Ink,
    surface = White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF7F8FA),
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = White,
    surfaceContainerLow = Color(0xFFFBFCFD),
    surfaceContainer = Color(0xFFF7F8FA),
    surfaceContainerHigh = Color(0xFFF1F3F6),
    surfaceContainerHighest = Color(0xFFEBEEF2),
    outline = Color(0xFFC9D0DA),
    outlineVariant = Color(0xFFE3E7ED),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2B313B),
    inverseOnSurface = Color(0xFFF1F4F8),
)

internal val DarkScheme = darkColorScheme(
    primary = SlateOnDark,
    onPrimary = Color(0xFF1B2430),
    primaryContainer = Color(0xFF3A4656),
    onPrimaryContainer = Color(0xFFE3E9F2),
    inversePrimary = Slate,
    secondary = Color(0xFF9AA7B8),
    onSecondary = Color(0xFF1B2430),
    secondaryContainer = Color(0xFF2C3744),
    onSecondaryContainer = Color(0xFFDCE3EE),
    tertiary = Color(0xFF9DBDD6),
    onTertiary = Color(0xFF152430),
    tertiaryContainer = Color(0xFF2B3D4C),
    onTertiaryContainer = Color(0xFFDCE7F1),
    error = ErrorRedOnDark,
    onError = Color(0xFF3F1417),
    errorContainer = Color(0xFF6E2A2E),
    onErrorContainer = Color(0xFFFBDDDE),
    background = Color(0xFF101318),
    onBackground = Color(0xFFF1F4F8),
    surface = Color(0xFF171C23),
    onSurface = Color(0xFFF1F4F8),
    surfaceVariant = Color(0xFF1D232C),
    onSurfaceVariant = Color(0xFFACB4C1),
    surfaceContainerLowest = Color(0xFF0C0F13),
    surfaceContainerLow = Color(0xFF171C23),
    surfaceContainer = Color(0xFF1D232C),
    surfaceContainerHigh = Color(0xFF242B35),
    surfaceContainerHighest = Color(0xFF2B323D),
    outline = Color(0xFF303946),
    outlineVariant = Color(0xFF252B34),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFF1F4F8),
    inverseOnSurface = Color(0xFF171C23),
)

internal val AmoledScheme = darkColorScheme(
    primary = SlateOnDark,
    onPrimary = Color(0xFF0D1116),
    primaryContainer = Color(0xFF2A3644),
    onPrimaryContainer = Color(0xFFE3E9F2),
    inversePrimary = Slate,
    secondary = Color(0xFF9AA7B8),
    onSecondary = Color(0xFF0D1116),
    secondaryContainer = Color(0xFF1B232D),
    onSecondaryContainer = Color(0xFFDCE3EE),
    tertiary = Color(0xFF9DBDD6),
    onTertiary = Color(0xFF0F1C26),
    tertiaryContainer = Color(0xFF1C2C38),
    onTertiaryContainer = Color(0xFFDCE7F1),
    error = ErrorRedOnDark,
    onError = Color(0xFF2A0C0E),
    errorContainer = Color(0xFF4A1A1D),
    onErrorContainer = Color(0xFFFBDDDE),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F7FA),
    surface = Color(0xFF080A0D),
    onSurface = Color(0xFFF5F7FA),
    surfaceVariant = Color(0xFF101318),
    onSurfaceVariant = Color(0xFFA4ADBA),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF080A0D),
    surfaceContainer = Color(0xFF101318),
    surfaceContainerHigh = Color(0xFF141920),
    surfaceContainerHighest = Color(0xFF1A2028),
    outline = Color(0xFF252B34),
    outlineVariant = Color(0xFF1B2027),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFF5F7FA),
    inverseOnSurface = Color(0xFF0D1116),
)
