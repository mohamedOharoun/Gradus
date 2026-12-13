package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.course.progress.http.testSession
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Quitar la valoración (paso 15): qué llamadas se hacen, en qué orden y cuándo se corta la secuencia.
// Primero la opinión (si la hay) y después la nota: un fallo a medias deja «nota sin opinión», un estado válido.
// La traducción de cada desenlace de deleteRating a ReviewFailure está en DeleteRatingFailureTest.
class RemoveCourseReviewTest {

    private val courseId = "c1"

    // Cada llamada del gateway falso, en el orden en que llegó (los registros de la falsa son independientes).
    private class Recorder {
        val calls = mutableListOf<String>()
    }

    private fun gateway(
        recorder: Recorder,
        deleteOpinion: DeleteOpinionOutcome = DeleteOpinionOutcome.Deleted,
        deleteRating: DeleteRatingOutcome = DeleteRatingOutcome.Deleted,
    ) = FakeCourseOpinionGateway(
        deleteOpinionAnswer = { recorder.calls += "delete opinion"; deleteOpinion },
        deleteRatingAnswer = { recorder.calls += "delete rating"; deleteRating },
    )

    private suspend fun remove(gateway: CourseOpinionGateway, hasOpinion: Boolean) =
        RemoveCourseReview(gateway)(testSession, courseId, hasOpinion)

    // ── Llamadas y orden ──

    @Test
    fun `with an opinion deletes the opinion first and then the rating`() = runTest {
        val recorder = Recorder()

        remove(gateway(recorder), hasOpinion = true)

        assertEquals(listOf("delete opinion", "delete rating"), recorder.calls)
    }

    @Test
    fun `without an opinion only deletes the rating`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder)

        remove(fake, hasOpinion = false)

        assertEquals(listOf("delete rating"), recorder.calls)
        assertTrue(fake.deleteOpinionRequests.isEmpty())
    }

    @Test
    fun `both calls go to the given course`() = runTest {
        val fake = gateway(Recorder())

        remove(fake, hasOpinion = true)

        assertEquals(listOf(courseId), fake.deleteOpinionRequests)
        assertEquals(listOf(courseId), fake.deleteRatingRequests)
    }

    // ── Todo sale bien ──

    @Test
    fun `with an opinion and both calls succeeding it is removed`() = runTest {
        assertEquals(ReviewRemoval.Removed, remove(gateway(Recorder()), hasOpinion = true))
    }

    @Test
    fun `without an opinion and a successful call it is removed`() = runTest {
        assertEquals(ReviewRemoval.Removed, remove(gateway(Recorder()), hasOpinion = false))
    }

    // ── Falla la primera llamada: no se hace la segunda ──

    @Test
    fun `a failed deleteOpinion does not delete the rating and is a failure`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder, deleteOpinion = DeleteOpinionOutcome.Unreachable)

        val result = remove(fake, hasOpinion = true)

        assertEquals(ReviewRemoval.Failed(ReviewFailure.UNREACHABLE), result)
        assertEquals(listOf("delete opinion"), recorder.calls)
        assertTrue(fake.deleteRatingRequests.isEmpty())
    }

    @Test
    fun `a failed deleteOpinion with NotFound is COURSE_NOT_FOUND`() = runTest {
        val fake = gateway(Recorder(), deleteOpinion = DeleteOpinionOutcome.NotFound)

        assertEquals(ReviewRemoval.Failed(ReviewFailure.COURSE_NOT_FOUND), remove(fake, hasOpinion = true))
    }

    // ── Falla deleteRating ──

    @Test
    fun `a failed deleteRating after a deleted opinion is partially removed`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder, deleteRating = DeleteRatingOutcome.ServerFailure)

        val result = remove(fake, hasOpinion = true)

        assertEquals(ReviewRemoval.PartiallyRemoved(ReviewFailure.SERVER_FAILURE), result)
        assertEquals(listOf("delete opinion", "delete rating"), recorder.calls)
    }

    @Test
    fun `a failed deleteRating without opinion is a failure and not partial`() = runTest {
        val fake = gateway(Recorder(), deleteRating = DeleteRatingOutcome.ServerFailure)

        assertEquals(ReviewRemoval.Failed(ReviewFailure.SERVER_FAILURE), remove(fake, hasOpinion = false))
    }

    @Test
    fun `a not found deleteRating after a deleted opinion is partially removed with COURSE_NOT_FOUND`() = runTest {
        val fake = gateway(Recorder(), deleteRating = DeleteRatingOutcome.NotFound)

        assertEquals(ReviewRemoval.PartiallyRemoved(ReviewFailure.COURSE_NOT_FOUND), remove(fake, hasOpinion = true))
    }

    @Test
    fun `a not found deleteRating without opinion is a failure with COURSE_NOT_FOUND`() = runTest {
        val fake = gateway(Recorder(), deleteRating = DeleteRatingOutcome.NotFound)

        assertEquals(ReviewRemoval.Failed(ReviewFailure.COURSE_NOT_FOUND), remove(fake, hasOpinion = false))
    }

    // ── Otros desenlaces ──

    @Test
    fun `an expired session in deleteRating is reported as SESSION_EXPIRED`() = runTest {
        val fake = gateway(Recorder(), deleteRating = DeleteRatingOutcome.SessionExpired)

        assertEquals(ReviewRemoval.Failed(ReviewFailure.SESSION_EXPIRED), remove(fake, hasOpinion = false))
    }

    @Test
    fun `an unreachable server in deleteRating is reported as UNREACHABLE`() = runTest {
        val fake = gateway(Recorder(), deleteRating = DeleteRatingOutcome.Unreachable)

        assertEquals(ReviewRemoval.PartiallyRemoved(ReviewFailure.UNREACHABLE), remove(fake, hasOpinion = true))
    }

    // El DELETE no exige inscripción: ningún desenlace de las dos llamadas se traduce a NOT_ENROLLED.
    @Test
    fun `NOT_ENROLLED never comes out of a removal`() = runTest {
        val opinionOutcomes = listOf(
            DeleteOpinionOutcome.Deleted, DeleteOpinionOutcome.NotFound, DeleteOpinionOutcome.SessionExpired,
            DeleteOpinionOutcome.Unreachable, DeleteOpinionOutcome.ServerFailure,
        )
        val ratingOutcomes = listOf(
            DeleteRatingOutcome.Deleted, DeleteRatingOutcome.NotFound, DeleteRatingOutcome.SessionExpired,
            DeleteRatingOutcome.Unreachable, DeleteRatingOutcome.ServerFailure,
        )
        val failures = buildList {
            for (opinion in opinionOutcomes) for (rating in ratingOutcomes) for (hasOpinion in listOf(true, false)) {
                when (val result = remove(gateway(Recorder(), opinion, rating), hasOpinion)) {
                    ReviewRemoval.Removed -> Unit
                    is ReviewRemoval.PartiallyRemoved -> add(result.failure)
                    is ReviewRemoval.Failed -> add(result.failure)
                }
            }
        }

        assertTrue(failures.isNotEmpty())
        assertTrue(ReviewFailure.NOT_ENROLLED !in failures)
    }
}
