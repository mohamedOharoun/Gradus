package es.ulpgc.pamn.dominio.ui.screens

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.CourseSearchState
import es.ulpgc.pamn.dominio.course.search.SearchProblem
import es.ulpgc.pamn.dominio.course.search.SearchRequest
import es.ulpgc.pamn.dominio.course.search.SearchStatus
import es.ulpgc.pamn.dominio.data.demoSearchState
import es.ulpgc.pamn.dominio.ui.screens.search.SearchActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Estados de carga, paginación, fallos y resultados vacíos en ScreenSearch.
@RunWith(AndroidJUnit4::class)
class ScreenSearchStatesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val loading = searchLoading
    private val loadingMore = SearchStatus.LoadingMore(SearchRequest(CourseQuery.EMPTY, 1))
    private val liveRegionPolite = searchLiveRegionPolite

    private fun show(
        search: CourseSearchState,
        actions: SearchActions = SearchActions(),
    ) = composeRule.showSearch(search = search, actions = actions)

    private fun card(index: Int) = composeRule.searchCard(index)

    private fun searching() = composeRule.searchingIndicator()

    private fun loadingMoreIndicator() = composeRule.loadingMoreIndicator()

    // --- Primera carga ---

    @Test
    fun the_first_load_shows_only_a_progress_indicator() {
        show(demoSearchState(loading, results = emptyList(), total = 0))

        searching().assertIsDisplayed()
        composeRule.onNodeWithText("resultados", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Cargar más").assertDoesNotExist()
        card(0).assertDoesNotExist()
    }

    // --- Carga con resultados (búsqueda nueva) ---

    @Test
    fun a_new_search_keeps_the_list_and_the_count_and_adds_a_progress_bar() {
        show(demoSearchState(loading))

        searching().assertIsDisplayed()
        composeRule.onNodeWithText("8 resultados").assertIsDisplayed()
        card(0).assertIsDisplayed()
        card(2).assertIsDisplayed()
    }

    // --- Cargar más ---

    @Test
    fun load_more_appears_when_there_are_more_pages_and_calls_onLoadMore() {
        var loads = 0
        show(demoSearchState(hasMore = true), actions = SearchActions(onLoadMore = { loads++ }))

        composeRule.onNodeWithText("Cargar más").performClick()

        assertEquals(1, loads)
    }

    @Test
    fun load_more_is_at_least_48dp_high() {
        show(demoSearchState(hasMore = true))

        composeRule.onNodeWithText("Cargar más").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun loading_more_replaces_the_button_with_a_small_indicator() {
        show(demoSearchState(loadingMore, hasMore = true))

        loadingMoreIndicator().assertIsDisplayed()
        composeRule.onNodeWithText("Cargar más").assertDoesNotExist()
        card(0).assertIsDisplayed()
        composeRule.onNodeWithText("8 resultados").assertIsDisplayed()
    }

    @Test
    fun a_failed_load_more_keeps_the_list_and_offers_to_retry() {
        var retries = 0
        show(
            demoSearchState(SearchStatus.MoreFailed(SearchProblem.UNREACHABLE), hasMore = true),
            actions = SearchActions(onRetry = { retries++ }),
        )

        card(0).assertIsDisplayed()
        composeRule.onNodeWithText("8 resultados").assertIsDisplayed()
        composeRule.onNodeWithText("No se han podido cargar más cursos.").assertIsDisplayed()
        composeRule.onNodeWithText("Cargar más").assertDoesNotExist()

        composeRule.onNodeWithText("Reintentar").performClick()

        assertEquals(1, retries)
    }

    // --- Fallo de la primera página ---

    @Test
    fun a_failure_shows_the_problem_and_nothing_else() {
        show(demoSearchState(SearchStatus.Failed(SearchProblem.UNREACHABLE), results = emptyList(), total = 0))

        composeRule.onNodeWithText("Sin conexión").assertIsDisplayed()
        composeRule.onNodeWithText("resultados", substring = true).assertDoesNotExist()
        card(0).assertDoesNotExist()
        searching().assertDoesNotExist()
    }

    @Test
    fun a_server_failure_shows_its_own_text() {
        show(demoSearchState(SearchStatus.Failed(SearchProblem.SERVER_FAILURE), results = emptyList(), total = 0))

        composeRule.onNodeWithText("Algo ha fallado").assertIsDisplayed()
    }

    @Test
    fun a_failure_is_announced_as_a_polite_live_region() {
        show(demoSearchState(SearchStatus.Failed(SearchProblem.UNREACHABLE), results = emptyList(), total = 0))

        composeRule.onNode(liveRegionPolite and hasAnyDescendant(hasText("Sin conexión"))).assertExists()
    }

    @Test
    fun retry_after_a_failure_calls_onRetry_and_is_at_least_48dp_high() {
        var retries = 0
        show(
            demoSearchState(SearchStatus.Failed(SearchProblem.UNREACHABLE), results = emptyList(), total = 0),
            actions = SearchActions(onRetry = { retries++ }),
        )

        composeRule.onNodeWithText("Reintentar").assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(1, retries)
    }

    // --- Barra de progreso ---

    @Test
    fun the_progress_bar_has_a_gap_above_it() {
        show(demoSearchState(loading))

        val field = composeRule.onNode(hasSetTextAction()).getBoundsInRoot()
        val bar = searching().getBoundsInRoot()

        // El nodo de la barra mide 24 dp (Material amplía su área) aunque la barra dibujada es de
        // 4 dp, centrada en él: su borde de arriba visible es el centro menos 2 dp.
        val visibleTop = (bar.top + bar.bottom) / 2 - 2.dp
        assertTrue("caja=$field barra=$bar", visibleTop - field.bottom >= 8.dp)
    }

    // --- Sin resultados ---

    @Test
    fun an_empty_search_says_nothing_matches_and_has_no_retry_button() {
        show(demoSearchState(results = emptyList(), total = 0, query = CourseQuery(text = "zzz")))

        composeRule.onNodeWithText("No hay cursos que coincidan").assertIsDisplayed()
        composeRule.onNodeWithText("Prueba con otras palabras.").assertIsDisplayed()
        composeRule.onNodeWithText("Reintentar").assertDoesNotExist()
        composeRule.onNodeWithText("Cargar más").assertDoesNotExist()
    }

    @Test
    fun an_empty_catalog_says_there_are_no_published_courses() {
        show(demoSearchState(results = emptyList(), total = 0, query = CourseQuery.EMPTY))

        composeRule.onNodeWithText("Todavía no hay cursos publicados").assertIsDisplayed()
        composeRule.onNodeWithText("Prueba con otras palabras.").assertDoesNotExist()
    }

    @Test
    fun an_empty_result_is_announced_as_a_polite_live_region() {
        show(demoSearchState(results = emptyList(), total = 0, query = CourseQuery(text = "zzz")))

        composeRule.onNode(liveRegionPolite and hasAnyDescendant(hasText("No hay cursos que coincidan"))).assertExists()
    }

    @Test
    fun an_empty_result_has_no_cards_or_buttons() {
        show(demoSearchState(results = emptyList(), total = 0, query = CourseQuery(text = "zzz")))

        // La caja de búsqueda también responde al toque (para enfocarse) y el botón «Filtros» siempre
        // está en la fila de debajo: ninguno de los dos es de la zona de resultados, no cuentan.
        composeRule.onAllNodes(
            hasClickAction() and hasSetTextAction().not() and hasContentDescription("Filtros").not(),
        ).assertCountEquals(0)
    }
}
