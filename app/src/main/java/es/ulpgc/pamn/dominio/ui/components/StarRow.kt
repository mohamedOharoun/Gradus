package es.ulpgc.pamn.dominio.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.StarFill
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Fila de estrellas de solo lectura (medias y notas ajenas). Recibe el relleno de cada estrella ya
// calculado (`StarFill`) y no decide nada.
// - Para TalkBack es un solo elemento con `description` («4,5 de 5 estrellas»), no cinco iconos.
// - `description = null`: decorativa (el texto de al lado ya lo dice todo).
@Composable
fun StarRow(
    fills: List<StarFill>,
    description: String?,
    starSize: Dp,
    modifier: Modifier = Modifier,
) {
    val semanticsModifier = if (description == null) {
        Modifier.clearAndSetSemantics {}
    } else {
        Modifier.semantics {
            contentDescription = description
            role = Role.Image
        }
    }
    Row(modifier = modifier.then(semanticsModifier)) {
        fills.forEach { fill ->
            Icon(
                painter = painterResource(fill.icon()),
                contentDescription = null,
                modifier = Modifier.size(starSize),
                tint = fill.tint(),
            )
        }
    }
}

@DrawableRes
private fun StarFill.icon(): Int = when (this) {
    StarFill.FULL -> R.drawable.ic_star
    StarFill.HALF -> R.drawable.ic_star_half
    StarFill.EMPTY -> R.drawable.ic_star_outline
}

// Llena y media en el color de la estrella; vacía en el del borde del tema.
@Composable
@ReadOnlyComposable
private fun StarFill.tint(): Color = when (this) {
    StarFill.FULL, StarFill.HALF -> MaterialTheme.colorScheme.tertiary
    StarFill.EMPTY -> MaterialTheme.colorScheme.outline
}

@LightDarkPreviews
@Composable
private fun StarRowPreview() {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(16.dp)) {
                listOf(0.0, 0.5, 2.3, 4.3, 4.5, 5.0).forEach { value ->
                    val average = VisibleAverage.of(value)!!
                    StarRow(
                        fills = average.starFill,
                        description = average.starsDescription().asString(),
                        starSize = 24.dp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                StarRow(fills = StarFill.row(0), description = null, starSize = 14.dp)
            }
        }
    }
}
