package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.course.progress.http.TEST_TOKEN
import es.ulpgc.pamn.dominio.course.progress.http.testSession
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

// La petición de rate (PUT /api/courses/{id}/ratings/me): método, ruta, cabeceras y cuerpo JSON exacto.
// Lo que se hace con la respuesta está en HttpCourseOpinionGatewayRateOutcomeTest.
class HttpCourseOpinionGatewayRateRequestTest {

    @Test
    fun `rate is a PUT to the own rating of the course`() = runTest {
        val sent = sentByWrite { rate(testSession, WRITE_COURSE_ID, stars(4.5)) }

        assertEquals(HttpMethod.Put, sent.method)
        assertEquals("/api/courses/$WRITE_COURSE_ID/ratings/me", sent.url.encodedPath)
    }

    @Test
    fun `rate sends the session token as a bearer`() = runTest {
        val sent = sentByWrite { rate(testSession, WRITE_COURSE_ID, stars(4.5)) }
        assertEquals("Bearer $TEST_TOKEN", sent.headers[HttpHeaders.Authorization])
    }

    @Test
    fun `rate sends the stars as a number and nothing else`() = runTest {
        val sent = sentByWrite { rate(testSession, WRITE_COURSE_ID, stars(4.5)) }
        assertEquals("""{"stars":4.5}""", sent.bodyText())
    }

    // Una nota entera sale con decimal, como la entiende el servidor (5.0).
    @Test
    fun `rate sends a whole rating with a decimal`() = runTest {
        val sent = sentByWrite { rate(testSession, WRITE_COURSE_ID, stars(5.0)) }
        assertEquals("""{"stars":5.0}""", sent.bodyText())
    }

    @Test
    fun `rate sends the lowest rating`() = runTest {
        val sent = sentByWrite { rate(testSession, WRITE_COURSE_ID, stars(0.5)) }
        assertEquals("""{"stars":0.5}""", sent.bodyText())
    }

    @Test
    fun `rate declares the body as application json`() = runTest {
        val sent = sentByWrite { rate(testSession, WRITE_COURSE_ID, stars(4.5)) }
        assertEquals(ContentType.Application.Json, sent.body.contentType)
    }

    @Test
    fun `rate sends no query parameters`() = runTest {
        val sent = sentByWrite { rate(testSession, WRITE_COURSE_ID, stars(4.5)) }
        assertEquals(emptySet(), sent.url.parameters.names())
    }

    // Un «/» dentro del id se manda como %2F: no añade segmentos a la ruta pedida.
    @Test
    fun `a slash in the id is encoded in rate`() = runTest {
        val sent = sentByWrite { rate(testSession, "a/b", stars(4.5)) }
        assertEquals("/api/courses/a%2Fb/ratings/me", sent.url.encodedPath)
    }
}
