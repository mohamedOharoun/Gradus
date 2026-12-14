package es.ulpgc.pamn.dominio.course.search

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// Paso 6 de mejora-busqueda-filtros.md: la hoja de filtros no toca el orden, solo lo conserva (D6).
class FilterSheetStateSortTest {

    private val applied = CourseQuery(sort = CourseSort.RATING, direction = SortDirection.ASC)

    private fun opened() = FilterSheetState.open(applied)

    @Test
    fun `reset keeps the sort and the direction`() {
        val reset = opened().toggle("grafos").withAuthor("Ana").withPublished(PublishedWithin.LAST_YEAR).reset()
        assertEquals(CourseSort.RATING, reset.draft.sort)
        assertEquals(SortDirection.ASC, reset.draft.direction)
    }

    @Test
    fun `it cannot reset when there is only a sort`() {
        assertFalse(opened().canReset)
    }

    @Test
    fun `the preview query carries the applied sort`() {
        val query = opened().toggle("grafos").previewQuery("red")
        assertEquals(CourseSort.RATING, query.sort)
        assertEquals(SortDirection.ASC, query.direction)
    }

    @Test
    fun `the query to apply carries the applied sort`() {
        val query = assertNotNull(opened().toggle("grafos").queryToApply("", applied))
        assertEquals(CourseSort.RATING, query.sort)
        assertEquals(SortDirection.ASC, query.direction)
    }

    @Test
    fun `nothing is applied when only the filters and the sort coincide`() {
        assertNull(opened().queryToApply("", applied))
    }
}
