package es.ulpgc.pamn.dominio.ui.screens.search

import androidx.lifecycle.viewmodel.MutableCreationExtras
import es.ulpgc.pamn.dominio.course.CourseRatingUpdates
import es.ulpgc.pamn.dominio.course.FakeCourseGateway
import es.ulpgc.pamn.dominio.course.progress.EnrolledCourses
import es.ulpgc.pamn.dominio.course.tag.FakeCourseTagGateway
import es.ulpgc.pamn.dominio.ui.screens.search.SearchTestCatalog.catalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

// Cómo sigue SearchViewModel las inscripciones del estudiante (puerto EnrolledCourses) sin tocar la
// búsqueda ni relanzar peticiones al gateway.
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelEnrolledTest {

    // viewModelScope usa Dispatchers.Main: en los tests se sustituye por el reloj simulado.
    // runTest comparte el mismo reloj al ver que Main es un TestDispatcher.
    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // Doble pequeño en memoria: emite el conjunto actual y permite simular inscripciones y bajas.
    private class FakeEnrolledCourses(initial: Set<String> = emptySet()) : EnrolledCourses {
        val ids = MutableStateFlow(initial)
        override fun enrolledCourseIds(): Flow<Set<String>> = ids
    }

    @Test
    fun `without enrolled courses no id is enrolled`() = runTest {
        val viewModel = SearchViewModel(FakeCourseGateway(searchAnswer = catalog()))
        runCurrent()
        assertEquals(emptySet<String>(), viewModel.enrolledIds)
    }

    @Test
    fun `the enrolled ids come from the enrolled courses`() = runTest {
        val enrolled = FakeEnrolledCourses(setOf("grafos-1", "redes-1"))
        val viewModel = SearchViewModel(FakeCourseGateway(searchAnswer = catalog()), enrolled)
        runCurrent()
        assertEquals(setOf("grafos-1", "redes-1"), viewModel.enrolledIds)
    }

    @Test
    fun `a new enrollment updates the enrolled ids without searching again`() = runTest {
        val gateway = FakeCourseGateway(searchAnswer = catalog())
        val enrolled = FakeEnrolledCourses(setOf("grafos-1"))
        val viewModel = SearchViewModel(gateway, enrolled)
        runCurrent()
        val searchesBefore = gateway.searches.size

        enrolled.ids.value = setOf("grafos-1", "arboles-1")
        runCurrent()

        assertEquals(setOf("grafos-1", "arboles-1"), viewModel.enrolledIds)
        assertEquals(searchesBefore, gateway.searches.size)
    }

    @Test
    fun `unenrolling removes the id`() = runTest {
        val enrolled = FakeEnrolledCourses(setOf("grafos-1", "redes-1"))
        val viewModel = SearchViewModel(FakeCourseGateway(searchAnswer = catalog()), enrolled)
        runCurrent()

        enrolled.ids.value = setOf("redes-1")
        runCurrent()

        assertEquals(setOf("redes-1"), viewModel.enrolledIds)
    }

    @Test
    fun `the enrolled ids do not change the search results`() = runTest {
        val enrolled = FakeEnrolledCourses(emptySet())
        val viewModel = SearchViewModel(FakeCourseGateway(searchAnswer = catalog()), enrolled)
        runCurrent()
        val searchBefore = viewModel.search

        enrolled.ids.value = setOf("grafos-1", "redes-1")
        runCurrent()

        assertEquals(searchBefore, viewModel.search)
    }

    @Test
    fun `the factory wires the given enrolled courses`() = runTest {
        val gateway = FakeCourseGateway(searchAnswer = catalog())
        val enrolled = FakeEnrolledCourses(setOf("grafos-1"))
        val viewModel = SearchViewModel.factory(
            gateway, enrolled, CourseRatingUpdates(), FakeCourseTagGateway(), emptyFlow(),
        )
            .create(SearchViewModel::class.java, MutableCreationExtras())
        runCurrent()

        assertEquals(setOf("grafos-1"), viewModel.enrolledIds)
    }

    @Test
    fun `a failure in enrolled courses does not crash and keeps the last known ids`() = runTest {
        val failing = object : EnrolledCourses {
            override fun enrolledCourseIds(): Flow<Set<String>> = flow {
                emit(setOf("grafos-1"))
                error("database error")
            }
        }
        val viewModel = SearchViewModel(FakeCourseGateway(searchAnswer = catalog()), failing)
        runCurrent()

        assertEquals(setOf("grafos-1"), viewModel.enrolledIds)
        assertEquals(4, viewModel.search.results.size)
    }
}
