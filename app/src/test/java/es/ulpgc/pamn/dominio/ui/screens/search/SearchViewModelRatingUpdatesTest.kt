package es.ulpgc.pamn.dominio.ui.screens.search

import androidx.lifecycle.viewmodel.MutableCreationExtras
import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.CourseRating
import es.ulpgc.pamn.dominio.course.CourseRatingUpdates
import es.ulpgc.pamn.dominio.course.FakeCourseGateway
import es.ulpgc.pamn.dominio.course.opinion.FakeCourseOpinionGateway
import es.ulpgc.pamn.dominio.course.progress.EnrolledCourses
import es.ulpgc.pamn.dominio.course.tag.FakeCourseTagGateway
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.COURSE_AUTHOR_ID
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.COURSE_ID
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CourseOpinionsViewModel
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.FakeEnrollmentStore
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.TestClock
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.found
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.summaryOf
import es.ulpgc.pamn.dominio.ui.screens.search.SearchTestCatalog.applyTags
import es.ulpgc.pamn.dominio.ui.screens.search.SearchTestCatalog.catalog
import es.ulpgc.pamn.dominio.ui.screens.search.SearchTestCatalog.catalogOf
import es.ulpgc.pamn.dominio.ui.screens.search.SearchTestCatalog.course
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test

// Paso 4 de mejora-busqueda-filtros.md (deuda II.2.2): la tarjeta de Buscar cambia cuando la ficha
// avisa de una valoración nueva, sin relanzar la búsqueda y sin tocar la consulta ni los filtros.
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelRatingUpdatesTest {

    private val newRating = CourseRating(average = 4.5, count = 2)

    // viewModelScope usa Dispatchers.Main: en los tests se sustituye por el reloj simulado.
    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a published rating updates the card without searching again`() = runTest {
        val gateway = FakeCourseGateway(searchAnswer = catalog())
        val updates = CourseRatingUpdates()
        val viewModel = SearchViewModel(gateway, EnrolledCourses.NONE, updates)
        runCurrent()
        val searchesBefore = gateway.searches.size

        updates.publish("grafos-1", newRating)
        runCurrent()

        assertEquals(newRating, viewModel.search.results.first { it.id == "grafos-1" }.rating)
        assertEquals(CourseRating.NONE, viewModel.search.results.first { it.id == "redes-1" }.rating)
        assertEquals(searchesBefore, gateway.searches.size)
    }

    @Test
    fun `a rating for a course that is not in the list changes nothing`() = runTest {
        val updates = CourseRatingUpdates()
        val viewModel = SearchViewModel(FakeCourseGateway(searchAnswer = catalog()), EnrolledCourses.NONE, updates)
        runCurrent()
        val before = viewModel.search

        updates.publish("no-esta", newRating)
        runCurrent()

        assertSame(before, viewModel.search)
    }

    @Test
    fun `a new rating keeps the query and the filters`() = runTest {
        val gateway = FakeCourseGateway(searchAnswer = catalog())
        val updates = CourseRatingUpdates()
        val viewModel = SearchViewModel(gateway, EnrolledCourses.NONE, updates)
        runCurrent()
        applyTags(viewModel, "grafos")
        viewModel.onOpenFilters()
        val query = viewModel.search.query
        val filters = viewModel.filters
        val total = viewModel.search.total
        val searchesBefore = gateway.searches.size

        updates.publish("grafos-1", newRating)
        runCurrent()

        assertEquals(newRating, viewModel.search.results.first { it.id == "grafos-1" }.rating)
        assertEquals(query, viewModel.search.query)
        assertEquals(total, viewModel.search.total)
        assertSame(filters, viewModel.filters)
        assertEquals(searchesBefore, gateway.searches.size)
    }

    @Test
    fun `the factory wires the given rating updates`() = runTest {
        val updates = CourseRatingUpdates()
        val viewModel = SearchViewModel.factory(
            FakeCourseGateway(searchAnswer = catalog()), EnrolledCourses.NONE, updates, FakeCourseTagGateway(), emptyFlow(),
        )
            .create(SearchViewModel::class.java, MutableCreationExtras())
        runCurrent()

        updates.publish("grafos-1", newRating)
        runCurrent()

        assertEquals(newRating, viewModel.search.results.first { it.id == "grafos-1" }.rating)
    }

    // Criterio de aceptación del paso 4: la ficha carga la valoración y la tarjeta de Buscar la enseña,
    // con un CourseRatingUpdates compartido y sin buscar otra vez.
    @Test
    fun `a rating loaded in the detail reaches the search card`() = runTest {
        val updates = CourseRatingUpdates()
        val courses = FakeCourseGateway(searchAnswer = catalogOf(course(COURSE_ID)))
        val search = SearchViewModel(courses, EnrolledCourses.NONE, updates)
        runCurrent()
        assertEquals(CourseRating.NONE, search.search.results.single().rating)
        val searchesBefore = courses.searches.size

        val opinions = FakeCourseOpinionGateway(
            opinionsAnswer = { _, _, _ -> found(emptyList(), summary = summaryOf(average = 4.5, count = 2)) },
        )
        CourseOpinionsViewModel(
            COURSE_ID, COURSE_AUTHOR_ID, opinions, FakeEnrollmentStore(), InMemorySessionStore(), TestClock(), updates,
        )
        runCurrent()

        assertEquals(newRating, search.search.results.single().rating)
        assertEquals(searchesBefore, courses.searches.size)
    }
}
