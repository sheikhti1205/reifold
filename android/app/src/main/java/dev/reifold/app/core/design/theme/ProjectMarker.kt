package dev.reifold.app.core.design.theme

import androidx.compose.ui.graphics.Color
import dev.reifold.app.core.model.ProjectColour

/**
 * The dot a project can carry in the directory. It is decoration on top of the
 * name, never a second meaning, so it does not change with the theme. Each value
 * stays visible on true white and on charcoal.
 */
internal fun projectMarker(colour: ProjectColour): Color = when (colour) {
    ProjectColour.SLATE -> Color(0xFF5C6F8A)
    ProjectColour.INDIGO -> Color(0xFF5A6796)
    ProjectColour.MOSS -> Color(0xFF5C7A64)
    ProjectColour.CLAY -> Color(0xFF8F5F4A)
}
