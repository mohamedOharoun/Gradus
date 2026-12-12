package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReviewEligibilityTest {

    @Test
    fun noSessionIsNoSession() =
        assertEquals(ReviewEligibility.NO_SESSION, ReviewEligibility.of(null, enrolled = true, authorId = "a1"))

    @Test
    fun noSessionWinsOverOwnCourse() =
        assertEquals(ReviewEligibility.NO_SESSION, ReviewEligibility.of(null, enrolled = true, authorId = null))

    @Test
    fun noSessionAndNotEnrolledIsNoSession() =
        assertEquals(ReviewEligibility.NO_SESSION, ReviewEligibility.of(null, enrolled = false, authorId = "a1"))

    @Test
    fun authorIsOwnCourse() =
        assertEquals(ReviewEligibility.OWN_COURSE, ReviewEligibility.of("a1", enrolled = false, authorId = "a1"))

    @Test
    fun authorAlsoEnrolledIsStillOwnCourse() =
        assertEquals(ReviewEligibility.OWN_COURSE, ReviewEligibility.of("a1", enrolled = true, authorId = "a1"))

    @Test
    fun notEnrolledIsNotEnrolled() =
        assertEquals(ReviewEligibility.NOT_ENROLLED, ReviewEligibility.of("u1", enrolled = false, authorId = "a1"))

    @Test
    fun enrolledNonAuthorCanReview() =
        assertEquals(ReviewEligibility.CAN_REVIEW, ReviewEligibility.of("u1", enrolled = true, authorId = "a1"))

    @Test
    fun courseWithoutPublicationIsNotTheAuthorWhenEnrolled() =
        assertEquals(ReviewEligibility.CAN_REVIEW, ReviewEligibility.of("u1", enrolled = true, authorId = null))

    @Test
    fun courseWithoutPublicationIsNotTheAuthorWhenNotEnrolled() =
        assertEquals(ReviewEligibility.NOT_ENROLLED, ReviewEligibility.of("u1", enrolled = false, authorId = null))

    @Test
    fun onlyCanReviewAllowsReviewing() {
        assertTrue(ReviewEligibility.CAN_REVIEW.canReview)
        assertFalse(ReviewEligibility.NO_SESSION.canReview)
        assertFalse(ReviewEligibility.OWN_COURSE.canReview)
        assertFalse(ReviewEligibility.NOT_ENROLLED.canReview)
    }
}
