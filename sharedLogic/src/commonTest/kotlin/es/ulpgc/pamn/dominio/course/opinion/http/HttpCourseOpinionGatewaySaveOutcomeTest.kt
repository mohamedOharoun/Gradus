package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.account.ServerFieldError
import es.ulpgc.pamn.dominio.account.http.json
import es.ulpgc.pamn.dominio.course.opinion.SaveOpinionOutcome
import es.ulpgc.pamn.dominio.course.progress.http.testSession
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

// Qué desenlace sale de cada respuesta del servidor a saveOpinion. La petición está en
// HttpCourseOpinionGatewaySaveRequestTest.
class HttpCourseOpinionGatewaySaveOutcomeTest {

    private val text = opinionText("Por fin entiendo Dijkstra.")

    private suspend fun saveAnswering(status: HttpStatusCode, body: String = "{}"): SaveOpinionOutcome =
        opinionGatewayAnswering { json(status, body) }.saveOpinion(testSession, WRITE_COURSE_ID, text)

    // ── Éxito: cualquier 2xx, sin leer el cuerpo ──

    @Test
    fun `200 is saved`() = runTest {
        val body = """{"comment": "Por fin entiendo Dijkstra.", "createdAt": "2026-11-28T10:00:00Z", "updatedAt": "2026-11-28T10:00:00Z"}"""
        assertEquals(SaveOpinionOutcome.Saved, saveAnswering(HttpStatusCode.OK, body))
    }

    @Test
    fun `200 with an unreadable body is still saved`() = runTest {
        assertEquals(SaveOpinionOutcome.Saved, saveAnswering(HttpStatusCode.OK, "esto no es JSON"))
    }

    @Test
    fun `200 with an empty body is still saved`() = runTest {
        assertEquals(SaveOpinionOutcome.Saved, saveAnswering(HttpStatusCode.OK, ""))
    }

    @Test
    fun `204 is saved`() = runTest {
        assertEquals(SaveOpinionOutcome.Saved, saveAnswering(HttpStatusCode.NoContent, ""))
    }

    // ── Errores ──

    @Test
    fun `400 is rejected with the error of the comment`() = runTest {
        assertEquals(
            SaveOpinionOutcome.Rejected(listOf(ServerFieldError("comment", "INVALID_OPINION"))),
            saveAnswering(HttpStatusCode.BadRequest, errorsJson("comment", "INVALID_OPINION")),
        )
    }

    @Test
    fun `400 with a malformed body error is rejected`() = runTest {
        assertEquals(
            SaveOpinionOutcome.Rejected(listOf(ServerFieldError("body", "MALFORMED_BODY"))),
            saveAnswering(HttpStatusCode.BadRequest, errorsJson("body", "MALFORMED_BODY")),
        )
    }

    // Un 400 legible pero sin errores sigue siendo Rejected: la lista vacía es lo que dijo el servidor.
    @Test
    fun `400 with an empty error list is rejected with no errors`() = runTest {
        assertEquals(
            SaveOpinionOutcome.Rejected(emptyList()),
            saveAnswering(HttpStatusCode.BadRequest, """{"errors": []}"""),
        )
    }

    @Test
    fun `400 with an unreadable body is a server failure`() = runTest {
        assertEquals(SaveOpinionOutcome.ServerFailure, saveAnswering(HttpStatusCode.BadRequest, "esto no es JSON"))
    }

    @Test
    fun `403 is own course`() = runTest {
        assertEquals(
            SaveOpinionOutcome.OwnCourse,
            saveAnswering(HttpStatusCode.Forbidden, errorsJson("id", "CANNOT_OPINE_OWN_COURSE")),
        )
    }

    @Test
    fun `403 with another code is still own course`() = runTest {
        assertEquals(
            SaveOpinionOutcome.OwnCourse,
            saveAnswering(HttpStatusCode.Forbidden, errorsJson("id", "SOMETHING_NEW")),
        )
    }

    @Test
    fun `403 with an unreadable body is still own course`() = runTest {
        assertEquals(SaveOpinionOutcome.OwnCourse, saveAnswering(HttpStatusCode.Forbidden, "esto no es JSON"))
    }

    @Test
    fun `403 with an empty body is still own course`() = runTest {
        assertEquals(SaveOpinionOutcome.OwnCourse, saveAnswering(HttpStatusCode.Forbidden, ""))
    }

    @Test
    fun `403 with NOT_ENROLLED is not enrolled`() = runTest {
        assertEquals(
            SaveOpinionOutcome.NotEnrolled,
            saveAnswering(HttpStatusCode.Forbidden, errorsJson("id", "NOT_ENROLLED")),
        )
    }

    @Test
    fun `403 with NOT_ENROLLED in another field is not enrolled`() = runTest {
        assertEquals(
            SaveOpinionOutcome.NotEnrolled,
            saveAnswering(HttpStatusCode.Forbidden, errorsJson("comment", "NOT_ENROLLED")),
        )
    }

    @Test
    fun `403 with NOT_ENROLLED after another error is not enrolled`() = runTest {
        val body = """{"errors": [{"field": "id", "code": "SOMETHING_NEW"}, {"field": "id", "code": "NOT_ENROLLED"}]}"""
        assertEquals(SaveOpinionOutcome.NotEnrolled, saveAnswering(HttpStatusCode.Forbidden, body))
    }

    @Test
    fun `403 with a code that only resembles NOT_ENROLLED is own course`() = runTest {
        assertEquals(
            SaveOpinionOutcome.OwnCourse,
            saveAnswering(HttpStatusCode.Forbidden, errorsJson("id", "not_enrolled")),
        )
    }

    @Test
    fun `403 whose body fails to read is unreachable`() = runTest {
        val gateway = opinionGatewayAnswering { forbiddenWithBrokenBody() }
        assertEquals(SaveOpinionOutcome.Unreachable, gateway.saveOpinion(testSession, WRITE_COURSE_ID, text))
    }

    @Test
    fun `404 is not found`() = runTest {
        assertEquals(
            SaveOpinionOutcome.NotFound,
            saveAnswering(HttpStatusCode.NotFound, errorsJson("id", "COURSE_NOT_FOUND")),
        )
    }

    @Test
    fun `401 is an expired session`() = runTest {
        assertEquals(
            SaveOpinionOutcome.SessionExpired,
            saveAnswering(HttpStatusCode.Unauthorized, errorsJson("authorization", "UNAUTHENTICATED")),
        )
    }

    // Un código que la app no espera (aquí un 409) no es ninguno de los desenlaces con nombre.
    @Test
    fun `a conflict in saveOpinion is a server failure`() = runTest {
        assertEquals(
            SaveOpinionOutcome.ServerFailure,
            saveAnswering(HttpStatusCode.Conflict, errorsJson("id", "SOMETHING_NEW")),
        )
    }

    @Test
    fun `5xx is a server failure`() = runTest {
        assertEquals(SaveOpinionOutcome.ServerFailure, saveAnswering(HttpStatusCode.InternalServerError))
    }

    @Test
    fun `no network is unreachable`() = runTest {
        val gateway = opinionGatewayAnswering { throw IOException("sin red") }
        assertEquals(SaveOpinionOutcome.Unreachable, gateway.saveOpinion(testSession, WRITE_COURSE_ID, text))
    }
}
