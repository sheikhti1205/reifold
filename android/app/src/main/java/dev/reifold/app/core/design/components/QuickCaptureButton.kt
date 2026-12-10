package dev.reifold.app.core.design.components

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R

/**
 * The one way into quick capture from a screen header. It is an icon button so the
 * touch target is the platform minimum and the label is read out by a screen
 * reader.
 */
@Composable
fun QuickCaptureButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            painter = painterResource(R.drawable.ic_add),
            contentDescription = stringResource(R.string.capture_new),
        )
    }
}
