package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Cómo se traduce cada desenlace de deleteRating a ReviewFailure (null = la llamada salió bien).
class DeleteRatingFailureTest {

    @Test
    fun `deleted is not a failure`() {
        assertNull(DeleteRatingOutcome.Deleted.failure())
    }

    @Test
    fun `not found is COURSE_NOT_FOUND`() {
        assertEquals(ReviewFailure.COURSE_NOT_FOUND, DeleteRatingOutcome.NotFound.failure())
    }

    @Test
    fun `session expired is SESSION_EXPIRED`() {
        assertEquals(ReviewFailure.SESSION_EXPIRED, DeleteRatingOutcome.SessionExpired.failure())
    }

    @Test
    fun `unreachable is UNREACHABLE`() {
        assertEquals(ReviewFailure.UNREACHABLE, DeleteRatingOutcome.Unreachable.failure())
    }

    @Test
    fun `server failure is SERVER_FAILURE`() {
        assertEquals(ReviewFailure.SERVER_FAILURE, DeleteRatingOutcome.ServerFailure.failure())
    }
}
