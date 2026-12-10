package dev.reifold.app.core.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.reifold.app.R
import dev.reifold.app.core.design.formatDate
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.model.CustomFieldType
import dev.reifold.app.data.local.entity.CustomFieldDefinitionEntity
import dev.reifold.app.data.local.entity.CustomFieldValueEntity
import dev.reifold.app.data.repository.CustomFieldRepository
import org.json.JSONArray

/** The three kinds of property value a person types into a single-line field. */
enum class FieldInput { TEXT, NUMBER, URL }

/** The label a property type wears wherever a person chooses or reads it. */
@Composable
fun fieldTypeLabel(type: CustomFieldType): String = stringResource(
    when (type) {
        CustomFieldType.TEXT -> R.string.field_type_text
        CustomFieldType.NUMBER -> R.string.field_type_number
        CustomFieldType.DATE -> R.string.field_type_date
        CustomFieldType.SINGLE_SELECT -> R.string.field_type_single_select
        CustomFieldType.MULTI_SELECT -> R.string.field_type_multi_select
        CustomFieldType.CHECKBOX -> R.string.field_type_checkbox
        CustomFieldType.URL -> R.string.field_type_url
    },
)

/**
 * What a task's value reads as on its row. A missing value says so in the same
 * words everywhere, so an unset property is a fact rather than a blank.
 */
@Composable
fun fieldValueText(type: CustomFieldType, value: CustomFieldValueEntity?): String {
    val none = stringResource(R.string.field_value_none)
    return when (type) {
        CustomFieldType.TEXT, CustomFieldType.URL ->
            value?.textValue?.takeIf { it.isNotEmpty() } ?: none

        CustomFieldType.NUMBER ->
            value?.numberValue?.let(::formatFieldNumber) ?: none

        CustomFieldType.DATE ->
            value?.dateValue?.let { formatDate(it) } ?: none

        CustomFieldType.CHECKBOX -> when (value?.booleanValue) {
            true -> stringResource(R.string.field_value_checked)
            false -> stringResource(R.string.field_value_unchecked)
            null -> none
        }

        CustomFieldType.SINGLE_SELECT -> value?.textValue?.takeIf { it.isNotEmpty() } ?: none

        CustomFieldType.MULTI_SELECT ->
            decodeFieldChoices(value?.jsonValue).joinToString(", ").takeIf { it.isNotEmpty() } ?: none
    }
}

/** Reads a stored multi-select list, tolerating a damaged value as empty. */
fun decodeFieldChoices(json: String?): List<String> {
    if (json.isNullOrEmpty()) return emptyList()
    val array = try {
        JSONArray(json)
    } catch (error: Exception) {
        return emptyList()
    }
    return (0 until array.length()).mapNotNull { index ->
        array.optString(index).takeIf { it.isNotEmpty() }
    }
}

private fun formatFieldNumber(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

/**
 * One typed value over the screen it belongs to. A number is refused unless it
 * parses, a link is refused unless it carries a scheme, and an empty answer
 * clears the value, so the caller never has to tell blank from absent.
 */
@Composable
fun FieldValueDialog(
    title: String,
    label: String,
    initialValue: String,
    maxLength: Int,
    input: FieldInput,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by rememberSaveable { mutableStateOf(initialValue) }
    val blank = value.isBlank()
    val invalid = when (input) {
        FieldInput.TEXT -> false
        FieldInput.NUMBER -> !blank && value.trim().toDoubleOrNull() == null
        FieldInput.URL -> !blank &&
            !(value.trim().startsWith("https://") || value.trim().startsWith("http://"))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (it.length <= maxLength) value = it },
                    label = { Text(label) },
                    singleLine = true,
                    isError = invalid,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = when (input) {
                            FieldInput.TEXT -> KeyboardType.Text
                            FieldInput.NUMBER -> KeyboardType.Decimal
                            FieldInput.URL -> KeyboardType.Uri
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (invalid) {
                    Text(
                        text = stringResource(
                            when (input) {
                                FieldInput.NUMBER -> R.string.field_number_invalid
                                else -> R.string.field_url_invalid
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(value.trim()) },
                enabled = !invalid,
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/** The choices of a multi-select property, any number of them at once. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiSelectFieldDialog(
    title: String,
    choices: List<String>,
    initial: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(initial.toList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                choices.forEach { choice ->
                    val checked = choice in selected
                    FilterChip(
                        selected = checked,
                        onClick = {
                            selected = if (checked) selected - choice else selected + choice
                        },
                        label = { Text(choice) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected.toSet()) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/**
 * A new property for the project. Select types ask for their choices here
 * because a select without choices cannot hold a value; everything else takes
 * one value of its own type when the task is edited.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewFieldDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, CustomFieldType, List<String>) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(CustomFieldType.TEXT) }
    var choicesDraft by rememberSaveable { mutableStateOf("") }

    val selects = type == CustomFieldType.SINGLE_SELECT || type == CustomFieldType.MULTI_SELECT
    val choices = choicesDraft.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    val valid = name.isNotBlank() && (!selects || choices.size >= 2)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.field_new_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        if (it.length <= CustomFieldRepository.NAME_LIMIT) name = it
                    },
                    label = { Text(stringResource(R.string.field_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.field_type_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    CustomFieldType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(fieldTypeLabel(option)) },
                        )
                    }
                }

                if (selects) {
                    OutlinedTextField(
                        value = choicesDraft,
                        onValueChange = { choicesDraft = it },
                        label = { Text(stringResource(R.string.field_choices_label)) },
                        supportingText = { Text(stringResource(R.string.field_choices_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(name.trim(), type, if (selects) choices else emptyList())
                },
                enabled = valid,
            ) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

/**
 * The properties a project defines, with the one destructive action each one
 * carries. Deleting is confirmed by the caller, because it touches every task.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertiesSheet(
    definitions: List<CustomFieldDefinitionEntity>,
    onAdd: () -> Unit,
    onDelete: (CustomFieldDefinitionEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.field_manage_title),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.field_manage_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            definitions.forEach { definition ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = definition.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = fieldTypeLabel(definition.type),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onDelete(definition) }) {
                        Text(stringResource(R.string.action_delete))
                    }
                }
            }

            Button(
                onClick = onAdd,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Spacing.lg),
            ) {
                Text(stringResource(R.string.field_add))
            }
        }
    }
}

/** Used by the task screen so a number edits as the value it was stored as. */
fun fieldNumberForEdit(value: Double): String = formatFieldNumber(value)
