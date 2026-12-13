package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.course.progress.http.testSession
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// deleteRating del gateway falso: éxito por defecto, respuesta por lambda y registro en orden.
// Las demás escrituras están en FakeCourseOpinionGatewayWritesTest.
class FakeCourseOpinionGatewayDeleteRatingTest {

    @Test
    fun `by default deleteRating is deleted`() = runTest {
        assertEquals(DeleteRatingOutcome.Deleted, FakeCourseOpinionGateway().deleteRating(testSession, "c1"))
    }

    @Test
    fun `by default no rating has been deleted`() {
        assertTrue(FakeCourseOpinionGateway().deleteRatingRequests.isEmpty())
    }

    @Test
    fun `a configured deleteRating answer decides the outcome from the course`() = runTest {
        val fake = FakeCourseOpinionGateway(
            deleteRatingAnswer = { courseId -> if (courseId == "gone") DeleteRatingOutcome.NotFound else DeleteRatingOutcome.Deleted },
        )

        assertEquals(DeleteRatingOutcome.NotFound, fake.deleteRating(testSession, "gone"))
        assertEquals(DeleteRatingOutcome.Deleted, fake.deleteRating(testSession, "c1"))
    }

    // Una petición que falla también queda registrada: se pidió, aunque no se borrara.
    @Test
    fun `a failed deleteRating is still recorded`() = runTest {
        val fake = FakeCourseOpinionGateway(deleteRatingAnswer = { DeleteRatingOutcome.SessionExpired })

        fake.deleteRating(testSession, "c1")

        assertEquals(listOf("c1"), fake.deleteRatingRequests)
    }

    @Test
    fun `deleteRating requests are recorded in order and apart from the other writes`() = runTest {
        val fake = FakeCourseOpinionGateway()

        fake.deleteRating(testSession, "c2")
        fake.deleteOpinion(testSession, "c3")
        fake.deleteRating(testSession, "c1")

        assertEquals(listOf("c2", "c1"), fake.deleteRatingRequests)
        assertEquals(listOf("c3"), fake.deleteOpinionRequests)
    }
}
