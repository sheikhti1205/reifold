package dev.reifold.app.core.design.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Roles that are deliberately separate from the accent: status, priority and
 * failure must never borrow the user's chosen colour. Values are tuned for
 * WCAG AA against the canvas of their own theme and the tone each role fills;
 * [ContrastTest] enforces both.
 */
@Immutable
data class SemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val focus: Color,
)

internal val LightSemanticColors = SemanticColors(
    success = Color(0xFF1F7A52),
    successContainer = Color(0xFFE7F3EC),
    warning = Color(0xFF9A6114),
    warningContainer = Color(0xFFFBF0DE),
    danger = Color(0xFFB23F47),
    dangerContainer = Color(0xFFFBE9EA),
    info = Color(0xFF3D6B8F),
    infoContainer = Color(0xFFE7EFF6),
    focus = Color(0xFF53657E),
)

internal val DarkSemanticColors = SemanticColors(
    success = Color(0xFF6FC79A),
    successContainer = Color(0xFF17302A),
    warning = Color(0xFFE0B25E),
    warningContainer = Color(0xFF33280F),
    danger = Color(0xFFF0B4B8),
    dangerContainer = Color(0xFF3A1D1F),
    info = Color(0xFF9DBDD6),
    infoContainer = Color(0xFF1B2833),
    focus = Color(0xFFA9BBD3),
)

internal val AmoledSemanticColors = DarkSemanticColors.copy(
    successContainer = Color(0xFF0F1F1B),
    warningContainer = Color(0xFF211A09),
    dangerContainer = Color(0xFF261315),
    infoContainer = Color(0xFF111A21),
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }
