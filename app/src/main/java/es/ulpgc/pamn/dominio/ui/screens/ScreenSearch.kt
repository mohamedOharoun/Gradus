package es.ulpgc.pamn.dominio.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.search.CourseSearchState
import es.ulpgc.pamn.dominio.course.search.FilterSheetState
import es.ulpgc.pamn.dominio.ui.components.BackButton
import es.ulpgc.pamn.dominio.ui.components.SearchField
import es.ulpgc.pamn.dominio.ui.screens.search.FilterBar
import es.ulpgc.pamn.dominio.ui.screens.search.FilterSheet
import es.ulpgc.pamn.dominio.ui.screens.search.SearchActions
import es.ulpgc.pamn.dominio.ui.screens.search.SearchResultsContent

// El margen de los lados de la pantalla.
private val ScreenMargin = 20.dp

// Pestaña Buscar (Figma «3 · Buscar»), sin estado: pinta lo que recibe y avisa con `actions`.
// `text` es lo que hay en la caja (se está tecleando); `search`, la consulta aplicada y sus resultados;
// `filters`, la hoja de filtros (`null` = cerrada), cuyo botón dice cuántos cursos daría el borrador
// (`count`, calculado aquí con `text` y `search` para que la hoja no tenga estado). Si `onBack` no
// es `null`, pinta el botón de atrás encima del título (modo invitado). Las previews están en search/ScreenSearchPreviews.kt.
@Composable
fun ScreenSearch(
    text: String,
    search: CourseSearchState,
    filters: FilterSheetState?,
    actions: SearchActions,
    modifier: Modifier = Modifier,
    enrolledIds: Set<String> = emptySet(),
    preferredTags: List<String> = emptyList(),
    onBack: (() -> Unit)? = null,
    showPreferredTags: Boolean = true,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // El margen de los lados no va en la columna sino en cada hijo: la fila de filtros ocupa todo el
        // ancho y lo lleva como relleno interior, así los chips que no caben pasan por debajo del borde
        // de la pantalla en lugar de cortarse en el margen.
        val margin = Modifier.padding(horizontal = ScreenMargin)
        Column(Modifier.safeDrawingPadding()) {
            if (onBack != null) {
                BackButton(onClick = onBack, modifier = margin.padding(top = 12.dp))
            }
            Text(
                text = stringResource(R.string.search_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = margin.padding(top = if (onBack != null) 12.dp else 24.dp, bottom = 16.dp).semantics { heading() },
            )
            SearchField(value = text, onValueChange = actions.onTextChange, onSearch = actions.onSearch, modifier = margin)
            FilterBar(
                activeFilters = search.query.activeFilters,
                actions = actions,
                contentPadding = PaddingValues(horizontal = ScreenMargin),
            )
            SearchResultsContent(
                search = search,
                actions = actions,
                enrolledIds = enrolledIds,
                modifier = margin.weight(1f).fillMaxWidth(),
            )
        }
        // La hoja es una ventana aparte que se dibuja encima: da igual en qué sitio del árbol se ponga.
        filters?.let {
            FilterSheet(
                state = it,
                count = it.count(text, search),
                actions = actions,
                preferredTags = preferredTags,
                showPreferredTags = showPreferredTags,
            )
        }
    }
}
