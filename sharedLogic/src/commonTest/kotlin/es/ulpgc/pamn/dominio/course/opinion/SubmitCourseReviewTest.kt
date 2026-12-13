package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.account.ServerFieldError
import es.ulpgc.pamn.dominio.course.progress.http.testSession
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Publicar la hoja (D3): qué llamadas se hacen, en qué orden y cuándo se corta la secuencia.
// La traducción de cada desenlace a ReviewFailure está en SubmitCourseReviewFailuresTest.
class SubmitCourseReviewTest {

    private val courseId = "c1"

    // Cada llamada del gateway falso, en el orden en que llegó (los registros son independientes).
    private class Recorder {
        val calls = mutableListOf<String>()
    }

    private fun gateway(
        recorder: Recorder,
        rate: RateOutcome = RateOutcome.Rated,
        save: SaveOpinionOutcome = SaveOpinionOutcome.Saved,
        delete: DeleteOpinionOutcome = DeleteOpinionOutcome.Deleted,
    ) = FakeCourseOpinionGateway(
        rateAnswer = { _, stars -> recorder.calls += "rate ${stars.value}"; rate },
        saveOpinionAnswer = { _, text -> recorder.calls += "save ${text.value}"; save },
        deleteOpinionAnswer = { recorder.calls += "delete"; delete },
    )

    private suspend fun submit(gateway: CourseOpinionGateway, plan: ReviewPlan) =
        SubmitCourseReview(gateway)(testSession, courseId, plan)

    // ── Cada combinación del plan ──

