package es.ulpgc.pamn.dominio.ui.screens.detail

import es.ulpgc.pamn.dominio.course.opinion.RatingBars
import es.ulpgc.pamn.dominio.course.opinion.RatingSummary
import es.ulpgc.pamn.dominio.course.opinion.VisibleAverage
import es.ulpgc.pamn.dominio.model.FailureReason
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.OpinionsContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Cuándo se ve «★ 4,5 (18)» en la cabecera: solo con la lista lista y con valoraciones (D4: el número es
// `summary.count`, no `total`).
class HeaderRatingTest {

    private val summary = RatingSummary(
        average = 4.3,
        count = 18,
        distribution = mapOf(1 to 0, 2 to 1, 3 to 1, 4 to 4, 5 to 12),
    )

    private fun ready(summary: RatingSummary, total: Int = 3) = OpinionsContent.Ready(
        summary = summary,
        average = summary.average?.let { VisibleAverage.of(it) },
        bars = RatingBars.fractions(summary),
        rows = emptyList(),
        total = total,
        hasMore = false,
        page = 0,
    )

    @Test
    fun while_loading_there_is_no_rating_line() {
        assertNull(headerRatingOf(OpinionsContent.Loading))
    }

    @Test
    fun with_a_problem_there_is_no_rating_line() {
        assertNull(headerRatingOf(OpinionsContent.Problem(FailureReason.UNREACHABLE)))
    }

    @Test
    fun with_a_missing_course_there_is_no_rating_line() {
        assertNull(headerRatingOf(OpinionsContent.NotFound))
    }

    @Test
    fun without_ratings_there_is_no_rating_line() {
        assertNull(headerRatingOf(ready(RatingSummary.EMPTY, total = 0)))
    }

    @Test
    fun with_ratings_but_no_visible_average_there_is_no_rating_line() {
        val content = ready(summary).copy(average = null)
        assertNull(headerRatingOf(content))
    }

    @Test
    fun with_ratings_the_line_shows_the_average_and_the_ratings_count() {
        val rating = headerRatingOf(ready(summary))!!
        assertEquals(43, rating.average.tenths)
        assertEquals(18, rating.count)
    }

    @Test
    fun the_count_is_the_number_of_ratings_not_of_opinions_with_text() {
        assertEquals(18, headerRatingOf(ready(summary, total = 2))!!.count)
    }
}
