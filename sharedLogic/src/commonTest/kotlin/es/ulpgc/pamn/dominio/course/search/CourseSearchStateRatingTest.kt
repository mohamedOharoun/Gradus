package es.ulpgc.pamn.dominio.course.search

import es.ulpgc.pamn.dominio.course.Author
import es.ulpgc.pamn.dominio.course.CoursePage
import es.ulpgc.pamn.dominio.course.CourseRating
import es.ulpgc.pamn.dominio.course.CourseSummary
import es.ulpgc.pamn.dominio.course.SearchOutcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

// Paso 4 de mejora-busqueda-filtros.md: la valoración de una tarjeta cambia sin relanzar la búsqueda.
class CourseSearchStateRatingTest {

    private val old = CourseRating(average = 3.0, count = 1)
    private val new = CourseRating(average = 4.5, count = 2)

    // Primera página recibida: cursos a y b de 5 (quedan más), los dos con la valoración vieja.
    private val ready = CourseSearchState.start().answer(found(page = 0, total = 5, old, "a", "b"))

    @Test
    fun `a new rating replaces the rating of that course`() {
        val state = ready.withRating("a", new)

        assertEquals(new, state.results.first { it.id == "a" }.rating)
    }

    @Test
    fun `the other courses keep their rating`() {
        val state = ready.withRating("a", new)

        assertEquals(old, state.results.first { it.id == "b" }.rating)
        assertEquals(listOf("a", "b"), state.results.map { it.id })
    }

    @Test
    fun `a rating for a course that is not in the results leaves the same state`() {
        assertSame(ready, ready.withRating("z", new))
    }

    @Test
    fun `the same rating leaves the same state`() {
        assertSame(ready, ready.withRating("a", old))
    }

    @Test
    fun `a new rating keeps the query the status and the pages`() {
        val graphs = CourseQuery(text = "grafos")
        val loading = ready.search(graphs)

        val state = loading.withRating("a", new)

        assertEquals(graphs, state.query)
        assertEquals(loading.status, state.status)
        assertEquals(loading.total, state.total)
        assertEquals(loading.nextPage, state.nextPage)
        assertEquals(loading.hasMore, state.hasMore)
        // Con la página 0 aún pendiente, la tarjeta nueva se ve igual y la respuesta sigue esperándose.
        assertEquals(new, state.results.first { it.id == "a" }.rating)
        assertEquals(loading.pending, state.pending)
    }

    // El aviso es un evento puntual: la página siguiente trae lo que diga el servidor en ese momento.
    @Test
    fun `a page that arrives after the new rating brings the server rating`() {
        val state = ready.withRating("a", new)
            .loadMore()
            .answer(found(page = 1, total = 5, old, "a", "c"))

        // «a» ya estaba (no se repite), «c» llega con el rating del servidor.
        assertEquals(listOf("a", "b", "c"), state.results.map { it.id })
        assertEquals(new, state.results.first { it.id == "a" }.rating)
        assertEquals(old, state.results.first { it.id == "c" }.rating)
    }

    // Una primera página nueva sustituye los resultados: ahí el servidor manda sobre el aviso.
    @Test
    fun `a first page that arrives after the new rating brings the server rating`() {
        val state = ready.withRating("a", new)
            .search(CourseQuery(text = "grafos"))
            .answer(found(page = 0, total = 2, old, "a", "b"))

        assertEquals(old, state.results.first { it.id == "a" }.rating)
    }
}

private fun CourseSearchState.answer(outcome: SearchOutcome): CourseSearchState = receive(pending!!, outcome)

private fun found(page: Int, total: Int, rating: CourseRating, vararg ids: String): SearchOutcome =
    SearchOutcome.Found(CoursePage(items = ids.map { course(it, rating) }, page = page, size = 2, total = total))

private fun course(id: String, rating: CourseRating) = CourseSummary(
    id = id,
    version = 1,
    author = Author(id = "u1", name = "Ana Ruiz"),
    publishedAt = "2026-10-03T08:35:00Z",
    title = "Curso $id",
    description = "",
    language = "es",
    tags = emptyList(),
    moduleCount = 3,
    rating = rating,
)
