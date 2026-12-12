package es.ulpgc.pamn.dominio.ui.screens.detail.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.StarFill
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Cinco estrellas para elegir la nota (1 a 5), cada una de 48 dp de zona táctil. Se pintan llenas hasta la
// elegida, con el mismo color que StarRow (las vacías, algo más marcadas porque aquí son lo que se toca). Es un grupo de botones de radio para TalkBack: dice «N estrellas» y,
// en la elegida, «seleccionado». Sin estado propio: `selected` y `onSelect` vienen de fuera.
@Composable
fun ReviewStarPicker(
    selected: Int?,
    onSelect: (stars: Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (1..StarFill.STARS).forEach { stars ->
            val filled = selected != null && stars <= selected
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .selectable(
                        selected = stars == selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(stars) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (filled) R.drawable.ic_star else R.drawable.ic_star_outline),
                    contentDescription = reviewStarDescription(stars).asString(),
                    modifier = Modifier.size(32.dp),
                    // La vacía con `onSurfaceVariant` (como las de la tarjeta): con `outline` se ve muy pálida.
                    tint = if (filled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@LightDarkPreviews
@Composable
private fun ReviewStarPickerPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReviewStarPicker(selected = null, onSelect = {})
                ReviewStarPicker(selected = 3, onSelect = {})
            }
        }
    }
}
