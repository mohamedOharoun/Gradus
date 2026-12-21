package es.ulpgc.pamn.dominio.ui.screens.search

import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.CourseSearchState
import es.ulpgc.pamn.dominio.course.search.DraftCount
import es.ulpgc.pamn.dominio.course.search.FilterSheetState
import es.ulpgc.pamn.dominio.course.search.PublishedWithin
import es.ulpgc.pamn.dominio.course.search.SearchProblem
import es.ulpgc.pamn.dominio.course.search.SearchRequest
import es.ulpgc.pamn.dominio.course.search.SearchStatus
import es.ulpgc.pamn.dominio.course.search.TagSearch
import es.ulpgc.pamn.dominio.course.search.TagSearchStatus
import es.ulpgc.pamn.dominio.course.tag.TagOption
import es.ulpgc.pamn.dominio.data.demoSearchState
import es.ulpgc.pamn.dominio.ui.components.LightDarkPreviews
import es.ulpgc.pamn.dominio.ui.screens.ScreenSearch
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Una preview por estado de la pantalla Buscar, en claro y oscuro, con los cursos del Figma.
// Aparte de ScreenSearch.kt para que ese fichero no crezca con datos de ejemplo.

private val firstPage = SearchStatus.Loading(SearchRequest(CourseQuery.EMPTY, 0))
private val nextPage = SearchStatus.LoadingMore(SearchRequest(CourseQuery.EMPTY, 1))

@Composable
private fun Preview(text: String = "grafos", state: CourseSearchState) {
    GradusTheme {
        ScreenSearch(
            text = text,
            search = state,
            filters = null,
            actions = SearchActions(),
            enrolledIds = setOf("estructuras-de-datos"),
        )
    }
}

@LightDarkPreviews
@Composable
private fun FirstLoadPreview() = Preview(text = "", state = demoSearchState(firstPage, results = emptyList(), total = 0))

@LightDarkPreviews
@Composable
private fun ResultsWithLoadMorePreview() = Preview(state = demoSearchState(hasMore = true))

@LightDarkPreviews
@Composable
private fun SearchingWithResultsPreview() = Preview(state = demoSearchState(firstPage))

@LightDarkPreviews
@Composable
private fun LoadingMorePreview() = Preview(state = demoSearchState(nextPage, hasMore = true))

@LightDarkPreviews
@Composable
private fun LoadMoreFailedPreview() =
    Preview(state = demoSearchState(SearchStatus.MoreFailed(SearchProblem.UNREACHABLE), hasMore = true))

@LightDarkPreviews
@Composable
private fun FailedPreview() = Preview(
    state = demoSearchState(SearchStatus.Failed(SearchProblem.UNREACHABLE), results = emptyList(), total = 0),
)

@LightDarkPreviews
@Composable
private fun EmptyPreview() = Preview(
    text = "zzz",
    state = demoSearchState(results = emptyList(), total = 0, query = CourseQuery(text = "zzz")),
)

// --- Filtros (tarea 7 y Paso 10b) ---

// Dos filtros aplicados: «Filtros 2» y un chip quitable por etiqueta (Figma «3 · Buscar»).
@LightDarkPreviews
@Composable
private fun FiltersAppliedPreview() =
    Preview(state = demoSearchState(query = CourseQuery(text = "grafos", tags = listOf("grafos", "algoritmos"))))

@LightDarkPreviews
@Composable
private fun GuestSearchPreview() {
    GradusTheme {
        ScreenSearch(
            text = "",
            search = demoSearchState(),
            filters = null,
            actions = SearchActions(),
            onBack = {},
            showPreferredTags = false,
        )
    }
}

// La hoja se ve aquí sin ventana (FilterSheetContent): con ModalBottomSheet la preview no la dibuja.
private val sampleFavorites = listOf("grafos", "algoritmos", "kotlin")
private val sampleDataSuggestions = listOf(
    TagOption("estructuras de datos", 1),
    TagOption("bases de datos", 1),
)

