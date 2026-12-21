package es.ulpgc.pamn.dominio.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.dominio.course.CoursePage
import es.ulpgc.pamn.dominio.course.CourseSummary
import es.ulpgc.pamn.dominio.course.SearchOutcome
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.CourseSort
import es.ulpgc.pamn.dominio.data.demoSearchResults
import es.ulpgc.pamn.dominio.data.demoSearchState
import es.ulpgc.pamn.dominio.ui.screens.search.SearchActions
import es.ulpgc.pamn.dominio.ui.testing.InSpanish
import es.ulpgc.pamn.dominio.ui.testing.setContentInSpanish
import es.ulpgc.pamn.dominio.ui.theme.GradusTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Posición del scroll de la lista de resultados en ScreenSearch.
@RunWith(AndroidJUnit4::class)
class ScreenSearchScrollTest {

    @get:Rule
    val composeRule = createComposeRule()

    // Cursos distintos para cada prueba: 12 tarjetas no caben en pantalla y hay que bajar.
    private fun courses(prefix: String, count: Int) =
        List(count) { demoSearchResults[0].copy(id = "$prefix-$it", title = "$prefix curso $it") }

    private fun searchOf(prefix: String, count: Int, query: CourseQuery) =
        demoSearchState(results = courses(prefix, count), total = count, query = query)

    private fun courseCard(prefix: String, index: Int) =
        composeRule.onNodeWithContentDescription("$prefix curso $index", substring = true)

    private fun resultsList() = composeRule.onNode(hasScrollToIndexAction())

    @Test
    fun a_new_query_starts_at_the_top_of_the_list() {
        var state by mutableStateOf(searchOf("a", 12, CourseQuery(text = "a")))
        composeRule.setContentInSpanish { GradusTheme { ScreenSearch(text = "", search = state, filters = null, actions = SearchActions()) } }
        resultsList().performScrollToIndex(11)
        courseCard("a", 11).assertIsDisplayed()

        composeRule.runOnIdle { state = searchOf("b", 12, CourseQuery(text = "b")) }

        courseCard("b", 0).assertIsDisplayed()
    }

    // Con la máquina real: la consulta cambia al buscar (con la lista vieja a la vista) y los resultados
    // llegan después, con la misma consulta. Un ordenar nuevo pone arriba el curso que ahora va primero.
    @Test
    fun a_new_order_shows_its_first_result_at_the_top() {
        val a = courses("a", 12)
        val ready = searchOf("a", 12, CourseQuery())
        val loading = ready.search(CourseQuery().withSort(CourseSort.RATING))
        val arrived = loading.receive(loading.pending!!, found(listOf(a[11]) + a.take(11)))
        var state by mutableStateOf(ready)
        composeRule.setContentInSpanish { GradusTheme { ScreenSearch(text = "", search = state, filters = null, actions = SearchActions()) } }

        composeRule.runOnIdle { state = loading }
        composeRule.runOnIdle { state = arrived }

        courseCard("a", 11).assertIsDisplayed()
    }

    @Test
    fun repeating_the_same_search_starts_at_the_top() {
        val ready = searchOf("a", 12, CourseQuery(text = "a"))
        val loading = ready.search(ready.query)
        val arrived = loading.receive(loading.pending!!, found(courses("a", 12)))
        var state by mutableStateOf(ready)
        composeRule.setContentInSpanish { GradusTheme { ScreenSearch(text = "", search = state, filters = null, actions = SearchActions()) } }
        resultsList().performScrollToIndex(11)

        composeRule.runOnIdle { state = loading }
        composeRule.runOnIdle { state = arrived }

        courseCard("a", 0).assertIsDisplayed()
    }

    private fun found(items: List<CourseSummary>) =
        SearchOutcome.Found(CoursePage(items = items, page = 0, size = 20, total = items.size))

    @Test
    fun more_results_of_the_same_query_keep_the_position() {
        val query = CourseQuery(text = "a")
        var state by mutableStateOf(searchOf("a", 12, query))
        composeRule.setContentInSpanish { GradusTheme { ScreenSearch(text = "", search = state, filters = null, actions = SearchActions()) } }
        resultsList().performScrollToIndex(11)

        // «Cargar más»: los mismos 12 cursos y 6 más al final.
        composeRule.runOnIdle { state = searchOf("a", 18, query) }

        courseCard("a", 11).assertIsDisplayed()
        courseCard("a", 0).assertDoesNotExist()
    }

    @Test
    fun the_position_survives_leaving_the_screen_and_coming_back() {
        // Volver de un curso destruye y vuelve a crear la pantalla: emulateSavedInstanceStateRestore
        // hace lo mismo (guarda el estado y lo restaura), con la misma consulta.
        val restoration = StateRestorationTester(composeRule)
        val state = searchOf("a", 12, CourseQuery(text = "a"))
        restoration.setContent { InSpanish { GradusTheme { ScreenSearch(text = "", search = state, filters = null, actions = SearchActions()) } } }
        resultsList().performScrollToIndex(11)

        restoration.emulateSavedInstanceStateRestore()

        courseCard("a", 11).assertIsDisplayed()
        courseCard("a", 0).assertDoesNotExist()
    }
}
