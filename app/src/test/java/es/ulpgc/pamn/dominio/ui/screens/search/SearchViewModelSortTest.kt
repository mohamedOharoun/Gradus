package es.ulpgc.pamn.dominio.ui.screens.search

import es.ulpgc.pamn.dominio.course.Course
import es.ulpgc.pamn.dominio.course.CourseRating
import es.ulpgc.pamn.dominio.course.FakeCourseGateway
import es.ulpgc.pamn.dominio.course.search.CourseQuery
import es.ulpgc.pamn.dominio.course.search.CourseSort.DATE
import es.ulpgc.pamn.dominio.course.search.CourseSort.RATING
import es.ulpgc.pamn.dominio.course.search.SortDirection.ASC
import es.ulpgc.pamn.dominio.course.search.SortDirection.DESC
import es.ulpgc.pamn.dominio.ui.screens.search.SearchTestCatalog.applyDraft
import es.ulpgc.pamn.dominio.ui.screens.search.SearchTestCatalog.applyTags
import es.ulpgc.pamn.dominio.ui.screens.search.SearchViewModel.Companion.TYPING_PAUSE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

// El orden de los resultados en Buscar (Paso 7 de mejora-busqueda-filtros.md). Con FakeCourseGateway
// de verdad: ordena antes de paginar con la media bayesiana, así se ve también que el orden llega a la lista.
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelSortTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // Puntuación bayesiana (prior de 5 votos de 3,5): «grafos-b» 4,57; «grafos-a» 3,75; «grafos-c» sin valorar.
    private val courses = listOf(
        Course("grafos-a", "grafos-a", emptyList(), tags = listOf("redes")),
        Course("grafos-b", "grafos-b", emptyList(), tags = listOf("redes")),
        Course("grafos-c", "grafos-c", emptyList()),
    )
    private val ratings = mapOf(
        "grafos-a" to CourseRating(average = 5.0, count = 1),
        "grafos-b" to CourseRating(average = 4.7, count = 40),
    )

    private fun gateway() = FakeCourseGateway(courses = courses, ratings = ratings)

    private val initial = CourseQuery.EMPTY to 0

    @Test
    fun `choosing rating asks page zero by rating descending and keeps filters and text`() = runTest {
        val gateway = gateway()
        val viewModel = SearchViewModel(gateway)
        advanceUntilIdle()
        viewModel.onTextChange("grafos")
        advanceTimeBy(TYPING_PAUSE)
        runCurrent()
        applyTags(viewModel, "redes")
        viewModel.onSortChange(RATING)
        runCurrent()
        val expected = CourseQuery(text = "grafos", tags = listOf("redes"), sort = RATING, direction = DESC)
        assertEquals(expected to 0, gateway.searches.last())
        assertEquals(expected, viewModel.search.query)
        assertEquals(listOf("grafos-b", "grafos-a"), viewModel.search.results.map { it.id })
    }

    @Test
    fun `choosing the current sort does not search again`() = runTest {
        val gateway = gateway()
        val viewModel = SearchViewModel(gateway)
        advanceUntilIdle()
        viewModel.onSortChange(DATE)
        advanceUntilIdle()
        assertEquals(listOf(initial), gateway.searches)
    }

    @Test
    fun `choosing rating from date ascending goes to rating descending`() = runTest {
        val gateway = gateway()
        val viewModel = SearchViewModel(gateway)
        advanceUntilIdle()
        viewModel.onToggleSortDirection()
        runCurrent()
        viewModel.onSortChange(RATING)
        runCurrent()
        assertEquals(CourseQuery(sort = RATING, direction = DESC) to 0, gateway.searches.last())
    }

    @Test
    fun `toggling the direction reverses it and keeps the sort`() = runTest {
        val gateway = gateway()
        val viewModel = SearchViewModel(gateway)
        advanceUntilIdle()
        viewModel.onSortChange(RATING)
        runCurrent()
        viewModel.onToggleSortDirection()
        runCurrent()
        assertEquals(
            listOf(initial, CourseQuery(sort = RATING) to 0, CourseQuery(sort = RATING, direction = ASC) to 0),
            gateway.searches,
        )
    }

    @Test
    fun `a pending keyboard wait is cancelled when the sort changes`() = runTest {
        val gateway = gateway()
        val viewModel = SearchViewModel(gateway)
        advanceUntilIdle()
        viewModel.onTextChange("grafos")
        viewModel.onSortChange(RATING)
        advanceUntilIdle()
        assertEquals(listOf(initial, CourseQuery(text = "grafos", sort = RATING) to 0), gateway.searches)
    }

    @Test
    fun `choosing the current sort keeps the pending keyboard wait`() = runTest {
        val gateway = gateway()
        val viewModel = SearchViewModel(gateway)
        advanceUntilIdle()
        viewModel.onTextChange("grafos")
        viewModel.onSortChange(DATE)
        advanceTimeBy(TYPING_PAUSE - 1.milliseconds)
        runCurrent()
        assertEquals(listOf(initial), gateway.searches)
        advanceUntilIdle()
        assertEquals(listOf(initial, CourseQuery(text = "grafos") to 0), gateway.searches)
    }

    @Test
    fun `applying filters from the sheet keeps the chosen sort`() = runTest {
        val gateway = gateway()
        val viewModel = SearchViewModel(gateway)
        advanceUntilIdle()
        viewModel.onSortChange(RATING)
        runCurrent()
        applyDraft(viewModel) { onAuthorChange("Ana") }
        advanceUntilIdle()
        assertEquals(CourseQuery(author = "Ana", sort = RATING, direction = DESC) to 0, gateway.searches.last())
    }

    @Test
    fun `resetting the filters keeps the chosen sort`() = runTest {
        val gateway = gateway()
        val viewModel = SearchViewModel(gateway)
        advanceUntilIdle()
        viewModel.onSortChange(RATING)
        runCurrent()
        applyTags(viewModel, "redes")
        applyDraft(viewModel) { onResetFilters() }
        advanceUntilIdle()
        assertEquals(CourseQuery(sort = RATING, direction = DESC) to 0, gateway.searches.last())
    }

    @Test
    fun `loading more after sorting asks page one with the same sort`() = runTest {
        val many = (1..25).map { Course("curso-$it", "curso-$it", emptyList()) }
        val gateway = FakeCourseGateway(courses = many)
        val viewModel = SearchViewModel(gateway)
        advanceUntilIdle()
        viewModel.onSortChange(RATING)
        runCurrent()
        viewModel.onLoadMore()
        runCurrent()
        assertEquals(CourseQuery(sort = RATING) to 1, gateway.searches.last())
    }
}