private fun sheetOf(
    selected: List<String> = emptyList(),
    author: String = "",
    published: PublishedWithin = PublishedWithin.ANY,
    tagSearch: TagSearch = TagSearch(),
) = FilterSheetState(
    draft = CourseQuery(tags = selected, author = author, published = published),
    tagSearch = tagSearch,
)

@Composable
private fun SheetPreview(
    state: FilterSheetState,
    preferredTags: List<String> = sampleFavorites,
    count: DraftCount = DraftCount.Known(6),
) {
    GradusTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FilterSheetContent(
                state = state,
                count = count,
                actions = SearchActions(),
                onApply = {},
                onClose = {},
                preferredTags = preferredTags,
            )
        }
    }
}

// Mockup 1: favoritas, una elegida («grafos»), escribiendo «datos» con sugerencias.
@LightDarkPreviews
@Composable
private fun SheetWithFavoritesAndSuggestionsPreview() = SheetPreview(
    state = sheetOf(
        selected = listOf("grafos"),
        tagSearch = TagSearch(
            text = "datos",
            status = TagSearchStatus.Loaded("datos", sampleDataSuggestions),
        ),
    ),
    preferredTags = sampleFavorites,
    count = DraftCount.Known(2),
)

// Mockup 2: sin favoritas guardadas y el campo vacío.
@LightDarkPreviews
@Composable
private fun SheetWithoutFavoritesPreview() = SheetPreview(
    state = sheetOf(),
    preferredTags = emptyList(),
    count = DraftCount.Known(6),
)

@LightDarkPreviews
@Composable
private fun SheetTagsLoadingPreview() = SheetPreview(
    state = sheetOf(
        selected = listOf("grafos"),
        tagSearch = TagSearch(text = "dat", status = TagSearchStatus.Loading("dat")),
    ),
)

@LightDarkPreviews
@Composable
private fun SheetTagsNoMatchesPreview() = SheetPreview(
    state = sheetOf(
        tagSearch = TagSearch(text = "rust", status = TagSearchStatus.Loaded("rust", emptyList())),
    ),
)

@LightDarkPreviews
@Composable
private fun SheetTagsFailedPreview() = SheetPreview(
    state = sheetOf(
        tagSearch = TagSearch(text = "dat", status = TagSearchStatus.Failed("dat")),
    ),
)

@LightDarkPreviews
@Composable
private fun SheetAllFavoritesSelectedPreview() = SheetPreview(
    state = sheetOf(selected = sampleFavorites),
    preferredTags = sampleFavorites,
    count = DraftCount.Known(1),
)

// Estrecha y con letra grande (2x): comprueba que los nombres largos se envuelven en dos líneas sin «…».
@Preview(name = "Estrecha 2x claro", widthDp = 320, fontScale = 2f, showBackground = true)
@Preview(
    name = "Estrecha 2x oscuro",
    widthDp = 320,
    fontScale = 2f,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun SheetNarrowLargeFontPreview() = SheetPreview(
    state = sheetOf(
        selected = listOf("grafos"),
        tagSearch = TagSearch(
            text = "datos",
            status = TagSearchStatus.Loaded(
                "datos",
                listOf(TagOption("estructuras de datos avanzadas", 1), TagOption("bases de datos", 12)),
            ),
        ),
    ),
    preferredTags = sampleFavorites,
    count = DraftCount.Known(2),
)

// Creador y fecha elegidos: «Restablecer» activo y «Último año» marcado.
@LightDarkPreviews
@Composable
private fun SheetWithAuthorAndPublishedPreview() = SheetPreview(
    sheetOf(selected = listOf("grafos"), author = "Ana", published = PublishedWithin.LAST_YEAR),
)

// El botón según el recuento del borrador: contando (sin número) y sin resultados (desactivado).
@LightDarkPreviews
@Composable
private fun SheetCountingPreview() = SheetPreview(
    sheetOf(selected = listOf("grafos", "kotlin")),
    count = DraftCount.Counting,
)

@LightDarkPreviews
@Composable
private fun SheetWithNoCoursesPreview() = SheetPreview(
    sheetOf(selected = listOf("grafos", "kotlin")),
    count = DraftCount.Known(0),
)
