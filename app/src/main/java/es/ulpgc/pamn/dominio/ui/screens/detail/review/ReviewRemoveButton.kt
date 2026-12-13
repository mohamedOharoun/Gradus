package es.ulpgc.pamn.dominio.ui.screens.detail.review

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.ui.text.asString

// «Eliminar valoración»: botón de texto en `error` (acción destructiva, sin relleno para que no compita con
// Publicar). Mientras se elimina (`removing`) enseña un indicador en `error` con su descripción para TalkBack;
// `enabled = false` mientras haya cualquier envío en vuelo. Zona táctil de 48 dp.
@Composable
fun ReviewRemoveButton(
    removing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val removingDescription = reviewRemovingDescription().asString()
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        // Sin relleno al inicio: el texto queda alineado con el borde del campo de la opinión, no 12 dp dentro.
        contentPadding = PaddingValues(start = 0.dp, end = 12.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        if (removing) {
            // Color explícito: con el botón deshabilitado `LocalContentColor` sería el gris atenuado.
            CircularProgressIndicator(
                modifier = Modifier
                    .size(20.dp)
                    .semantics {
                        contentDescription = removingDescription
                        liveRegion = LiveRegionMode.Polite
                    },
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            Text(text = reviewRemoveText().asString(), style = MaterialTheme.typography.labelLarge)
        }
    }
}
