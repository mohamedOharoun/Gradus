package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.account.ServerFieldError
import es.ulpgc.pamn.dominio.course.progress.http.testSession
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

// Las escrituras del gateway falso: éxito por defecto, respuestas por lambda y registro en orden.
// Las lecturas están en FakeCourseOpinionGatewayTest.
class FakeCourseOpinionGatewayWritesTest {

    private fun rating(value: Double) = checkNotNull(StarRating.of(value))

    private fun text(raw: String) = assertIs<OpinionTextParse.Valid>(OpinionText.parse(raw)).text

    // ── Respuestas por defecto: todo se guarda ──

    @Test
    fun `by default rate is rated`() = runTest {
        assertEquals(RateOutcome.Rated, FakeCourseOpinionGateway().rate(testSession, "c1", rating(4.5)))
    }

    @Test
    fun `by default saveOpinion is saved`() = runTest {
        assertEquals(SaveOpinionOutcome.Saved, FakeCourseOpinionGateway().saveOpinion(testSession, "c1", text("Bien")))
    }

    @Test
    fun `by default deleteOpinion is deleted`() = runTest {
        assertEquals(DeleteOpinionOutcome.Deleted, FakeCourseOpinionGateway().deleteOpinion(testSession, "c1"))
    }

    @Test
    fun `by default nothing has been written`() {
        val fake = FakeCourseOpinionGateway()

        assertTrue(fake.rateRequests.isEmpty())
        assertTrue(fake.saveOpinionRequests.isEmpty())
        assertTrue(fake.deleteOpinionRequests.isEmpty())
    }

    // ── Respuestas configuradas ──

    @Test
    fun `a configured rate answer decides the outcome from what was sent`() = runTest {
        val rejected = RateOutcome.Rejected(listOf(ServerFieldError("stars", "INVALID_RATING")))
        val fake = FakeCourseOpinionGateway(
            rateAnswer = { courseId, stars -> if (courseId == "own" || stars.halves == 1) RateOutcome.OwnCourse else rejected },
        )

        assertEquals(RateOutcome.OwnCourse, fake.rate(testSession, "own", rating(5.0)))
        assertEquals(RateOutcome.OwnCourse, fake.rate(testSession, "c1", rating(0.5)))
        assertEquals(rejected, fake.rate(testSession, "c1", rating(5.0)))
    }

    @Test
    fun `a configured saveOpinion answer decides the outcome from what was sent`() = runTest {
        val fake = FakeCourseOpinionGateway(
            saveOpinionAnswer = { courseId, text ->
                if (courseId == "own") SaveOpinionOutcome.OwnCourse else if (text.value == "Hola") SaveOpinionOutcome.Unreachable else SaveOpinionOutcome.Saved
            },
        )

        assertEquals(SaveOpinionOutcome.OwnCourse, fake.saveOpinion(testSession, "own", text("Bien")))
        assertEquals(SaveOpinionOutcome.Unreachable, fake.saveOpinion(testSession, "c1", text("Hola")))
        assertEquals(SaveOpinionOutcome.Saved, fake.saveOpinion(testSession, "c1", text("Bien")))
    }

    @Test
    fun `a configured deleteOpinion answer decides the outcome from the course`() = runTest {
        val fake = FakeCourseOpinionGateway(
            deleteOpinionAnswer = { courseId -> if (courseId == "gone") DeleteOpinionOutcome.NotFound else DeleteOpinionOutcome.Deleted },
        )

        assertEquals(DeleteOpinionOutcome.NotFound, fake.deleteOpinion(testSession, "gone"))
        assertEquals(DeleteOpinionOutcome.Deleted, fake.deleteOpinion(testSession, "c1"))
    }

    // Una petición que falla también queda registrada: se pidió, aunque no se guardara.
    @Test
    fun `a failed write is still recorded`() = runTest {
        val fake = FakeCourseOpinionGateway(rateAnswer = { _, _ -> RateOutcome.SessionExpired })

        fake.rate(testSession, "c1", rating(3.0))

        assertEquals(listOf(RatedRequest("c1", rating(3.0))), fake.rateRequests)
    }

    // ── Registro, en orden y sin la sesión ──

    @Test
    fun `rate requests are recorded in order`() = runTest {
        val fake = FakeCourseOpinionGateway()

        fake.rate(testSession, "c1", rating(4.5))
        fake.rate(testSession, "c2", rating(1.0))
        fake.rate(testSession, "c1", rating(5.0))

        assertEquals(
            listOf(RatedRequest("c1", rating(4.5)), RatedRequest("c2", rating(1.0)), RatedRequest("c1", rating(5.0))),
            fake.rateRequests,
        )
    }

    @Test
    fun `saveOpinion requests are recorded in order`() = runTest {
        val fake = FakeCourseOpinionGateway()

        fake.saveOpinion(testSession, "c1", text("Primera"))
        fake.saveOpinion(testSession, "c2", text("Segunda"))

        assertEquals(
            listOf(SavedOpinionRequest("c1", text("Primera")), SavedOpinionRequest("c2", text("Segunda"))),
            fake.saveOpinionRequests,
        )
    }

    @Test
    fun `deleteOpinion requests are recorded in order`() = runTest {
        val fake = FakeCourseOpinionGateway()

        fake.deleteOpinion(testSession, "c2")
        fake.deleteOpinion(testSession, "c1")

        assertEquals(listOf("c2", "c1"), fake.deleteOpinionRequests)
    }

    // Los tres registros son independientes y las lecturas no entran en ellos.
    @Test
    fun `each write goes only to its own record`() = runTest {
        val fake = FakeCourseOpinionGateway()

        fake.rate(testSession, "c1", rating(4.0))
        fake.saveOpinion(testSession, "c2", text("Bien"))
        fake.deleteOpinion(testSession, "c3")
        fake.myRating(testSession, "c4")
        fake.myOpinion(testSession, "c5")
        fake.opinions("c6")

        assertEquals(listOf(RatedRequest("c1", rating(4.0))), fake.rateRequests)
        assertEquals(listOf(SavedOpinionRequest("c2", text("Bien"))), fake.saveOpinionRequests)
        assertEquals(listOf("c3"), fake.deleteOpinionRequests)
        assertEquals(listOf("c4"), fake.myRatingRequests)
        assertEquals(listOf("c5"), fake.myOpinionRequests)
    }
}
