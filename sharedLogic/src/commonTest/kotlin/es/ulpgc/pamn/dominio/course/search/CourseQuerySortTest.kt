package es.ulpgc.pamn.dominio.course.search

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Paso 6 de mejora-busqueda-filtros.md: el orden de los resultados dentro de CourseQuery.
class CourseQuerySortTest {

    @Test
    fun `a new query sorts by date descending`() {
        val query = CourseQuery()
        assertEquals(CourseSort.DATE, query.sort)
        assertEquals(SortDirection.DESC, query.direction)
    }

    // «Fecha ↑» → «Valoraciones» da «Valoraciones ↓» (acordado el 2026-12-13).
    @Test
    fun `another sort changes the sort and goes back to descending`() {
        val query = CourseQuery(direction = SortDirection.ASC).withSort(CourseSort.RATING)
        assertEquals(CourseSort.RATING, query.sort)
        assertEquals(SortDirection.DESC, query.direction)
    }

    @Test
    fun `the same sort returns the same object and keeps ascending`() {
        val query = CourseQuery(sort = CourseSort.RATING, direction = SortDirection.ASC)
        val result = query.withSort(CourseSort.RATING)
        assertSame(query, result)
        assertEquals(SortDirection.ASC, result.direction)
    }

    @Test
    fun `another sort keeps the text and the filters`() {
        val query = CourseQuery(text = "red", author = "Ana").toggleTag("grafos").withSort(CourseSort.RATING)
        assertEquals(CourseQuery(text = "red", tags = listOf("grafos"), author = "Ana", sort = CourseSort.RATING), query)
    }

    @Test
    fun `reversing the direction goes from descending to ascending`() {
        val query = CourseQuery(sort = CourseSort.RATING).withReversedDirection()
        assertEquals(SortDirection.ASC, query.direction)
        assertEquals(CourseSort.RATING, query.sort)
    }

    @Test
    fun `reversing the direction goes from ascending to descending`() {
        val query = CourseQuery(direction = SortDirection.ASC).withReversedDirection()
        assertEquals(SortDirection.DESC, query.direction)
        assertEquals(CourseSort.DATE, query.sort)
    }

    // «Restablecer» conserva el texto y el orden (D6).
    @Test
    fun `without filters keeps the text the sort and the direction`() {
        val query = CourseQuery(text = "red", author = "Ana", sort = CourseSort.RATING, direction = SortDirection.ASC)
            .toggleTag("grafos")
            .withPublished(PublishedWithin.LAST_YEAR)
            .withoutFilters()
        assertEquals(CourseQuery(text = "red", sort = CourseSort.RATING, direction = SortDirection.ASC), query)
    }

    @Test
    fun `the sort is not an active filter`() {
        val query = CourseQuery(sort = CourseSort.RATING, direction = SortDirection.ASC)
        assertTrue(query.activeFilters.isEmpty())
    }

    @Test
    fun `queries that differ only in the sort do not ask the same`() {
        assertFalse(CourseQuery().asksTheSameAs(CourseQuery(sort = CourseSort.RATING)))
    }

    @Test
    fun `queries that differ only in the direction do not ask the same`() {
        assertFalse(CourseQuery().asksTheSameAs(CourseQuery(direction = SortDirection.ASC)))
    }

    @Test
    fun `queries with the same sort and equivalent filters ask the same`() {
        val a = CourseQuery(text = "red ", author = "Ana Ruiz", sort = CourseSort.RATING, direction = SortDirection.ASC)
            .toggleTag("grafos").toggleTag("árboles")
        val b = CourseQuery(text = "red", author = " ana  ruiz", sort = CourseSort.RATING, direction = SortDirection.ASC)
            .toggleTag("Árboles").toggleTag("Grafos")
        assertTrue(a.asksTheSameAs(b))
    }

    @Test
    fun `the direction reversed twice is the original`() {
        SortDirection.entries.forEach { assertEquals(it, it.reversed().reversed()) }
    }

    @Test
    fun `descending reversed is ascending and the other way round`() {
        assertEquals(SortDirection.ASC, SortDirection.DESC.reversed())
        assertEquals(SortDirection.DESC, SortDirection.ASC.reversed())
    }
}
