package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.account.http.json
import es.ulpgc.pamn.dominio.course.opinion.MyOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.MyRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.course.progress.http.testSession
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

// Qué desenlace sale de cada respuesta del servidor (200, 400, 401, 404, 5xx, sin red, cuerpo ilegible).
// La petición está en HttpCourseOpinionGatewayRequestTest y la lectura del JSON, en los *DecoderTest.
class HttpCourseOpinionGatewayOutcomeTest {

    private val courseId = "6f1c0c9e-0000-4000-8000-000000000001"

    // ── opinions ──

    private suspend fun opinionsAnswering(status: HttpStatusCode, body: String = "{}") =
        opinionGatewayAnswering { json(status, body) }.opinions(courseId)

    @Test
    fun `opinions with a 200 is found`() = runTest {
        val found = assertIs<OpinionsOutcome.Found>(opinionsAnswering(HttpStatusCode.OK, opinionsJson(total = "12")))
        assertEquals(12, found.opinions.page.total)
        assertEquals(1, found.opinions.page.items.size)
    }

    @Test
    fun `opinions with a 404 is not found`() = runTest {
        assertEquals(OpinionsOutcome.NotFound, opinionsAnswering(HttpStatusCode.NotFound))
    }

    @Test
    fun `opinions with a 400 is a server failure`() = runTest {
        assertEquals(OpinionsOutcome.ServerFailure, opinionsAnswering(HttpStatusCode.BadRequest))
    }

    // Es una ruta pública: un 401 no es «sesión caducada», es algo inesperado.
    @Test
    fun `opinions with a 401 is a server failure`() = runTest {
        assertEquals(OpinionsOutcome.ServerFailure, opinionsAnswering(HttpStatusCode.Unauthorized))
    }

    @Test
    fun `opinions with a 500 is a server failure`() = runTest {
        assertEquals(OpinionsOutcome.ServerFailure, opinionsAnswering(HttpStatusCode.InternalServerError))
    }

    @Test
    fun `opinions with an unreadable 200 body is a server failure`() = runTest {
        assertEquals(OpinionsOutcome.ServerFailure, opinionsAnswering(HttpStatusCode.OK, "esto no es JSON"))
    }

    @Test
    fun `opinions with an impossible wrapper is a server failure`() = runTest {
        val body = opinionsJson(rating = ratingJson(count = "-1"))
        assertEquals(OpinionsOutcome.ServerFailure, opinionsAnswering(HttpStatusCode.OK, body))
    }

    @Test
    fun `opinions with no connection is unreachable`() = runTest {
        val outcome = opinionGatewayAnswering { throw IOException("sin red") }.opinions(courseId)
        assertEquals(OpinionsOutcome.Unreachable, outcome)
    }

    // ── myRating ──

    private suspend fun myRatingAnswering(status: HttpStatusCode, body: String = "{}") =
        opinionGatewayAnswering { json(status, body) }.myRating(testSession, courseId)

    @Test
    fun `myRating with a 200 is found with the stars`() = runTest {
        val outcome = myRatingAnswering(HttpStatusCode.OK, myRatingJson(stars = "4.5"))
        assertEquals(MyRatingOutcome.Found(StarRating.of(4.5)), outcome)
    }

    @Test
    fun `myRating with a 200 and no stars is found without a rating`() = runTest {
        val outcome = myRatingAnswering(HttpStatusCode.OK, myRatingJson(stars = "null"))
        assertEquals(MyRatingOutcome.Found(null), outcome)
    }

    @Test
    fun `myRating with a 404 is not found`() = runTest {
        assertEquals(MyRatingOutcome.NotFound, myRatingAnswering(HttpStatusCode.NotFound))
    }

    @Test
    fun `myRating with a 401 is a session expired`() = runTest {
        assertEquals(MyRatingOutcome.SessionExpired, myRatingAnswering(HttpStatusCode.Unauthorized))
    }

    @Test
    fun `myRating with a 400 is a server failure`() = runTest {
        assertEquals(MyRatingOutcome.ServerFailure, myRatingAnswering(HttpStatusCode.BadRequest))
    }

    @Test
    fun `myRating with a 500 is a server failure`() = runTest {
        assertEquals(MyRatingOutcome.ServerFailure, myRatingAnswering(HttpStatusCode.InternalServerError))
    }

    @Test
    fun `myRating with an unreadable 200 body is a server failure`() = runTest {
        assertEquals(MyRatingOutcome.ServerFailure, myRatingAnswering(HttpStatusCode.OK, "esto no es JSON"))
    }

    @Test
    fun `myRating with no connection is unreachable`() = runTest {
        val outcome = opinionGatewayAnswering { throw IOException("sin red") }.myRating(testSession, courseId)
        assertEquals(MyRatingOutcome.Unreachable, outcome)
    }

    // ── myOpinion ──

    private suspend fun myOpinionAnswering(status: HttpStatusCode, body: String = "{}") =
        opinionGatewayAnswering { json(status, body) }.myOpinion(testSession, courseId)

    @Test
    fun `myOpinion with a 200 is found with the opinion`() = runTest {
        val found = assertIs<MyOpinionOutcome.Found>(myOpinionAnswering(HttpStatusCode.OK, ownOpinionJson()))
        assertEquals("Por fin entiendo Dijkstra", found.opinion?.text?.value)
    }

    @Test
    fun `myOpinion with a 200 and the three fields at null is found without an opinion`() = runTest {
        assertEquals(MyOpinionOutcome.Found(null), myOpinionAnswering(HttpStatusCode.OK, NO_OPINION_JSON))
    }

    @Test
    fun `myOpinion with a 404 is not found`() = runTest {
        assertEquals(MyOpinionOutcome.NotFound, myOpinionAnswering(HttpStatusCode.NotFound))
    }

    @Test
    fun `myOpinion with a 401 is a session expired`() = runTest {
        assertEquals(MyOpinionOutcome.SessionExpired, myOpinionAnswering(HttpStatusCode.Unauthorized))
    }

    @Test
    fun `myOpinion with a 400 is a server failure`() = runTest {
        assertEquals(MyOpinionOutcome.ServerFailure, myOpinionAnswering(HttpStatusCode.BadRequest))
    }

    @Test
    fun `myOpinion with a 500 is a server failure`() = runTest {
        assertEquals(MyOpinionOutcome.ServerFailure, myOpinionAnswering(HttpStatusCode.InternalServerError))
    }

    @Test
    fun `myOpinion with an unreadable 200 body is a server failure`() = runTest {
        assertEquals(MyOpinionOutcome.ServerFailure, myOpinionAnswering(HttpStatusCode.OK, "esto no es JSON"))
    }

    @Test
    fun `myOpinion with no connection is unreachable`() = runTest {
        val outcome = opinionGatewayAnswering { throw IOException("sin red") }.myOpinion(testSession, courseId)
        assertEquals(MyOpinionOutcome.Unreachable, outcome)
    }
}
