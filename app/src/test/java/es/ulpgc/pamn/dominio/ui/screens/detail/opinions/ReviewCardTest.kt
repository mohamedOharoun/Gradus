package es.ulpgc.pamn.dominio.ui.screens.detail.opinions

import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.OpinionTextParse
import es.ulpgc.pamn.dominio.course.opinion.OwnOpinion
import es.ulpgc.pamn.dominio.course.opinion.ReviewEligibility
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

// Qué tarjeta se pinta según los permisos (D1) y mi valoración (D5). Función pura, sin Compose.
class ReviewCardTest {

    private val moment = Instant.parse("2026-12-01T10:00:00Z")
    private val rating = StarRating.of(3.5)!!
    private val opinion = OwnOpinion(
        text = (OpinionText.parse("Muy claro.") as OpinionTextParse.Valid).text,
        createdAt = moment,
        updatedAt = moment,
    )

    private val cannotReview = listOf(
        ReviewEligibility.NO_SESSION,
        ReviewEligibility.OWN_COURSE,
        ReviewEligibility.NOT_ENROLLED,
    )

    private val everyMine = listOf(
        MyReview.NotApplicable,
        MyReview.Loading,
        MyReview.Failed,
        MyReview.Loaded(null, null),
        MyReview.Loaded(rating, opinion),
    )

    @Test
    fun without_permission_there_is_no_card_whatever_mine_says() {
        cannotReview.forEach { eligibility ->
            everyMine.forEach { mine ->
                assertEquals("$eligibility / $mine", ReviewCard.None, reviewCard(eligibility, mine))
            }
        }
    }

    @Test
    fun can_review_but_mine_not_applicable_has_no_card_after_a_401() {
        assertEquals(ReviewCard.None, reviewCard(ReviewEligibility.CAN_REVIEW, MyReview.NotApplicable))
    }

    @Test
    fun can_review_while_loading_mine_shows_the_loading_card() {
        assertEquals(ReviewCard.Loading, reviewCard(ReviewEligibility.CAN_REVIEW, MyReview.Loading))
    }

    @Test
    fun can_review_when_mine_failed_shows_the_rate_card() {
        assertEquals(ReviewCard.Rate, reviewCard(ReviewEligibility.CAN_REVIEW, MyReview.Failed))
    }

    @Test
    fun can_review_without_a_rating_shows_the_rate_card() {
        assertEquals(ReviewCard.Rate, reviewCard(ReviewEligibility.CAN_REVIEW, MyReview.Loaded(null, null)))
    }

    @Test
    fun can_review_with_an_opinion_but_no_rating_shows_the_rate_card() {
        assertEquals(ReviewCard.Rate, reviewCard(ReviewEligibility.CAN_REVIEW, MyReview.Loaded(null, opinion)))
    }

    @Test
    fun can_review_with_a_rating_and_no_opinion_shows_mine_without_text() {
        assertEquals(
            ReviewCard.Mine(rating, null),
            reviewCard(ReviewEligibility.CAN_REVIEW, MyReview.Loaded(rating, null)),
        )
    }

    @Test
    fun can_review_with_rating_and_opinion_shows_mine_keeping_the_half_star() {
        val card = reviewCard(ReviewEligibility.CAN_REVIEW, MyReview.Loaded(rating, opinion))
        assertEquals(ReviewCard.Mine(rating, opinion), card)
        assertEquals(7, (card as ReviewCard.Mine).rating.halves)
    }
}
