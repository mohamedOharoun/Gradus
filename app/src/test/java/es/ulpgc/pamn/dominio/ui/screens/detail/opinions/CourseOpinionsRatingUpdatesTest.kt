package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.account.InMemorySessionStore
import es.ulpgc.pamn.dominio.course.CourseRating
import es.ulpgc.pamn.dominio.course.CourseRatingChange
import es.ulpgc.pamn.dominio.course.CourseRatingUpdates
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.FakeCourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

// Paso 4 de mejora-busqueda-filtros.md: el ViewModel de opiniones avisa a Buscar de la valoración del
// curso. Solo se publica al cargar la página 0 (primera carga, cambio de orden y `refresh()`) y solo si
// llega bien: ni «cargar más» ni los fallos publican nada.
@OptIn(ExperimentalCoroutinesApi::class)
class CourseOpinionsRatingUpdatesTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    @Test
    fun `loading the opinions publishes the course rating`() = runTest {
        val updates = CourseRatingUpdates()
        val seen = listenTo(updates)
        val gateway = FakeCourseOpinionGateway(
            opinionsAnswer = { _, _, _ -> found(emptyList(), summary = summaryOf(average = 4.5, count = 2)) },
        )

        viewModel(gateway, updates)
        runCurrent()

        assertEquals(listOf(CourseRatingChange(COURSE_ID, CourseRating(4.5, 2))), seen)
    }

    @Test
    fun `a refresh after publishing publishes the new rating`() = runTest {
        val updates = CourseRatingUpdates()
        val seen = listenTo(updates)
        var summary = summaryOf(average = 4.0, count = 1)
        val gateway = FakeCourseOpinionGateway(
            opinionsAnswer = { _, _, _ -> found(emptyList(), summary = summary) },
        )
        val viewModel = viewModel(gateway, updates)
        runCurrent()

        summary = summaryOf(average = 4.5, count = 2)
        viewModel.refresh()
        runCurrent()

        assertEquals(
            listOf(
                CourseRatingChange(COURSE_ID, CourseRating(4.0, 1)),
                CourseRatingChange(COURSE_ID, CourseRating(4.5, 2)),
            ),
            seen,
        )
    }

    @Test
    fun `changing the opinion sort publishes the rating again`() = runTest {
        val updates = CourseRatingUpdates()
        val seen = listenTo(updates)
        val gateway = FakeCourseOpinionGateway(
            opinionsAnswer = { _, _, _ -> found(emptyList(), summary = summaryOf(average = 4.5, count = 2)) },
        )
        val viewModel = viewModel(gateway, updates)
        runCurrent()

        viewModel.onSortChange(OpinionSort.HIGHEST)
        runCurrent()

        assertEquals(2, seen.size)
        assertEquals(CourseRatingChange(COURSE_ID, CourseRating(4.5, 2)), seen.last())
    }

    @Test
    fun `a failed load publishes nothing`() = runTest {
        listOf(OpinionsOutcome.Unreachable, OpinionsOutcome.ServerFailure, OpinionsOutcome.NotFound).forEach { failure ->
            val updates = CourseRatingUpdates()
            val seen = listenTo(updates)

            viewModel(FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> failure }), updates)
            runCurrent()

            assertEquals("with $failure", emptyList<CourseRatingChange>(), seen)
        }
    }

    @Test
    fun `loading more opinions publishes nothing`() = runTest {
        val updates = CourseRatingUpdates()
        val seen = listenTo(updates)
        // La página 1 trae otra media: si se publicara, el test lo vería.
        val gateway = FakeCourseOpinionGateway(
            opinionsAnswer = { _, _, page ->
                val summary = if (page == 0) summaryOf(average = 4.3, count = 30) else summaryOf(average = 1.0, count = 99)
                found(reviewers(page * 20, 20), page = page, total = 45, summary = summary)
            },
        )
        val viewModel = viewModel(gateway, updates)
        runCurrent()

        viewModel.onLoadMore()
        runCurrent()

        assertEquals(1, gateway.opinionRequests.last().page)
        assertEquals(listOf(CourseRatingChange(COURSE_ID, CourseRating(4.3, 30))), seen)
    }

    private fun viewModel(gateway: CourseOpinionGateway, updates: CourseRatingUpdates) = CourseOpinionsViewModel(
        COURSE_ID, COURSE_AUTHOR_ID, gateway, FakeEnrollmentStore(), InMemorySessionStore(), TestClock(), updates,
    )

    // Escucha antes de crear el ViewModel: sin replay, lo publicado sin oyente se pierde. backgroundScope
    // se cancela solo al terminar el test.
    private fun TestScope.listenTo(updates: CourseRatingUpdates): List<CourseRatingChange> {
        val seen = mutableListOf<CourseRatingChange>()
        backgroundScope.launch { updates.updates.collect { seen.add(it) } }
        runCurrent()
        return seen
    }
}
