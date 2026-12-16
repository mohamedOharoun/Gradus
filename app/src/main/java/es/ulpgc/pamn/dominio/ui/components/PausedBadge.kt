package es.ulpgc.pamn.dominio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Indicador «⏸ Pausado» de un curso que el estudiante ha pausado (recordatorios.md, D6). Mismo estilo
// que EnrolledBadge, en el color secundario del tema. Inicio no lo usa: en «Cursos pausados» el título de
// la sección ya lo dice.
// El icono es decorativo: el texto contiguo ya aporta el significado.
@Composable
fun PausedBadge(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_pause),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = color,
        )
        Text(
            text = stringResource(R.string.course_paused),
            style = MaterialTheme.typography.labelLarge,
            color = color,
        )
    }
}

@LightDarkPreviews
@Composable
private fun PausedBadgePreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            PausedBadge(Modifier.padding(16.dp))
        }
    }
}
