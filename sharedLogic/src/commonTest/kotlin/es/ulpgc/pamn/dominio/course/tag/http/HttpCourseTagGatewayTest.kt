package es.ulpgc.pamn.dominio.course.tag.http

import es.ulpgc.pamn.dominio.account.http.gradusHttpClient
import es.ulpgc.pamn.dominio.account.http.json
import es.ulpgc.pamn.dominio.course.tag.TagOption
import es.ulpgc.pamn.dominio.course.tag.TagSuggestionsOutcome
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Sugerencias de etiquetas (GET /api/courses/tags) con un servidor falso, sin red.
class HttpCourseTagGatewayTest {

    private fun gatewayAnswering(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) =
        HttpCourseTagGateway(gradusHttpClient(MockEngine(handler)), baseUrl = "http://test")

    // Pide sugerencias y devuelve la petición que llegó al servidor.
    private suspend fun sentBySuggesting(query: String): HttpRequestData {
        var sent: HttpRequestData? = null
        gatewayAnswering { sent = it; json(HttpStatusCode.OK, EMPTY_LIST) }.suggestTags(query)
        return sent!!
    }

    private suspend fun outcomeOf(status: HttpStatusCode, body: String) =
        gatewayAnswering { json(status, body) }.suggestTags("x")

    // ── La petición ──

    @Test
    fun `suggestTags asks GET api courses tags`() = runTest {
        val sent = sentBySuggesting("grafos")

        assertEquals(HttpMethod.Get, sent.method)
        assertEquals("/api/courses/tags", sent.url.encodedPath)
        assertEquals("grafos", sent.url.parameters["q"])
    }

    @Test
    fun `the text is trimmed before sending it`() = runTest {
        assertEquals("grafos", sentBySuggesting("  grafos \n").url.parameters["q"])
    }

    // Sin texto el servidor devuelve las más frecuentes: no se manda «q».
    @Test
    fun `a blank text does not send q`() = runTest {
        assertTrue("q" !in sentBySuggesting("   ").url.parameters.names())
        assertTrue("q" !in sentBySuggesting("").url.parameters.names())
    }

    // El adaptador no quita la «#» ni normaliza (ni mayúsculas ni espacios interiores): eso lo decide la
    // lógica del Paso 9b.
    @Test
    fun `hash percent ampersand and spaces reach the server literally`() = runTest {
        val text = "#A%b&c  d_e"
        assertEquals(text, sentBySuggesting(text).url.parameters["q"])
    }

    // ── La respuesta ──

    @Test
    fun `200 gives Found in the same order with accents`() = runTest {
        val body = """{"tags": [{"name": "árboles", "courseCount": 3}, {"name": "estructuras de datos", "courseCount": 1}]}"""

        assertEquals(
            TagSuggestionsOutcome.Found(listOf(TagOption("árboles", 3), TagOption("estructuras de datos", 1))),
            outcomeOf(HttpStatusCode.OK, body),
        )
    }

    @Test
    fun `an empty list gives an empty Found`() = runTest {
        assertEquals(TagSuggestionsOutcome.Found(emptyList()), outcomeOf(HttpStatusCode.OK, EMPTY_LIST))
    }

    @Test
    fun `unknown fields are ignored`() = runTest {
        val body = """{"tags": [{"name": "a", "courseCount": 2, "extra": true}], "more": 1}"""
        assertEquals(TagSuggestionsOutcome.Found(listOf(TagOption("a", 2))), outcomeOf(HttpStatusCode.OK, body))
    }

    @Test
    fun `a malformed body is a ServerFailure`() = runTest {
        assertEquals(TagSuggestionsOutcome.ServerFailure, outcomeOf(HttpStatusCode.OK, "esto no es json"))
    }

    @Test
    fun `a missing courseCount is a ServerFailure`() = runTest {
        assertEquals(TagSuggestionsOutcome.ServerFailure, outcomeOf(HttpStatusCode.OK, """{"tags": [{"name": "a"}]}"""))
    }

    @Test
    fun `a missing name is a ServerFailure`() = runTest {
        assertEquals(TagSuggestionsOutcome.ServerFailure, outcomeOf(HttpStatusCode.OK, """{"tags": [{"courseCount": 1}]}"""))
    }

    // ── Los fallos ──

    @Test
    fun `500 is a ServerFailure`() = runTest {
        assertEquals(TagSuggestionsOutcome.ServerFailure, outcomeOf(HttpStatusCode.InternalServerError, "{}"))
    }

    @Test
    fun `404 is a ServerFailure`() = runTest {
        assertEquals(TagSuggestionsOutcome.ServerFailure, outcomeOf(HttpStatusCode.NotFound, "{}"))
    }

    @Test
    fun `a network exception is Unreachable`() = runTest {
        assertEquals(
            TagSuggestionsOutcome.Unreachable,
            gatewayAnswering { throw IOException("sin red") }.suggestTags("x"),
        )
    }

    private companion object {
        const val EMPTY_LIST = """{"tags": []}"""
    }
}
