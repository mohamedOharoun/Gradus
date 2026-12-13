package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.course.opinion.RatingSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class RatingVotesTest {

    @Test
    fun votes_go_from_five_stars_down_to_one() {
        val summary = RatingSummary(
            average = 4.3,
            count = 18,
            distribution = mapOf(1 to 0, 2 to 1, 3 to 1, 4 to 4, 5 to 12),
        )
        assertEquals(listOf(12, 4, 1, 1, 0), summary.votesFiveToOne())
    }

    @Test
    fun an_unvoted_note_counts_as_zero_votes() {
        val summary = RatingSummary(
            average = 5.0,
            count = 2,
            distribution = mapOf(1 to 0, 2 to 0, 3 to 0, 4 to 0, 5 to 2),
        )
        assertEquals(listOf(2, 0, 0, 0, 0), summary.votesFiveToOne())
    }

    @Test
    fun the_empty_summary_has_no_votes() {
        assertEquals(listOf(0, 0, 0, 0, 0), RatingSummary.EMPTY.votesFiveToOne())
    }
}
