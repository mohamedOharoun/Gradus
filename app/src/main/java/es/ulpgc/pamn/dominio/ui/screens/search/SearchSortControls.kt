package es.ulpgc.pamn.dominio.ui.screens.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.search.CourseSort
import es.ulpgc.pamn.dominio.course.search.SortDirection
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.text.asString
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// La fila sobre la lista de resultados (Paso 7): el recuento a la izquierda y, a la derecha, el criterio de
// orden (desplegable) y la dirección (botón). Sin estado propio salvo el menú abierto: avisa con lambdas
// (state hoisting) y quien decide qué orden hay es CourseQuery.
@Composable
fun SearchResultsHeader(
    total: Int,
    sort: CourseSort,
    direction: SortDirection,
    onSortChange: (CourseSort) -> Unit,
    onToggleSortDirection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Si todo cabe, una sola línea con los controles a la derecha; si no (pantalla estrecha o letra
    // grande), los controles bajan juntos a una segunda línea, también a la derecha. Así el recuento
    // nunca se parte dentro de una palabra. Los hijos se leen en este orden: recuento, menú, botón.
    CountAndControls(modifier = modifier.fillMaxWidth()) {
        Text(
            text = resultsCountText(total).asString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            // liveRegion: TalkBack anuncia el número cuando cambia (al acabar cada búsqueda).
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            // weight(1f, fill = false): el botón se mide primero y el menú se queda con lo que sobra,
            // así su texto se parte dentro del botón antes que dejar el botón fuera.
            SortMenu(selected = sort, onSelect = onSortChange, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(4.dp))
            SortDirectionButton(sort = sort, direction = direction, onClick = onToggleSortDirection)
        }
    }
}

// Dos hijos: el recuento y los controles. Caben en una línea (controles a la derecha, centrados en vertical)
// o, si no, en dos (los controles debajo, a la derecha). Se hace aquí y no con FlowRow porque un hijo con
// `weight` de FlowRow no baja a la segunda línea: desaparece (visto en las previews estrechas).
@Composable
private fun CountAndControls(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val count = measurables[0].measure(loose)
        val controls = measurables[1].measure(loose)
        val width = constraints.maxWidth
        val oneLine = count.width + controls.width <= width
        val height = if (oneLine) maxOf(count.height, controls.height) else count.height + controls.height
        layout(width, height) {
            val controlsX = width - controls.width
            if (oneLine) {
                count.placeRelative(0, (height - count.height) / 2)
                controls.placeRelative(controlsX, (height - controls.height) / 2)
            } else {
                count.placeRelative(0, 0)
                controls.placeRelative(controlsX, count.height)
            }
        }
    }
}

// Desplegable del criterio: «Ordenar: Fecha ⌄» y, al tocarlo, los criterios con una marca en el elegido.
// Calcado de OpinionSortMenu.
@Composable
fun SortMenu(
    selected: CourseSort,
    onSelect: (CourseSort) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val description = sortMenuDescription(selected).asString()
    Box(modifier = modifier) {
        TextButton(
            onClick = { expanded = true },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .semantics { contentDescription = description },
        ) {
            Text(text = sortButtonText(selected).asString(), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(2.dp))
            Icon(
                painter = painterResource(R.drawable.ic_arrow_drop_down),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            CourseSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(text = sortLabel(option).asString(), style = MaterialTheme.typography.bodyMedium) },
                    trailingIcon = if (option == selected) {
                        {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

// Botón cuadrado de 48 dp con la dirección: ↓ con DESC y, girada 180°, ↑ con ASC. FilledTonalIconButton
// porque ya trae los colores del tema (secondaryContainer) y el área táctil de un botón; solo se le
// da la forma. TalkBack lee el orden con palabras («Más recientes primero») y, de acción, «Invertir el orden».
@Composable
fun SortDirectionButton(
    sort: CourseSort,
    direction: SortDirection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = sortOrderDescription(sort, direction).asString()
    val reverseLabel = REVERSE_ORDER_LABEL.asString()
    FilledTonalIconButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .size(48.dp)
            // action = null: solo pone la etiqueta y deja el clic del botón.
            .semantics {
                contentDescription = description
                onClick(label = reverseLabel, action = null)
            },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_arrow_downward),
            contentDescription = null,
            modifier = Modifier.size(24.dp).rotate(if (direction == SortDirection.ASC) 180f else 0f),
        )
    }
}

@Composable
private fun HeaderPreview(sort: CourseSort, direction: SortDirection) {
    GradusTheme {
        Surface {
            SearchResultsHeader(
                total = 6,
                sort = sort,
                direction = direction,
                onSortChange = {},
                onToggleSortDirection = {},
            )
        }
    }
}

@LightDarkPreviews
@Composable
private fun DateDescendingPreview() = HeaderPreview(CourseSort.DATE, SortDirection.DESC)

@LightDarkPreviews
@Composable
private fun RatingAscendingPreview() = HeaderPreview(CourseSort.RATING, SortDirection.ASC)

// Pantalla estrecha y letra grande: los controles bajan juntos a una segunda línea y el recuento queda entero.
@Preview(name = "360 dp, letra 1,5", widthDp = 360, fontScale = 1.5f, locale = "es")
@Composable
private fun NarrowLargeFontPreview() = HeaderPreview(CourseSort.RATING, SortDirection.ASC)

// Letra al doble: nada queda cortado ni oculto (el texto del menú puede partirse dentro de su botón).
@Preview(name = "360 dp, letra 2,0", widthDp = 360, fontScale = 2.0f, locale = "es")
@Composable
private fun NarrowHugeFontPreview() = HeaderPreview(CourseSort.RATING, SortDirection.ASC)
