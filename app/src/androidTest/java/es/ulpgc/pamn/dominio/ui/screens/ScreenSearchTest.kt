package es.ulpgc.pamn.dominio.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.CourseSearchState
import es.ulpgc.pamn.dominio.course.search.CourseSort
import es.ulpgc.pamn.dominio.course.search.SortDirection
import es.ulpgc.pamn.dominio.data.demoSearchResults
import es.ulpgc.pamn.dominio.data.demoSearchState
import es.ulpgc.pamn.dominio.ui.screens.search.SearchActions
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Comportamiento básico de la pantalla Buscar: cabecera, orden de resultados, estado listo e inscritos.
// Los textos en sí (SearchTexts.kt) se prueban en el ordenador (SearchTextsTest).
@RunWith(AndroidJUnit4::class)
class ScreenSearchTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val loading = searchLoading
    private val liveRegionPolite = searchLiveRegionPolite

    private fun show(
        search: CourseSearchState,
        text: String = "",
        actions: SearchActions = SearchActions(),
        enrolledIds: Set<String> = emptySet(),
    ) = composeRule.showSearch(search = search, text = text, actions = actions, enrolledIds = enrolledIds)

    private fun card(index: Int) = composeRule.searchCard(index)

    private fun searching() = composeRule.searchingIndicator()

    private fun loadingMoreIndicator() = composeRule.loadingMoreIndicator()

    // --- Orden de los resultados (Paso 7) ---

    @Test
    fun the_row_above_the_list_shows_the_count_and_the_sort() {
        show(demoSearchState())

        composeRule.onNodeWithText("8 resultados").assertIsDisplayed()
        composeRule.onNodeWithText("Ordenar: Fecha").assertIsDisplayed()
    }

    @Test
    fun choosing_ratings_in_the_menu_calls_onSortChange() {
        val received = mutableListOf<CourseSort>()
        show(demoSearchState(), actions = SearchActions(onSortChange = { received += it }))

        composeRule.onNodeWithText("Ordenar: Fecha").performClick()
        composeRule.onNodeWithText("Valoraciones").performClick()

        assertEquals(listOf(CourseSort.RATING), received)
    }

    @Test
    fun the_direction_button_calls_onToggleSortDirection_and_says_the_current_order() {
        var toggles = 0
        show(demoSearchState(), actions = SearchActions(onToggleSortDirection = { toggles++ }))

        // La acción de clic lleva la etiqueta «Invertir el orden» (la lee TalkBack) y el clic sigue funcionando.
        composeRule.onNodeWithContentDescription("Más recientes primero")
            .assert(
                SemanticsMatcher("onClick label is 'Invertir el orden'") {
                    it.config.getOrNull(SemanticsActions.OnClick)?.label == "Invertir el orden"
                },
            )
            .performClick()

        assertEquals(1, toggles)
    }

    @Test
    fun the_direction_button_describes_rating_ascending_as_lowest_first() {
        show(demoSearchState(query = CourseQuery(sort = CourseSort.RATING, direction = SortDirection.ASC)))

        composeRule.onNodeWithText("Ordenar: Valoraciones").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Peor valorados primero").assertIsDisplayed()
    }

    // Pantalla estrecha con letra grande: los controles bajan juntos debajo del recuento (CountAndControls).
    @Test
    fun on_a_narrow_screen_with_large_font_the_sort_controls_wrap_below_the_count() {
        composeRule.setContentInSpanish {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 1.5f)) {
                GradusTheme {
                    Box(Modifier.width(360.dp)) {
                        ScreenSearch(
                            text = "",
                            search = demoSearchState(
                                query = CourseQuery(sort = CourseSort.RATING, direction = SortDirection.ASC),
                            ),
                            filters = null,
                            actions = SearchActions(),
                        )
                    }
                }
            }
        }

        val count = composeRule.onNodeWithText("8 resultados").assertIsDisplayed()
        val direction = composeRule.onNodeWithContentDescription("Peor valorados primero").assertIsDisplayed()
        assertTrue(direction.getBoundsInRoot().top >= count.getBoundsInRoot().bottom)
    }

    // --- Cabecera ---

    @Test
    fun the_title_and_the_search_field_are_always_there() {
        show(demoSearchState(loading, results = emptyList(), total = 0))

        composeRule.onNodeWithText("Buscar cursos").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    @Test
    fun the_search_field_shows_the_text_it_receives() {
        show(demoSearchState(), text = "grafos")

        composeRule.onNode(hasSetTextAction()).assertTextEquals("grafos")
    }

    @Test
    fun typing_reports_the_new_text() {
        val received = mutableListOf<String>()
        show(demoSearchState(), actions = SearchActions(onTextChange = { received += it }))

        composeRule.onNode(hasSetTextAction()).performTextInput("g")

        assertEquals(listOf("g"), received)
    }

    @Test
    fun the_search_key_calls_onSearch() {
        var searches = 0
        show(demoSearchState(), text = "grafos", actions = SearchActions(onSearch = { searches++ }))

        composeRule.onNode(hasSetTextAction()).performImeAction()

        assertEquals(1, searches)
    }

    // --- Listo ---

    @Test
    fun ready_shows_the_count_and_one_card_per_course() {
        show(demoSearchState())

        composeRule.onNodeWithText("8 resultados").assertIsDisplayed()
        demoSearchResults.indices.forEach { card(it).assertIsDisplayed() }
        searching().assertDoesNotExist()
        loadingMoreIndicator().assertDoesNotExist()
    }

    @Test
    fun ready_without_more_pages_has_no_load_more_button() {
        show(demoSearchState(hasMore = false))

        composeRule.onNodeWithText("Cargar más").assertDoesNotExist()
    }

    @Test
    fun the_count_is_a_polite_live_region() {
        show(demoSearchState())

        composeRule.onNodeWithText("8 resultados").assert(liveRegionPolite)
    }

    @Test
    fun the_count_is_singular_for_one_result() {
        show(demoSearchState(results = demoSearchResults.take(1), total = 1))

        composeRule.onNodeWithText("1 resultado").assertIsDisplayed()
    }

    @Test
    fun touching_a_card_reports_the_id_of_its_course() {
        val ids = mutableListOf<String>()
        show(demoSearchState(), actions = SearchActions(onCourseClick = { ids += it }))

        card(1).performClick()

        assertEquals(listOf(demoSearchResults[1].id), ids)
    }

    // --- Cursos inscritos ---

    @Test
    fun only_the_enrolled_courses_show_the_badge() {
        show(demoSearchState(), enrolledIds = setOf(demoSearchResults.first().id))

        composeRule.onAllNodes(hasText("Inscrito"), useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNodeWithText("Inscrito", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun by_default_no_course_shows_the_enrolled_badge() {
        composeRule.setContentInSpanish {
            GradusTheme {
                ScreenSearch(text = "", search = demoSearchState(), filters = null, actions = SearchActions())
            }
        }

        composeRule.onAllNodes(hasText("Inscrito"), useUnmergedTree = true).assertCountEquals(0)
    }
}
