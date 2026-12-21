package es.ulpgc.pamn.dominio.ui.screens

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.CourseSearchState
import es.ulpgc.pamn.dominio.course.search.FilterSheetState
import es.ulpgc.pamn.dominio.course.search.SearchRequest
import es.ulpgc.pamn.dominio.course.search.SearchStatus
import es.ulpgc.pamn.dominio.data.demoSearchResults
import es.ulpgc.pamn.dominio.ui.components.spokenText
import es.ulpgc.pamn.dominio.ui.screens.search.SearchActions
import es.ulpgc.pamn.dominio.ui.testing.inSpanish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme

// Ayudas compartidas entre los tests instrumentados de ScreenSearch.

internal val searchLoading = SearchStatus.Loading(SearchRequest(CourseQuery.EMPTY, 0))

internal val searchLiveRegionPolite =
    SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

internal fun ComposeContentTestRule.showSearch(
    search: CourseSearchState,
    text: String = "",
    actions: SearchActions = SearchActions(),
    filters: FilterSheetState? = null,
    enrolledIds: Set<String> = emptySet(),
    preferredTags: List<String> = emptyList(),
    onBack: (() -> Unit)? = null,
    showPreferredTags: Boolean = true,
) = setContentInSpanish {
    GradusTheme {
        ScreenSearch(
            text = text,
            search = search,
            filters = filters,
            actions = actions,
            enrolledIds = enrolledIds,
            preferredTags = preferredTags,
            onBack = onBack,
            showPreferredTags = showPreferredTags,
        )
    }
}

internal fun ComposeTestRule.searchCard(index: Int) =
    onNodeWithContentDescription(demoSearchResults[index].spokenText().inSpanish())

internal fun ComposeTestRule.searchingIndicator() = onNodeWithContentDescription("Buscando cursos")

internal fun ComposeTestRule.loadingMoreIndicator() = onNodeWithContentDescription("Cargando más cursos")
