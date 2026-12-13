package es.ulpgc.pamn.dominio.course

import es.ulpgc.pamn.dominio.course.opinion.RatingSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// La valoración que acompaña a cada resultado de la búsqueda: media y número de valoraciones.
class CourseRatingTest {

    @Test
    fun `none has no visible average and is not rated`() {
        assertNull(CourseRating.NONE.visibleAverage)
        assertFalse(CourseRating.NONE.isRated)
        assertEquals(0, CourseRating.NONE.count)
    }

    @Test
    fun `a rated course shows its average rounded to tenths`() {
        val rating = CourseRating(average = 4.333333333333333, count = 3)
        assertEquals(43, rating.visibleAverage?.tenths)
        assertTrue(rating.isRated)
    }

    // El redondeo es solo para mostrarla: lo que se guarda es lo que llega.
    @Test
    fun `the rating keeps the average without rounding`() {
        assertEquals(4.333333333333333, CourseRating(average = 4.333333333333333, count = 3).average)
    }

    @Test
    fun `a course with no ratings is not rated even if an average arrives`() {
        val rating = CourseRating(average = 4.0, count = 0)
        assertNull(rating.visibleAverage)
        assertFalse(rating.isRated)
    }

    @Test
    fun `a course with ratings but no average is not rated`() {
        val rating = CourseRating(average = null, count = 3)
        assertNull(rating.visibleAverage)
        assertFalse(rating.isRated)
    }

    @Test
    fun `an average that is not a number is not rated`() {
        val rating = CourseRating(average = Double.NaN, count = 2)
        assertNull(rating.visibleAverage)
        assertFalse(rating.isRated)
    }

    @Test
    fun `an infinite average is not rated`() {
        listOf(Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach { infinite ->
            val rating = CourseRating(average = infinite, count = 2)
            assertNull(rating.visibleAverage)
            assertFalse(rating.isRated)
        }
    }

    @Test
    fun `a negative count is rejected`() {
        assertFailsWith<IllegalArgumentException> { CourseRating(average = 4.0, count = -1) }
    }

    @Test
    fun `a rating summary becomes a course rating with its average and count`() {
        val summary = RatingSummary.of(average = 4.5, count = 2, distribution = mapOf(4 to 1, 5 to 1))
        assertEquals(CourseRating(average = 4.5, count = 2), summary.toCourseRating())
    }

    @Test
    fun `an empty rating summary becomes none`() {
        assertEquals(CourseRating.NONE, RatingSummary.EMPTY.toCourseRating())
    }

    @Test
    fun `a summary built without a rating has none`() {
        val summary = CourseSummary(
            id = "c1", version = 1, author = Author("u1", "Ana"), publishedAt = "2026-11-18T08:35:00Z",
            title = "Grafos", description = "", language = "es", tags = emptyList(), moduleCount = 1,
        )
        assertEquals(CourseRating.NONE, summary.rating)
    }
}
