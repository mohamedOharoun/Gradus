package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.account.ServerFieldError
import es.ulpgc.pamn.dominio.account.http.json
import es.ulpgc.pamn.dominio.course.opinion.RateOutcome
import es.ulpgc.pamn.dominio.course.progress.http.testSession
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

// Qué desenlace sale de cada respuesta del servidor a rate. La petición está en
// HttpCourseOpinionGatewayRateRequestTest.
class HttpCourseOpinionGatewayRateOutcomeTest {

    private suspend fun rateAnswering(status: HttpStatusCode, body: String = "{}"): RateOutcome =
        opinionGatewayAnswering { json(status, body) }.rate(testSession, WRITE_COURSE_ID, stars(4.5))

    // ── Éxito: cualquier 2xx, sin leer el cuerpo ──

    @Test
    fun `200 is rated`() = runTest {
        val body = """{"stars": 4.5, "rating": {"average": 4.333333333333333, "count": 3}}"""
        assertEquals(RateOutcome.Rated, rateAnswering(HttpStatusCode.OK, body))
    }

    // Lo enviado ya está guardado: que el cuerpo no se lea no cambia el resultado.
    @Test
    fun `200 with an unreadable body is still rated`() = runTest {
        assertEquals(RateOutcome.Rated, rateAnswering(HttpStatusCode.OK, "esto no es JSON"))
    }

    @Test
    fun `200 with an empty body is still rated`() = runTest {
        assertEquals(RateOutcome.Rated, rateAnswering(HttpStatusCode.OK, ""))
    }

    // Cualquier 2xx es éxito (decisión del 2026-12-12): reintentar por nada sería peor que fiarse.
    @Test
    fun `204 is rated`() = runTest {
        assertEquals(RateOutcome.Rated, rateAnswering(HttpStatusCode.NoContent, ""))
    }

    // ── Errores ──

    @Test
    fun `400 is rejected with the error of the stars`() = runTest {
        assertEquals(
            RateOutcome.Rejected(listOf(ServerFieldError("stars", "INVALID_RATING"))),
            rateAnswering(HttpStatusCode.BadRequest, errorsJson("stars", "INVALID_RATING")),
        )
    }

    @Test
    fun `400 with a malformed body error is rejected`() = runTest {
        assertEquals(
            RateOutcome.Rejected(listOf(ServerFieldError("body", "MALFORMED_BODY"))),
            rateAnswering(HttpStatusCode.BadRequest, errorsJson("body", "MALFORMED_BODY")),
        )
    }

    // Un 400 legible pero sin errores sigue siendo Rejected: la lista vacía es lo que dijo el servidor.
    @Test
    fun `400 with an empty error list is rejected with no errors`() = runTest {
        assertEquals(
            RateOutcome.Rejected(emptyList()),
            rateAnswering(HttpStatusCode.BadRequest, """{"errors": []}"""),
        )
    }

    @Test
    fun `400 with an unreadable body is a server failure`() = runTest {
        assertEquals(RateOutcome.ServerFailure, rateAnswering(HttpStatusCode.BadRequest, "esto no es JSON"))
    }

    @Test
    fun `403 is own course`() = runTest {
        assertEquals(
            RateOutcome.OwnCourse,
            rateAnswering(HttpStatusCode.Forbidden, errorsJson("id", "CANNOT_RATE_OWN_COURSE")),
        )
    }

    // Cualquier 403 es OwnCourse, también uno con otro código o sin cuerpo legible.
    @Test
    fun `403 with another code is still own course`() = runTest {
        assertEquals(RateOutcome.OwnCourse, rateAnswering(HttpStatusCode.Forbidden, errorsJson("id", "SOMETHING_NEW")))
    }

    @Test
    fun `403 with an unreadable body is still own course`() = runTest {
        assertEquals(RateOutcome.OwnCourse, rateAnswering(HttpStatusCode.Forbidden, "esto no es JSON"))
    }

    @Test
    fun `403 with an empty body is still own course`() = runTest {
        assertEquals(RateOutcome.OwnCourse, rateAnswering(HttpStatusCode.Forbidden, ""))
    }

    // Solo el código exacto NOT_ENROLLED da NotEnrolled, en cualquier campo.
    @Test
    fun `403 with NOT_ENROLLED is not enrolled`() = runTest {
        assertEquals(RateOutcome.NotEnrolled, rateAnswering(HttpStatusCode.Forbidden, errorsJson("id", "NOT_ENROLLED")))
    }

    @Test
    fun `403 with NOT_ENROLLED in another field is not enrolled`() = runTest {
        assertEquals(
            RateOutcome.NotEnrolled,
            rateAnswering(HttpStatusCode.Forbidden, errorsJson("stars", "NOT_ENROLLED")),
        )
    }

    @Test
    fun `403 with NOT_ENROLLED after another error is not enrolled`() = runTest {
        val body = """{"errors": [{"field": "id", "code": "SOMETHING_NEW"}, {"field": "id", "code": "NOT_ENROLLED"}]}"""
        assertEquals(RateOutcome.NotEnrolled, rateAnswering(HttpStatusCode.Forbidden, body))
    }

    // El código se compara exacto: ni en minúsculas ni con otro nombre parecido.
    @Test
    fun `403 with a code that only resembles NOT_ENROLLED is own course`() = runTest {
        assertEquals(RateOutcome.OwnCourse, rateAnswering(HttpStatusCode.Forbidden, errorsJson("id", "not_enrolled")))
    }

    // Un corte de red a mitad del cuerpo del 403 no es OwnCourse: es Unreachable (llega a callServer).
    @Test
    fun `403 whose body fails to read is unreachable`() = runTest {
        val gateway = opinionGatewayAnswering { forbiddenWithBrokenBody() }
        assertEquals(RateOutcome.Unreachable, gateway.rate(testSession, WRITE_COURSE_ID, stars(4.0)))
    }

    @Test
    fun `404 is not found`() = runTest {
        assertEquals(RateOutcome.NotFound, rateAnswering(HttpStatusCode.NotFound, errorsJson("id", "COURSE_NOT_FOUND")))
    }

    @Test
    fun `401 is an expired session`() = runTest {
        assertEquals(
            RateOutcome.SessionExpired,
            rateAnswering(HttpStatusCode.Unauthorized, errorsJson("authorization", "UNAUTHENTICATED")),
        )
    }

    // Un código que la app no espera (aquí un 409) no es ninguno de los desenlaces con nombre.
    @Test
    fun `a conflict in rate is a server failure`() = runTest {
        assertEquals(RateOutcome.ServerFailure, rateAnswering(HttpStatusCode.Conflict, errorsJson("id", "SOMETHING_NEW")))
    }

    @Test
    fun `5xx is a server failure`() = runTest {
        assertEquals(RateOutcome.ServerFailure, rateAnswering(HttpStatusCode.InternalServerError))
    }

    @Test
    fun `no network is unreachable`() = runTest {
        val gateway = opinionGatewayAnswering { throw IOException("sin red") }
        assertEquals(RateOutcome.Unreachable, gateway.rate(testSession, WRITE_COURSE_ID, stars(4.5)))
    }
}
