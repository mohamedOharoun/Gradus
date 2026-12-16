// Menú de opciones «⋮» de la ficha (pausar o reanudar el curso, y darse de baja). Lo usan la cabecera
// (CourseDetailHeader) y la barra compacta que aparece al hacer scroll (DetailTabRow).
package es.ulpgc.pamn.dominio.ui.screens.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R

// `paused` decide si la primera opción dice «Pausar curso» o «Reanudar curso». Cada opción cierra el menú
// y avisa una sola vez.
@Composable
internal fun CourseOptionsMenu(
    paused: Boolean,
    onTogglePause: () -> Unit,
    onOpenUnenrollDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.detail_more_options),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(
                            if (paused) R.string.detail_resume_course else R.string.detail_pause_course,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                onClick = {
                    menuExpanded = false
                    onTogglePause()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.detail_unenroll),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    menuExpanded = false
                    onOpenUnenrollDialog()
                },
            )
        }
    }
}
