package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.course.progress.http.TEST_TOKEN
import es.ulpgc.pamn.dominio.course.progress.http.testSession
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

// La petición de deleteOpinion (DELETE /api/courses/{id}/opinions/me): sin cuerpo y sin Content-Type.
// Lo que se hace con la respuesta está en HttpCourseOpinionGatewayDeleteOutcomeTest.
class HttpCourseOpinionGatewayDeleteRequestTest {

    @Test
    fun `deleteOpinion is a DELETE to the own opinion of the course`() = runTest {
        val sent = sentByWrite { deleteOpinion(testSession, WRITE_COURSE_ID) }

        assertEquals(HttpMethod.Delete, sent.method)
        assertEquals("/api/courses/$WRITE_COURSE_ID/opinions/me", sent.url.encodedPath)
    }

    @Test
    fun `deleteOpinion sends the session token as a bearer`() = runTest {
        val sent = sentByWrite { deleteOpinion(testSession, WRITE_COURSE_ID) }
        assertEquals("Bearer $TEST_TOKEN", sent.headers[HttpHeaders.Authorization])
    }

    @Test
    fun `deleteOpinion sends no body`() = runTest {
        val sent = sentByWrite { deleteOpinion(testSession, WRITE_COURSE_ID) }

        assertIs<OutgoingContent.NoContent>(sent.body)
        assertEquals("", sent.bodyText())
    }

    @Test
    fun `deleteOpinion sends no Content-Type`() = runTest {
        val sent = sentByWrite { deleteOpinion(testSession, WRITE_COURSE_ID) }

        assertNull(sent.body.contentType)
        assertNull(sent.headers[HttpHeaders.ContentType])
    }

    @Test
    fun `deleteOpinion sends no query parameters`() = runTest {
        val sent = sentByWrite { deleteOpinion(testSession, WRITE_COURSE_ID) }
        assertEquals(emptySet(), sent.url.parameters.names())
    }

    @Test
    fun `a slash in the id is encoded in deleteOpinion`() = runTest {
        val sent = sentByWrite { deleteOpinion(testSession, "a/b") }
        assertEquals("/api/courses/a%2Fb/opinions/me", sent.url.encodedPath)
    }
}
