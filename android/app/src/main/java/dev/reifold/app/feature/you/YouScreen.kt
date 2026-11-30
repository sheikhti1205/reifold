package dev.reifold.app.feature.you

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.reifold.app.BuildConfig
import dev.reifold.app.R
import dev.reifold.app.core.design.components.BrandMark
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.SectionLabel
import dev.reifold.app.core.design.theme.AccentOption
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.design.theme.ThemeMode
import dev.reifold.app.core.design.theme.accentPreviewColor
import dev.reifold.app.core.preferences.AppearanceSettings

private data class ThemeOption(
    val mode: ThemeMode,
    @param:StringRes val titleRes: Int,
    @param:StringRes val detailRes: Int,
)

private data class AccentChoice(
    val accent: AccentOption,
    @param:StringRes val labelRes: Int,
)

private val ThemeOptions = listOf(
    ThemeOption(ThemeMode.SYSTEM, R.string.theme_system, R.string.theme_system_detail),
    ThemeOption(ThemeMode.LIGHT, R.string.theme_light, R.string.theme_light_detail),
    ThemeOption(ThemeMode.DARK, R.string.theme_dark, R.string.theme_dark_detail),
    ThemeOption(ThemeMode.AMOLED, R.string.theme_amoled, R.string.theme_amoled_detail),
)

private val AccentChoices = listOf(
    AccentChoice(AccentOption.SLATE, R.string.accent_slate),
    AccentChoice(AccentOption.INDIGO, R.string.accent_indigo),
    AccentChoice(AccentOption.MOSS, R.string.accent_moss),
    AccentChoice(AccentOption.CLAY, R.string.accent_clay),
)

@Composable
fun YouScreen(
    appearance: AppearanceSettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    val systemDark = isSystemInDarkTheme()

    ScreenColumn(title = stringResource(R.string.you_title), modifier = modifier) {
        SectionLabel(stringResource(R.string.you_appearance))
        Text(
            text = stringResource(R.string.you_appearance_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            ThemeOptions.forEach { option ->
                ThemeOptionRow(
                    title = stringResource(option.titleRes),
                    detail = stringResource(option.detailRes),
                    selected = appearance.themeMode == option.mode,
                    onClick = { onThemeModeChange(option.mode) },
                )
            }
        }

        SectionLabel(
            text = stringResource(R.string.you_accent),
            modifier = Modifier.padding(top = Spacing.sm),
        )
        Text(
            text = stringResource(R.string.you_accent_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AccentChoices.forEach { choice ->
                AccentSwatch(
                    label = stringResource(choice.labelRes),
                    color = accentPreviewColor(choice.accent, appearance.themeMode, systemDark),
                    selected = appearance.accent == choice.accent,
                    onClick = { onAccentChange(choice.accent) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        SectionLabel(stringResource(R.string.you_about), modifier = Modifier.padding(top = Spacing.sm))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            BrandMark(size = Spacing.xl)
            Text(
                text = stringResource(R.string.you_about_body, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ThemeOptionRow(
    title: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null)
            Spacer(Modifier.width(Spacing.md))
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A single accent choice. The ring is the selection; the fill is the colour the
 * accent takes in the current theme.
 */
@Composable
private fun AccentSwatch(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .size(Spacing.giant)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = CircleShape,
                )
                .padding(Spacing.sm),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color, CircleShape),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
