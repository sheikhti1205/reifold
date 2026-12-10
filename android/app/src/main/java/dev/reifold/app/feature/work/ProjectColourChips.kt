package dev.reifold.app.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.reifold.app.R
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.design.theme.projectMarker
import dev.reifold.app.core.model.ProjectColour

/**
 * One choice in the marker set. The dot is decoration on the label, never the only
 * signal, so the name stays readable to anyone who cannot tell the colours apart.
 */
@Composable
internal fun ColourChoice(
    selected: Boolean,
    label: String,
    marker: ProjectColour?,
    onSelect: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onSelect,
        label = { Text(label) },
        leadingIcon = if (marker == null) {
            null
        } else {
            {
                Box(
                    modifier = Modifier
                        .padding(end = Spacing.xs)
                        .size(10.dp)
                        .background(projectMarker(marker), CircleShape),
                )
            }
        },
    )
}

/** The chip label for a marker, so the dot and the name always agree. */
internal fun ProjectColour.labelRes(): Int = when (this) {
    ProjectColour.SLATE -> R.string.accent_slate
    ProjectColour.INDIGO -> R.string.accent_indigo
    ProjectColour.MOSS -> R.string.accent_moss
    ProjectColour.CLAY -> R.string.accent_clay
}
