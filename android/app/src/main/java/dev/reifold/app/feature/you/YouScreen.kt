package dev.reifold.app.feature.you

import androidx.annotation.StringRes
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.BuildConfig
import dev.reifold.app.R
import dev.reifold.app.core.design.components.BrandMark
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.SectionLabel
import dev.reifold.app.core.design.theme.AccentOption
import dev.reifold.app.core.design.theme.DisplayDensity
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.design.theme.ThemeMode
import dev.reifold.app.core.design.theme.accentPreviewColor
import dev.reifold.app.core.preferences.AppearanceSettings
import dev.reifold.app.data.backup.BackupProblem
import java.time.LocalDate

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YouScreen(
    appearance: AppearanceSettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentOption) -> Unit,
    onDensityChange: (DisplayDensity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val systemDark = isSystemInDarkTheme()

    ScreenColumn(title = stringResource(R.string.you_title), modifier = modifier) {
        SectionLabel(stringResource(R.string.you_profile))
        ProfileRow()
        Text(
            text = stringResource(R.string.you_profile_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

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

        SectionLabel(
            text = stringResource(R.string.you_density),
            modifier = Modifier.padding(top = Spacing.sm),
        )
        Text(
            text = stringResource(R.string.you_density_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            DisplayDensity.entries.forEach { option ->
                FilterChip(
                    selected = appearance.density == option,
                    onClick = { onDensityChange(option) },
                    label = { Text(stringResource(option.labelRes)) },
                )
            }
        }

        DataSection()

        Module(title = stringResource(R.string.you_help)) {
            HelpItem(
                title = stringResource(R.string.you_help_views_title),
                body = stringResource(R.string.you_help_views_body),
            )
            RowSeparator()
            HelpItem(
                title = stringResource(R.string.you_help_data_title),
                body = stringResource(R.string.you_help_data_body),
            )
            RowSeparator()
            HelpItem(
                title = stringResource(R.string.you_help_backup_title),
                body = stringResource(R.string.you_help_backup_body),
            )
            RowSeparator()
            HelpItem(
                title = stringResource(R.string.you_help_reminder_title),
                body = stringResource(R.string.you_help_reminder_body),
            )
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
private fun ProfileRow(
    viewModel: YouViewModel = viewModel(factory = YouViewModel.Factory),
) {
    val name by viewModel.workspaceName.collectAsStateWithLifecycle()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        BrandMark(size = Spacing.xl)
        Text(
            text = name ?: stringResource(R.string.workspace_personal),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** One short answer in the help list. Static text is help, not a control. */
@Composable
private fun HelpItem(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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

/**
 * Back up and restore, next to the settings that live on the device. Both go
 * through the system file picker, so the app never asks for storage permission
 * and the person chooses where the file lives.
 */
@Composable
private fun DataSection(
    viewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    var pendingRestore by rememberSaveable { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.export(uri) }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) pendingRestore = uri }

    SectionLabel(
        text = stringResource(R.string.you_data),
        modifier = Modifier.padding(top = Spacing.sm),
    )
    Text(
        text = stringResource(R.string.you_data_body),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        OutlinedButton(
            onClick = { exportLauncher.launch("reifold-backup-${LocalDate.now()}.json") },
            modifier = Modifier.weight(1f),
            enabled = status != BackupViewModel.Status.Working,
        ) {
            Text(stringResource(R.string.you_backup))
        }
        OutlinedButton(
            onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
            modifier = Modifier.weight(1f),
            enabled = status != BackupViewModel.Status.Working,
        ) {
            Text(stringResource(R.string.you_restore))
        }
    }
    Text(
        text = stringResource(R.string.you_backup_warning),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    statusMessage(status)?.let { (text, isError) ->
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }

    val restoreUri = pendingRestore
    if (restoreUri != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.you_restore_title)) },
            text = { Text(stringResource(R.string.you_restore_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestore = null
                        viewModel.restore(restoreUri)
                    },
                ) {
                    Text(stringResource(R.string.you_restore_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun statusMessage(status: BackupViewModel.Status): Pair<String, Boolean>? = when (status) {
    BackupViewModel.Status.Idle, BackupViewModel.Status.Working -> null
    BackupViewModel.Status.Exported -> stringResource(R.string.you_backup_done) to false
    BackupViewModel.Status.Restored -> stringResource(R.string.you_restore_done) to false
    BackupViewModel.Status.FileFailed -> stringResource(R.string.you_backup_file_failed) to true
    is BackupViewModel.Status.NotRestored -> stringResource(
        when (status.problem) {
            BackupProblem.NotABackup -> R.string.you_backup_not_a_backup
            BackupProblem.UnsupportedVersion -> R.string.you_backup_newer
            BackupProblem.Corrupt -> R.string.you_backup_corrupt
            BackupProblem.BrokenReferences -> R.string.you_backup_orphaned
        },
    ) to true
}
