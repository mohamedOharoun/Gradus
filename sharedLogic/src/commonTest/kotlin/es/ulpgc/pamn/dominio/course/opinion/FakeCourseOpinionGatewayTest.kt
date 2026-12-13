package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.course.progress.http.testSession
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

// El gateway falso: respuestas por defecto, respuestas configuradas por lambda y registro de lo que le piden.
class FakeCourseOpinionGatewayTest {

    // ── Respuestas por defecto: un curso sin valoraciones ni opiniones ──

    @Test
    fun `by default opinions has no ratings and an empty first page`() = runTest {
        val found = assertIs<OpinionsOutcome.Found>(FakeCourseOpinionGateway().opinions("c1"))

        assertEquals(RatingSummary.EMPTY, found.opinions.summary)
        assertTrue(found.opinions.page.items.isEmpty())
        assertEquals(0, found.opinions.page.page)
        assertEquals(OpinionPage.DEFAULT_SIZE, found.opinions.page.size)
        assertEquals(0, found.opinions.page.total)
    }

    @Test
    fun `by default the empty page is the page that was asked for`() = runTest {
        val found = assertIs<OpinionsOutcome.Found>(FakeCourseOpinionGateway().opinions("c1", page = 4))
        assertEquals(4, found.opinions.page.page)
    }

    // El puerto no lanza excepciones. El servidor real respondería 400 a una página negativa, que el adaptador
    // traduce a ServerFailure: la falsa hace lo mismo en vez de lanzar el require de OpinionPage.
    @Test
    fun `by default a negative page is a server failure and does not throw`() = runTest {
        assertEquals(OpinionsOutcome.ServerFailure, FakeCourseOpinionGateway().opinions("c1", page = -1))
    }

    @Test
    fun `by default the user has not rated`() = runTest {
        assertEquals(MyRatingOutcome.Found(null), FakeCourseOpinionGateway().myRating(testSession, "c1"))
    }

    @Test
    fun `by default the user has no opinion`() = runTest {
        assertEquals(MyOpinionOutcome.Found(null), FakeCourseOpinionGateway().myOpinion(testSession, "c1"))
    }

    // ── Respuestas configuradas ──

    @Test
    fun `opinions answers with the configured lambda and gets the arguments`() = runTest {
        var received: Triple<String, OpinionSort, Int>? = null
        val fake = FakeCourseOpinionGateway(opinionsAnswer = { id, sort, page ->
            received = Triple(id, sort, page)
            OpinionsOutcome.NotFound
        })

        assertEquals(OpinionsOutcome.NotFound, fake.opinions("c1", OpinionSort.LOWEST, page = 2))
        assertEquals(Triple("c1", OpinionSort.LOWEST, 2), received)
    }

    @Test
    fun `myRating answers with the configured lambda and gets the course id`() = runTest {
        val rating = StarRating.fromWhole(4)
        val fake = FakeCourseOpinionGateway(myRatingAnswer = { id ->
            if (id == "c1") MyRatingOutcome.Found(rating) else MyRatingOutcome.NotFound
        })

        assertEquals(MyRatingOutcome.Found(rating), fake.myRating(testSession, "c1"))
        assertEquals(MyRatingOutcome.NotFound, fake.myRating(testSession, "c2"))
    }

    @Test
    fun `myOpinion answers with the configured lambda and gets the course id`() = runTest {
        val fake = FakeCourseOpinionGateway(myOpinionAnswer = { MyOpinionOutcome.SessionExpired })
        assertEquals(MyOpinionOutcome.SessionExpired, fake.myOpinion(testSession, "c1"))
    }

    @Test
    fun `a configured answer for one read does not change the others`() = runTest {
        val fake = FakeCourseOpinionGateway(myRatingAnswer = { MyRatingOutcome.Unreachable })

        assertEquals(MyRatingOutcome.Unreachable, fake.myRating(testSession, "c1"))
        assertEquals(MyOpinionOutcome.Found(null), fake.myOpinion(testSession, "c1"))
    }

    // ── Registro de peticiones ──

    @Test
    fun `it starts without requests`() {
        val fake = FakeCourseOpinionGateway()

        assertTrue(fake.opinionRequests.isEmpty())
        assertTrue(fake.myRatingRequests.isEmpty())
        assertTrue(fake.myOpinionRequests.isEmpty())
    }

    @Test
    fun `it records the opinions requests in order`() = runTest {
        val fake = FakeCourseOpinionGateway()
        fake.opinions("c1")
        fake.opinions("c1", OpinionSort.HIGHEST, page = 1)

        assertEquals(
            listOf(OpinionsRequest("c1", OpinionSort.RECENT, 0), OpinionsRequest("c1", OpinionSort.HIGHEST, 1)),
            fake.opinionRequests,
        )
    }

    @Test
    fun `it records the course ids of myRating and myOpinion in order and apart`() = runTest {
        val fake = FakeCourseOpinionGateway()
        fake.myRating(testSession, "c1")
        fake.myOpinion(testSession, "c2")
        fake.myRating(testSession, "c3")

        assertEquals(listOf("c1", "c3"), fake.myRatingRequests)
        assertEquals(listOf("c2"), fake.myOpinionRequests)
        assertTrue(fake.opinionRequests.isEmpty())
    }

    @Test
    fun `it records a request even when the answer is a failure`() = runTest {
        val fake = FakeCourseOpinionGateway(opinionsAnswer = { _, _, _ -> OpinionsOutcome.Unreachable })
        fake.opinions("c1")
        assertEquals(1, fake.opinionRequests.size)
    }
}
