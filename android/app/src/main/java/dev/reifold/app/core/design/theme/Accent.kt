package dev.reifold.app.core.design.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The user's accent choice. Only the primary roles change; status, priority and
 * danger keep their own semantic colours in every theme.
 */
enum class AccentOption {
    SLATE,
    INDIGO,
    MOSS,
    CLAY,
    ;

    companion object {
        /** Unknown or missing stored values fall back to the neutral default. */
        fun fromStoredName(name: String?): AccentOption =
            entries.firstOrNull { it.name == name } ?: SLATE
    }
}

/** The five primary roles an accent owns in one theme. */
@Immutable
data class AccentTones(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val inversePrimary: Color,
)

internal val LightAccents: Map<AccentOption, AccentTones> = mapOf(
    AccentOption.SLATE to AccentTones(
        primary = Color(0xFF53657E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDCE3EE),
        onPrimaryContainer = Color(0xFF151A22),
        inversePrimary = Color(0xFFA9BBD3),
    ),
    AccentOption.INDIGO to AccentTones(
        primary = Color(0xFF46527C),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDFE1F0),
        onPrimaryContainer = Color(0xFF151A22),
        inversePrimary = Color(0xFFAEB9DC),
    ),
    AccentOption.MOSS to AccentTones(
        primary = Color(0xFF4B6152),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDEE7E0),
        onPrimaryContainer = Color(0xFF151A22),
        inversePrimary = Color(0xFFA7C2B1),
    ),
    AccentOption.CLAY to AccentTones(
        primary = Color(0xFF7A5245),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFF0E2DC),
        onPrimaryContainer = Color(0xFF151A22),
        inversePrimary = Color(0xFFD3AF9F),
    ),
)

internal val DarkAccents: Map<AccentOption, AccentTones> = mapOf(
    AccentOption.SLATE to AccentTones(
        primary = Color(0xFFA9BBD3),
        onPrimary = Color(0xFF1B2430),
        primaryContainer = Color(0xFF3A4656),
        onPrimaryContainer = Color(0xFFE3E9F2),
        inversePrimary = Color(0xFF53657E),
    ),
    AccentOption.INDIGO to AccentTones(
        primary = Color(0xFFAEB9DC),
        onPrimary = Color(0xFF151B2C),
        primaryContainer = Color(0xFF3A4362),
        onPrimaryContainer = Color(0xFFE3E5F4),
        inversePrimary = Color(0xFF46527C),
    ),
    AccentOption.MOSS to AccentTones(
        primary = Color(0xFFA7C2B1),
        onPrimary = Color(0xFF16231B),
        primaryContainer = Color(0xFF35463C),
        onPrimaryContainer = Color(0xFFE0E9E2),
        inversePrimary = Color(0xFF4B6152),
    ),
    AccentOption.CLAY to AccentTones(
        primary = Color(0xFFD3AF9F),
        onPrimary = Color(0xFF2A1B16),
        primaryContainer = Color(0xFF4C3A33),
        onPrimaryContainer = Color(0xFFF2E4DE),
        inversePrimary = Color(0xFF7A5245),
    ),
)

internal val AmoledAccents: Map<AccentOption, AccentTones> = mapOf(
    AccentOption.SLATE to AccentTones(
        primary = Color(0xFFA9BBD3),
        onPrimary = Color(0xFF0D1116),
        primaryContainer = Color(0xFF2A3644),
        onPrimaryContainer = Color(0xFFE3E9F2),
        inversePrimary = Color(0xFF53657E),
    ),
    AccentOption.INDIGO to AccentTones(
        primary = Color(0xFFAEB9DC),
        onPrimary = Color(0xFF0D1116),
        primaryContainer = Color(0xFF2A3048),
        onPrimaryContainer = Color(0xFFE3E5F4),
        inversePrimary = Color(0xFF46527C),
    ),
    AccentOption.MOSS to AccentTones(
        primary = Color(0xFFA7C2B1),
        onPrimary = Color(0xFF0D1116),
        primaryContainer = Color(0xFF26332C),
        onPrimaryContainer = Color(0xFFE0E9E2),
        inversePrimary = Color(0xFF4B6152),
    ),
    AccentOption.CLAY to AccentTones(
        primary = Color(0xFFD3AF9F),
        onPrimary = Color(0xFF0D1116),
        primaryContainer = Color(0xFF382923),
        onPrimaryContainer = Color(0xFFF2E4DE),
        inversePrimary = Color(0xFF7A5245),
    ),
)
