package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.account.ServerFieldError
import es.ulpgc.pamn.dominio.course.progress.http.testSession
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

// Cómo llega cada desenlace de error de rate, saveOpinion y deleteOpinion a la hoja (ReviewFailure).
// Cada llamada tiene su propia tabla de Rejected: rate solo reconoce stars/INVALID_RATING y saveOpinion
// solo comment/INVALID_OPINION; lo demás es un fallo de la app (SERVER_FAILURE).
class SubmitCourseReviewFailuresTest {

    private val starsInvalid = ServerFieldError("stars", "INVALID_RATING")
    private val commentInvalid = ServerFieldError("comment", "INVALID_OPINION")

    // Cada plan hace una sola llamada, así que su fallo es Failed (nunca parcial).
    private suspend fun failureOfRate(outcome: RateOutcome): ReviewSubmission =
        SubmitCourseReview(FakeCourseOpinionGateway(rateAnswer = { _, _ -> outcome }))(
            testSession, "c1", ReviewPlan(rating(4.0), OpinionAction.Keep),
        )

    private suspend fun failureOfSave(outcome: SaveOpinionOutcome): ReviewSubmission =
        SubmitCourseReview(FakeCourseOpinionGateway(saveOpinionAnswer = { _, _ -> outcome }))(
            testSession, "c1", ReviewPlan(null, OpinionAction.Save(opinionText("Bien"))),
        )

    private suspend fun failureOfDelete(outcome: DeleteOpinionOutcome): ReviewSubmission =
        SubmitCourseReview(FakeCourseOpinionGateway(deleteOpinionAnswer = { outcome }))(
            testSession, "c1", ReviewPlan(null, OpinionAction.Delete),
        )

    private fun failed(failure: ReviewFailure) = ReviewSubmission.Failed(failure)

    // ── rate ──

    @Test
    fun `rate rejected with stars INVALID_RATING is rating rejected`() = runTest {
        assertEquals(failed(ReviewFailure.RATING_REJECTED), failureOfRate(RateOutcome.Rejected(listOf(starsInvalid))))
    }

    @Test
    fun `rate rejected finds stars INVALID_RATING after an unknown error`() = runTest {
        val errors = listOf(ServerFieldError("body", "MALFORMED_BODY"), starsInvalid)

        assertEquals(failed(ReviewFailure.RATING_REJECTED), failureOfRate(RateOutcome.Rejected(errors)))
    }

