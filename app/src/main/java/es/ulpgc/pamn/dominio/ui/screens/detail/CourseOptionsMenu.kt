// Barra superior de la cabecera del curso y menú de opciones (pausar o darse de baja).
package es.ulpgc.pamn.dominio.ui.screens.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.components.BackButton

@Composable
internal fun HeaderTopBar(
    showMenu: Boolean,
    onBack: () -> Unit,
    onOpenUnenrollDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(onClick = onBack)
        if (showMenu) {
            CourseOptionsMenu(onOpenUnenrollDialog = onOpenUnenrollDialog)
        }
    }
}

@Composable
internal fun CourseOptionsMenu(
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
            // Decisión C-6: «Pausar curso» es provisional y solo cierra el menú.
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.detail_pause_course),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                onClick = { menuExpanded = false },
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
