package es.ulpgc.pamn.dominio.course.search

import es.ulpgc.pamn.dominio.course.Author
import es.ulpgc.pamn.dominio.course.CourseSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// Paso 6 de mejora-busqueda-filtros.md: la hoja de filtros no toca el orden, solo lo conserva (D6).
class FilterSheetStateSortTest {

    private val results = listOf(
        CourseSummary(
            id = "c1",
            version = 1,
            author = Author(id = "u1", name = "Ana Ruiz"),
            publishedAt = "2026-10-03T08:35:00Z",
            title = "Curso c1",
            description = "",
            language = "es",
            tags = listOf("grafos"),
            moduleCount = 10,
        ),
    )

    private val applied = CourseQuery(sort = CourseSort.RATING, direction = SortDirection.ASC)

    private fun opened() = FilterSheetState.open(applied, results)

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