    @Test
    fun `rate rejected with stars and another code is a server failure`() = runTest {
        val errors = listOf(ServerFieldError("stars", "REQUIRED"))

        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfRate(RateOutcome.Rejected(errors)))
    }

    @Test
    fun `rate rejected with another field and INVALID_RATING is a server failure`() = runTest {
        val errors = listOf(ServerFieldError("rating", "INVALID_RATING"))

        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfRate(RateOutcome.Rejected(errors)))
    }

    @Test
    fun `rate rejected with comment INVALID_OPINION is a server failure`() = runTest {
        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfRate(RateOutcome.Rejected(listOf(commentInvalid))))
    }

    @Test
    fun `rate rejected with body MALFORMED_BODY is a server failure`() = runTest {
        val errors = listOf(ServerFieldError("body", "MALFORMED_BODY"))

        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfRate(RateOutcome.Rejected(errors)))
    }

    @Test
    fun `rate rejected without errors is a server failure`() = runTest {
        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfRate(RateOutcome.Rejected(emptyList())))
    }

    @Test
    fun `rate own course is own course`() = runTest {
        assertEquals(failed(ReviewFailure.OWN_COURSE), failureOfRate(RateOutcome.OwnCourse))
    }

    @Test
    fun `rate not enrolled is not enrolled`() = runTest {
        assertEquals(failed(ReviewFailure.NOT_ENROLLED), failureOfRate(RateOutcome.NotEnrolled))
    }

    @Test
    fun `rate not found is course not found`() = runTest {
        assertEquals(failed(ReviewFailure.COURSE_NOT_FOUND), failureOfRate(RateOutcome.NotFound))
    }

    @Test
    fun `rate session expired is session expired`() = runTest {
        assertEquals(failed(ReviewFailure.SESSION_EXPIRED), failureOfRate(RateOutcome.SessionExpired))
    }

    @Test
    fun `rate unreachable is unreachable`() = runTest {
        assertEquals(failed(ReviewFailure.UNREACHABLE), failureOfRate(RateOutcome.Unreachable))
    }

    @Test
    fun `rate server failure is server failure`() = runTest {
        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfRate(RateOutcome.ServerFailure))
    }

    // ── saveOpinion ──

    @Test
    fun `save rejected with comment INVALID_OPINION is opinion rejected`() = runTest {
        val outcome = SaveOpinionOutcome.Rejected(listOf(commentInvalid))

        assertEquals(failed(ReviewFailure.OPINION_REJECTED), failureOfSave(outcome))
    }

    @Test
    fun `save rejected finds comment INVALID_OPINION after an unknown error`() = runTest {
        val outcome = SaveOpinionOutcome.Rejected(listOf(ServerFieldError("body", "MALFORMED_BODY"), commentInvalid))

        assertEquals(failed(ReviewFailure.OPINION_REJECTED), failureOfSave(outcome))
    }

    @Test
    fun `save rejected with comment and another code is a server failure`() = runTest {
        val outcome = SaveOpinionOutcome.Rejected(listOf(ServerFieldError("comment", "TOO_LONG")))

        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfSave(outcome))
    }

    @Test
    fun `save rejected with another field and INVALID_OPINION is a server failure`() = runTest {
        val outcome = SaveOpinionOutcome.Rejected(listOf(ServerFieldError("text", "INVALID_OPINION")))

        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfSave(outcome))
    }

    @Test
    fun `save rejected with stars INVALID_RATING is a server failure`() = runTest {
        val outcome = SaveOpinionOutcome.Rejected(listOf(starsInvalid))

        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfSave(outcome))
    }

    @Test
    fun `save rejected with body MALFORMED_BODY is a server failure`() = runTest {
        val outcome = SaveOpinionOutcome.Rejected(listOf(ServerFieldError("body", "MALFORMED_BODY")))

        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfSave(outcome))
    }

    @Test
    fun `save rejected without errors is a server failure`() = runTest {
        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfSave(SaveOpinionOutcome.Rejected(emptyList())))
    }

    @Test
    fun `save own course is own course`() = runTest {
        assertEquals(failed(ReviewFailure.OWN_COURSE), failureOfSave(SaveOpinionOutcome.OwnCourse))
    }

    @Test
    fun `save not enrolled is not enrolled`() = runTest {
        assertEquals(failed(ReviewFailure.NOT_ENROLLED), failureOfSave(SaveOpinionOutcome.NotEnrolled))
    }

    // Con nota y texto, si la nota se guardó y la opinión da NOT_ENROLLED (la inscripción se perdió entre las dos
    // llamadas), es un parcial con ese motivo.
    @Test
    fun `save not enrolled after the rating is a partial with that reason`() = runTest {
        val submit = SubmitCourseReview(
            FakeCourseOpinionGateway(
                rateAnswer = { _, _ -> RateOutcome.Rated },
                saveOpinionAnswer = { _, _ -> SaveOpinionOutcome.NotEnrolled },
            ),
        )
        val plan = ReviewPlan(rating(4.0), OpinionAction.Save(opinionText("Bien")))

        assertEquals(
            ReviewSubmission.PartiallyPublished(ReviewFailure.NOT_ENROLLED),
            submit(testSession, "c1", plan),
        )
    }

    @Test
    fun `save not found is course not found`() = runTest {
        assertEquals(failed(ReviewFailure.COURSE_NOT_FOUND), failureOfSave(SaveOpinionOutcome.NotFound))
    }

    @Test
    fun `save session expired is session expired`() = runTest {
        assertEquals(failed(ReviewFailure.SESSION_EXPIRED), failureOfSave(SaveOpinionOutcome.SessionExpired))
    }

    @Test
    fun `save unreachable is unreachable`() = runTest {
        assertEquals(failed(ReviewFailure.UNREACHABLE), failureOfSave(SaveOpinionOutcome.Unreachable))
    }

    @Test
    fun `save server failure is server failure`() = runTest {
        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfSave(SaveOpinionOutcome.ServerFailure))
    }

    // ── deleteOpinion (no tiene Rejected ni OwnCourse) ──

    @Test
    fun `delete not found is course not found`() = runTest {
        assertEquals(failed(ReviewFailure.COURSE_NOT_FOUND), failureOfDelete(DeleteOpinionOutcome.NotFound))
    }

    @Test
    fun `delete session expired is session expired`() = runTest {
        assertEquals(failed(ReviewFailure.SESSION_EXPIRED), failureOfDelete(DeleteOpinionOutcome.SessionExpired))
    }

    @Test
    fun `delete unreachable is unreachable`() = runTest {
        assertEquals(failed(ReviewFailure.UNREACHABLE), failureOfDelete(DeleteOpinionOutcome.Unreachable))
    }

    @Test
    fun `delete server failure is server failure`() = runTest {
        assertEquals(failed(ReviewFailure.SERVER_FAILURE), failureOfDelete(DeleteOpinionOutcome.ServerFailure))
    }
}
