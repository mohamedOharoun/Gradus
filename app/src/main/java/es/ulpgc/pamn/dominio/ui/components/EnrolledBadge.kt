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

// Indicador «✓ Inscrito» que marca un curso en el que el estudiante ya está inscrito.
// El icono es decorativo: el texto contiguo (y spokenText() en la tarjeta) ya aporta el significado.
@Composable
fun EnrolledBadge(modifier: Modifier = Modifier) {
    val color = GradusTheme.colors.onPublishedContainer
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = color,
        )
        Text(
            text = stringResource(R.string.course_enrolled),
            style = MaterialTheme.typography.labelLarge,
            color = color,
        )
    }
}

@LightDarkPreviews
@Composable
private fun EnrolledBadgePreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            EnrolledBadge(Modifier.padding(16.dp))
        }
    }
}
