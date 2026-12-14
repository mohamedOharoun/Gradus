package es.ulpgc.pamn.dominio.course

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

// Paso 4 de mejora-busqueda-filtros.md: el aviso de «la valoración de este curso ha cambiado».
// Son eventos y no estado: sin replay, lo publicado sin oyentes se pierde.
class CourseRatingUpdatesTest {

    private val rating = CourseRating(average = 4.5, count = 2)

    @Test
    fun `who listens gets each published rating`() = runTest {
        val updates = CourseRatingUpdates()
        val seen = listenTo(updates)

        updates.publish("grafos", rating)
        updates.publish("arboles", CourseRating.NONE)
        advance()

        assertEquals(
            listOf(CourseRatingChange("grafos", rating), CourseRatingChange("arboles", CourseRating.NONE)),
            seen,
        )
    }

    @Test
    fun `every listener gets the rating`() = runTest {
        val updates = CourseRatingUpdates()
        val first = listenTo(updates)
        val second = listenTo(updates)

        updates.publish("grafos", rating)
        advance()

        assertEquals(listOf(CourseRatingChange("grafos", rating)), first)
        assertEquals(listOf(CourseRatingChange("grafos", rating)), second)
    }

    @Test
    fun `a rating published with nobody listening is not kept`() = runTest {
        val updates = CourseRatingUpdates()
        updates.publish("grafos", rating)

        val seen = listenTo(updates)
        advance()

        assertEquals(emptyList(), seen)
    }

    // Escucha en segundo plano (se cancela sola al terminar el test) y devuelve la lista viva.
    private fun TestScope.listenTo(updates: CourseRatingUpdates): List<CourseRatingChange> {
        val seen = mutableListOf<CourseRatingChange>()
        backgroundScope.launch { updates.updates.collect { seen.add(it) } }
        advance()
        return seen
    }

    private fun TestScope.advance() = testScheduler.runCurrent()
}
