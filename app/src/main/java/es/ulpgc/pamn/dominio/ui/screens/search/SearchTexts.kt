package es.ulpgc.pamn.dominio.ui.screens.search

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.CourseSort
import es.ulpgc.pamn.dominio.course.search.SortDirection
import es.ulpgc.pamn.dominio.course.search.SearchProblem
import es.ulpgc.pamn.dominio.ui.text.UiText

// Los textos de la pantalla Buscar, como funciones puras: sin Compose, para probarlas en el
// ordenador (SearchTextsTest) igual que CourseTexts.
// Desde docs/tareas/ajustes.md, paso 9b, devuelven UiText: cada idioma pone sus palabras en strings.xml.

// Título y texto de un aviso de la pantalla (un problema o una lista vacía). Sin texto, `body` es null.
data class SearchMessage(val title: UiText, val body: UiText? = null)

val MORE_FAILED_TEXT: UiText = UiText.of(R.string.search_more_failed)

// --- Orden de los resultados (Paso 7) ---

// Acción del botón de dirección: TalkBack la dice tras su descripción («Toca dos veces para invertir el orden»).
val REVERSE_ORDER_LABEL: UiText = UiText.of(R.string.search_sort_reverse)

// «Fecha», «Valoraciones»: el criterio, tanto en el menú como dentro del botón.
fun sortLabel(sort: CourseSort): UiText = when (sort) {
    CourseSort.DATE -> UiText.of(R.string.search_sort_date)
    CourseSort.RATING -> UiText.of(R.string.search_sort_rating)
}

// El texto visible del desplegable: «Ordenar: Fecha».
fun sortButtonText(sort: CourseSort): UiText = UiText.of(R.string.search_sort_button, sortLabel(sort))

// Lo que lee TalkBack en el botón del desplegable: «Ordenar por Fecha» (como sortButtonDescription de las opiniones).
fun sortMenuDescription(sort: CourseSort): UiText = UiText.of(R.string.search_sort_menu_description, sortLabel(sort))

// Lo que lee TalkBack en el botón de dirección: el orden de ahora dicho con palabras, no con la flecha.
// `when` sin `else`: si aparece un criterio o una dirección nuevos, no compila hasta darle texto.
fun sortOrderDescription(sort: CourseSort, direction: SortDirection): UiText = when (sort) {
    CourseSort.DATE -> when (direction) {
        SortDirection.DESC -> UiText.of(R.string.search_sort_date_desc)
        SortDirection.ASC -> UiText.of(R.string.search_sort_date_asc)
    }
    CourseSort.RATING -> when (direction) {
        SortDirection.DESC -> UiText.of(R.string.search_sort_rating_desc)
        SortDirection.ASC -> UiText.of(R.string.search_sort_rating_asc)
    }
}

// «1 resultado», «8 resultados», «0 resultados» (un plural: cada idioma decide la forma).
fun resultsCountText(count: Int): UiText = UiText.plural(R.plurals.search_results, count)

fun SearchProblem.toText(): SearchMessage = when (this) {
    SearchProblem.UNREACHABLE ->
        SearchMessage(UiText.of(R.string.search_unreachable_title), UiText.of(R.string.search_unreachable_body))
    SearchProblem.SERVER_FAILURE ->
        SearchMessage(UiText.of(R.string.search_server_failure_title), UiText.of(R.string.search_server_failure_body))
}

// Con texto o etiquetas, nada coincide; sin ellas, es que el catálogo está vacío.
// Un texto en blanco cuenta como «sin texto» (CourseQuery.hasText).
fun emptyResultsText(query: CourseQuery): SearchMessage =
    if (query.hasText || query.tags.isNotEmpty()) {
        SearchMessage(UiText.of(R.string.search_no_matches_title), UiText.of(R.string.search_no_matches_body))
    } else {
        SearchMessage(UiText.of(R.string.search_catalog_empty))
    }
