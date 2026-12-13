package es.ulpgc.pamn.dominio.ui.screens.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.course.search.FilterSheetState
import es.ulpgc.pamn.dominio.course.search.PublishedWithin
import es.ulpgc.pamn.dominio.ui.components.SingleChoiceRow
import es.ulpgc.pamn.dominio.ui.text.asString

// Piezas compartidas de las secciones de la hoja de filtros: título, Creador y Fecha de publicación.
// Etiquetas vive en TagFilterSection.kt. Sin estado: reciben `FilterSheetState` y avisan con
// `SearchActions`. Cada sección va en un `Column` que recibe el `modifier`.

// El título de una sección, con el estilo y el rol de encabezado de todas (TalkBack salta de
// encabezado en encabezado).
@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        modifier = modifier.padding(top = 8.dp, bottom = 8.dp).semantics { heading() },
    )
}

// «Creador»: el campo enseña el creador del borrador, tal como se escribió (decisión B de la tarea 11).
@Composable
fun CreatorSection(state: FilterSheetState, actions: SearchActions, modifier: Modifier = Modifier) {
    Column(modifier) {
        SectionTitle(title = CREATOR_FIELD_DESCRIPTION.asString())
        CreatorField(value = state.draft.author, onValueChange = actions.onAuthorChange)
    }
}

// «Fecha de publicación»: los tres botones del Figma, con la fecha del borrador elegida.
@Composable
fun PublishedSection(state: FilterSheetState, actions: SearchActions, modifier: Modifier = Modifier) {
    Column(modifier) {
        SectionTitle(title = PUBLISHED_SECTION_TITLE.asString())
        SingleChoiceRow(
            options = PublishedWithin.entries,
            selected = state.draft.published,
            label = { publishedLabel(it).asString() },
            onSelect = actions.onPublishedChange,
        )
    }
}
