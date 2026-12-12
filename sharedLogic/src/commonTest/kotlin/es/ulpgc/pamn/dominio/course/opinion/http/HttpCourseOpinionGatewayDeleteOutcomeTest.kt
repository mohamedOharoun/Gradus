package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.account.http.json
import es.ulpgc.pamn.dominio.course.opinion.DeleteOpinionOutcome
import es.ulpgc.pamn.dominio.course.progress.http.testSession
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

// Qué desenlace sale de cada respuesta del servidor a deleteOpinion. La petición está en
// HttpCourseOpinionGatewayDeleteRequestTest.
class HttpCourseOpinionGatewayDeleteOutcomeTest {

    private suspend fun deleteAnswering(status: HttpStatusCode, body: String = ""): DeleteOpinionOutcome =
        opinionGatewayAnswering { json(status, body) }.deleteOpinion(testSession, WRITE_COURSE_ID)

    // ── Éxito: cualquier 2xx, sin leer el cuerpo ──

    // El servidor responde 204 sin cuerpo, hubiera opinión o no.
    @Test
    fun `204 is deleted`() = runTest {
        assertEquals(DeleteOpinionOutcome.Deleted, deleteAnswering(HttpStatusCode.NoContent))
    }

    @Test
    fun `200 is deleted`() = runTest {
        assertEquals(DeleteOpinionOutcome.Deleted, deleteAnswering(HttpStatusCode.OK, "{}"))
    }

    @Test
    fun `200 with an unreadable body is still deleted`() = runTest {
        assertEquals(DeleteOpinionOutcome.Deleted, deleteAnswering(HttpStatusCode.OK, "esto no es JSON"))
    }

    // ── Errores ──

    @Test
    fun `404 is not found`() = runTest {
        assertEquals(
            DeleteOpinionOutcome.NotFound,
            deleteAnswering(HttpStatusCode.NotFound, errorsJson("id", "COURSE_NOT_FOUND")),
        )
    }

    @Test
    fun `401 is an expired session`() = runTest {
        assertEquals(
            DeleteOpinionOutcome.SessionExpired,
            deleteAnswering(HttpStatusCode.Unauthorized, errorsJson("authorization", "UNAUTHENTICATED")),
        )
    }

    // El backend no responde 400 ni 403 a este DELETE, y el desenlace no tiene un caso para ellos.
    @Test
    fun `400 is a server failure`() = runTest {
        assertEquals(
            DeleteOpinionOutcome.ServerFailure,
            deleteAnswering(HttpStatusCode.BadRequest, errorsJson("body", "MALFORMED_BODY")),
        )
    }

    @Test
    fun `403 is a server failure`() = runTest {
        assertEquals(
            DeleteOpinionOutcome.ServerFailure,
            deleteAnswering(HttpStatusCode.Forbidden, errorsJson("id", "CANNOT_OPINE_OWN_COURSE")),
        )
    }

    // El DELETE no exige inscripción: un 403 NOT_ENROLLED aquí tampoco tiene desenlace propio.
    @Test
    fun `403 with NOT_ENROLLED is a server failure`() = runTest {
        assertEquals(
            DeleteOpinionOutcome.ServerFailure,
            deleteAnswering(HttpStatusCode.Forbidden, errorsJson("id", "NOT_ENROLLED")),
        )
    }

    @Test
    fun `5xx is a server failure`() = runTest {
        assertEquals(DeleteOpinionOutcome.ServerFailure, deleteAnswering(HttpStatusCode.InternalServerError))
    }

    @Test
    fun `no network is unreachable`() = runTest {
        val gateway = opinionGatewayAnswering { throw IOException("sin red") }
        assertEquals(DeleteOpinionOutcome.Unreachable, gateway.deleteOpinion(testSession, WRITE_COURSE_ID))
    }
}
