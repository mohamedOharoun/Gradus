package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.account.http.json
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.progress.http.TEST_TOKEN
import es.ulpgc.pamn.dominio.course.progress.http.testSession
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// La petición que sale hacia el servidor (método, ruta, parámetros, cabeceras), sin red. Lo que se hace
// con la respuesta está en HttpCourseOpinionGatewayOutcomeTest.
class HttpCourseOpinionGatewayRequestTest {

    private val courseId = "6f1c0c9e-0000-4000-8000-000000000001"

    // Hace la llamada y devuelve la petición que llegó al servidor. El cuerpo de la respuesta da igual.
    private suspend fun sentBy(call: suspend CourseOpinionGateway.() -> Any): HttpRequestData {
        var sent: HttpRequestData? = null
        opinionGatewayAnswering { sent = it; json(HttpStatusCode.OK, "{}") }.call()
        return checkNotNull(sent) { "no ha salido ninguna petición" }
    }

    // ── opinions: pública ──

    @Test
    fun `opinions is a GET to the opinions of the course`() = runTest {
        val sent = sentBy { opinions(courseId) }

        assertEquals(HttpMethod.Get, sent.method)
        assertEquals("/api/courses/$courseId/opinions", sent.url.encodedPath)
    }

    @Test
    fun `opinions asks for the most recent first page of 20 by default`() = runTest {
        val sent = sentBy { opinions(courseId) }

        assertEquals("recent", sent.url.parameters["sort"])
        assertEquals("0", sent.url.parameters["page"])
        assertEquals("20", sent.url.parameters["size"])
    }

    @Test
    fun `opinions sends the order and the page that were asked for`() = runTest {
        val sent = sentBy { opinions(courseId, sort = OpinionSort.HIGHEST, page = 3) }

        assertEquals("highest", sent.url.parameters["sort"])
        assertEquals("3", sent.url.parameters["page"])
        assertEquals("20", sent.url.parameters["size"])
    }

    @Test
    fun `opinions sends lowest as the lowest order`() = runTest {
        assertEquals("lowest", sentBy { opinions(courseId, sort = OpinionSort.LOWEST) }.url.parameters["sort"])
    }

    @Test
    fun `opinions sends only sort page and size`() = runTest {
        val sent = sentBy { opinions(courseId) }
        assertEquals(setOf("sort", "page", "size"), sent.url.parameters.names())
    }

    @Test
    fun `opinions does not send the Authorization header`() = runTest {
        assertNull(sentBy { opinions(courseId) }.headers[HttpHeaders.Authorization])
    }

    // ── myRating y myOpinion: con sesión ──

    @Test
    fun `myRating is a GET to the own rating of the course`() = runTest {
        val sent = sentBy { myRating(testSession, courseId) }

        assertEquals(HttpMethod.Get, sent.method)
        assertEquals("/api/courses/$courseId/ratings/me", sent.url.encodedPath)
    }

    @Test
    fun `myOpinion is a GET to the own opinion of the course`() = runTest {
        val sent = sentBy { myOpinion(testSession, courseId) }

        assertEquals(HttpMethod.Get, sent.method)
        assertEquals("/api/courses/$courseId/opinions/me", sent.url.encodedPath)
    }

    @Test
    fun `myRating sends the session token as a bearer`() = runTest {
        val sent = sentBy { myRating(testSession, courseId) }
        assertEquals("Bearer $TEST_TOKEN", sent.headers[HttpHeaders.Authorization])
    }

    @Test
    fun `myOpinion sends the session token as a bearer`() = runTest {
        val sent = sentBy { myOpinion(testSession, courseId) }
        assertEquals("Bearer $TEST_TOKEN", sent.headers[HttpHeaders.Authorization])
    }

    @Test
    fun `myRating and myOpinion send no query parameters`() = runTest {
        assertTrue(sentBy { myRating(testSession, courseId) }.url.parameters.isEmpty())
        assertTrue(sentBy { myOpinion(testSession, courseId) }.url.parameters.isEmpty())
    }

    // ── El id no puede cambiar la ruta ──

    // Un «/» dentro del id se manda como %2F: no añade segmentos a la ruta pedida.
    @Test
    fun `a slash in the id is encoded in opinions`() = runTest {
        val sent = sentBy { opinions("a/b") }
        assertEquals("/api/courses/a%2Fb/opinions", sent.url.encodedPath)
    }

    @Test
    fun `a slash in the id is encoded in myRating`() = runTest {
        val sent = sentBy { myRating(testSession, "a/b") }
        assertEquals("/api/courses/a%2Fb/ratings/me", sent.url.encodedPath)
    }

    @Test
    fun `a slash in the id is encoded in myOpinion`() = runTest {
        val sent = sentBy { myOpinion(testSession, "a/b") }
        assertEquals("/api/courses/a%2Fb/opinions/me", sent.url.encodedPath)
    }
}