    @Test
    fun `only rating calls rate and is published`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder)

        val result = submit(fake, ReviewPlan(rating(4.0), OpinionAction.Keep))

        assertEquals(ReviewSubmission.Published, result)
        assertEquals(listOf("rate 4.0"), recorder.calls)
        assertEquals(listOf(RatedRequest(courseId, rating(4.0))), fake.rateRequests)
    }

    @Test
    fun `rating and saving call rate and then saveOpinion`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder)

        val result = submit(fake, ReviewPlan(rating(5.0), OpinionAction.Save(opinionText("Muy claro"))))

        assertEquals(ReviewSubmission.Published, result)
        assertEquals(listOf("rate 5.0", "save Muy claro"), recorder.calls)
        assertEquals(listOf(SavedOpinionRequest(courseId, opinionText("Muy claro"))), fake.saveOpinionRequests)
    }

    @Test
    fun `rating and deleting call rate and then deleteOpinion`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder)

        val result = submit(fake, ReviewPlan(rating(2.0), OpinionAction.Delete))

        assertEquals(ReviewSubmission.Published, result)
        assertEquals(listOf("rate 2.0", "delete"), recorder.calls)
        assertEquals(listOf(courseId), fake.deleteOpinionRequests)
    }

    @Test
    fun `only saving calls saveOpinion without rating`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder)

        val result = submit(fake, ReviewPlan(null, OpinionAction.Save(opinionText("Mejor"))))

        assertEquals(ReviewSubmission.Published, result)
        assertEquals(listOf("save Mejor"), recorder.calls)
        assertTrue(fake.rateRequests.isEmpty())
    }

    @Test
    fun `only deleting calls deleteOpinion without rating`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder)

        val result = submit(fake, ReviewPlan(null, OpinionAction.Delete))

        assertEquals(ReviewSubmission.Published, result)
        assertEquals(listOf("delete"), recorder.calls)
        assertTrue(fake.rateRequests.isEmpty())
    }

    @Test
    fun `an empty plan is published without any call`() = runTest {
        val recorder = Recorder()

        val result = submit(gateway(recorder), ReviewPlan(null, OpinionAction.Keep))

        assertEquals(ReviewSubmission.Published, result)
        assertTrue(recorder.calls.isEmpty())
    }

    // ── Fallo en la primera llamada: no se hace la segunda ──

    @Test
    fun `a failed rate does not save the opinion and nothing is published`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder, rate = RateOutcome.Unreachable)

        val result = submit(fake, ReviewPlan(rating(4.0), OpinionAction.Save(opinionText("Bien"))))

        assertEquals(ReviewSubmission.Failed(ReviewFailure.UNREACHABLE), result)
        assertEquals(listOf("rate 4.0"), recorder.calls)
        assertTrue(fake.saveOpinionRequests.isEmpty())
    }

    @Test
    fun `a failed rate does not delete the opinion and nothing is published`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder, rate = RateOutcome.SessionExpired)

        val result = submit(fake, ReviewPlan(rating(4.0), OpinionAction.Delete))

        assertEquals(ReviewSubmission.Failed(ReviewFailure.SESSION_EXPIRED), result)
        assertTrue(fake.deleteOpinionRequests.isEmpty())
    }

    @Test
    fun `a failed rate without opinion is a failure`() = runTest {
        val result = submit(gateway(Recorder(), rate = RateOutcome.OwnCourse), ReviewPlan(rating(4.0), OpinionAction.Keep))

        assertEquals(ReviewSubmission.Failed(ReviewFailure.OWN_COURSE), result)
    }

    // ── Fallo en la segunda llamada: la nota queda guardada ──

    @Test
    fun `a failed save after a saved rating is partially published`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder, save = SaveOpinionOutcome.Unreachable)

        val result = submit(fake, ReviewPlan(rating(4.0), OpinionAction.Save(opinionText("Bien"))))

        assertEquals(ReviewSubmission.PartiallyPublished(ReviewFailure.UNREACHABLE), result)
        assertEquals(listOf("rate 4.0", "save Bien"), recorder.calls)
    }

    @Test
    fun `a failed delete after a saved rating is partially published`() = runTest {
        val recorder = Recorder()
        val fake = gateway(recorder, delete = DeleteOpinionOutcome.SessionExpired)

        val result = submit(fake, ReviewPlan(rating(4.0), OpinionAction.Delete))

        assertEquals(ReviewSubmission.PartiallyPublished(ReviewFailure.SESSION_EXPIRED), result)
        assertEquals(listOf("rate 4.0", "delete"), recorder.calls)
    }

    // La hoja marca el campo de texto y conserva la nota guardada.
    @Test
    fun `a rejected save after a saved rating is partially published with opinion rejected`() = runTest {
        val rejected = SaveOpinionOutcome.Rejected(listOf(ServerFieldError("comment", "INVALID_OPINION")))
        val fake = gateway(Recorder(), save = rejected)

        val result = submit(fake, ReviewPlan(rating(4.0), OpinionAction.Save(opinionText("Bien"))))

        assertEquals(ReviewSubmission.PartiallyPublished(ReviewFailure.OPINION_REJECTED), result)
    }

    // ── Plan solo de opinión: su fallo no es parcial ──

    @Test
    fun `a failed save without rating is a failure and not partial`() = runTest {
        val fake = gateway(Recorder(), save = SaveOpinionOutcome.Unreachable)

        val result = submit(fake, ReviewPlan(null, OpinionAction.Save(opinionText("Bien"))))

        assertEquals(ReviewSubmission.Failed(ReviewFailure.UNREACHABLE), result)
    }

    @Test
    fun `a failed delete without rating is a failure and not partial`() = runTest {
        val fake = gateway(Recorder(), delete = DeleteOpinionOutcome.Unreachable)

        val result = submit(fake, ReviewPlan(null, OpinionAction.Delete))

        assertEquals(ReviewSubmission.Failed(ReviewFailure.UNREACHABLE), result)
    }

    // ── Del borrador al caso de uso ──

    @Test
    fun `a retry after a partial publication only sends the opinion`() = runTest {
        val recorder = Recorder()
        val draft = ReviewDraft.start(null, null).withStars(4).withText("Bien")
        val first = submit(gateway(recorder, save = SaveOpinionOutcome.Unreachable), checkNotNull(draft.plan()))
        recorder.calls.clear()

        val retry = submit(gateway(recorder), checkNotNull(draft.withSavedRating().plan()))

        assertEquals(ReviewSubmission.PartiallyPublished(ReviewFailure.UNREACHABLE), first)
        assertEquals(ReviewSubmission.Published, retry)
        assertEquals(listOf("save Bien"), recorder.calls)
    }
}
