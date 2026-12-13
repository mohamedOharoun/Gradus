package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.course.progress.http.TEST_TOKEN
import es.ulpgc.pamn.dominio.course.progress.http.testSession
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

// La petición de saveOpinion (PUT /api/courses/{id}/opinions/me): método, ruta, cabeceras y cuerpo JSON exacto.
// Lo que se hace con la respuesta está en HttpCourseOpinionGatewaySaveOutcomeTest.
class HttpCourseOpinionGatewaySaveRequestTest {

    private val text = opinionText("Por fin entiendo Dijkstra.")

    @Test
    fun `saveOpinion is a PUT to the own opinion of the course`() = runTest {
        val sent = sentByWrite { saveOpinion(testSession, WRITE_COURSE_ID, text) }

        assertEquals(HttpMethod.Put, sent.method)
        assertEquals("/api/courses/$WRITE_COURSE_ID/opinions/me", sent.url.encodedPath)
    }

    @Test
    fun `saveOpinion sends the session token as a bearer`() = runTest {
        val sent = sentByWrite { saveOpinion(testSession, WRITE_COURSE_ID, text) }
        assertEquals("Bearer $TEST_TOKEN", sent.headers[HttpHeaders.Authorization])
    }

    @Test
    fun `saveOpinion sends the comment and nothing else`() = runTest {
        val sent = sentByWrite { saveOpinion(testSession, WRITE_COURSE_ID, text) }
        assertEquals("""{"comment":"Por fin entiendo Dijkstra."}""", sent.bodyText())
    }

    // El emoji viaja entero y el salto de línea de dentro se escapa en el JSON (el de los extremos ya se recortó).
    @Test
    fun `saveOpinion sends an emoji and an inner line break`() = runTest {
        val sent = sentByWrite { saveOpinion(testSession, WRITE_COURSE_ID, opinionText("  Genial 😀\nmuy claro \n")) }
        assertEquals("{\"comment\":\"Genial 😀\\nmuy claro\"}", sent.bodyText())
    }

    @Test
    fun `saveOpinion declares the body as application json`() = runTest {
        val sent = sentByWrite { saveOpinion(testSession, WRITE_COURSE_ID, text) }
        assertEquals(ContentType.Application.Json, sent.body.contentType)
    }

    @Test
    fun `saveOpinion sends no query parameters`() = runTest {
        val sent = sentByWrite { saveOpinion(testSession, WRITE_COURSE_ID, text) }
        assertEquals(emptySet(), sent.url.parameters.names())
    }

    @Test
    fun `a slash in the id is encoded in saveOpinion`() = runTest {
        val sent = sentByWrite { saveOpinion(testSession, "a/b", text) }
        assertEquals("/api/courses/a%2Fb/opinions/me", sent.url.encodedPath)
    }
}
