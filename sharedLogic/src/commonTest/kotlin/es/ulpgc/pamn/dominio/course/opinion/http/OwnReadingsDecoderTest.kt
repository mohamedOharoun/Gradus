package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.course.opinion.MyOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.MyRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.OwnOpinion
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.time.Instant

// Conversores de la nota propia (GET /ratings/me) y de la opinión propia (GET /opinions/me), sin red.
class OwnReadingsDecoderTest {

    private fun rating(body: String): StarRating? = assertIs<MyRatingOutcome.Found>(decodeMyRating(body)).stars

    private fun opinion(body: String): OwnOpinion? = assertIs<MyOpinionOutcome.Found>(decodeMyOpinion(body)).opinion

    // ── ratings/me ──

    @Test
    fun `a rating of null means the user has not rated`() {
        assertEquals(null, rating(myRatingJson(stars = "null")))
    }

    @Test
    fun `a valid whole rating is read`() {
        assertEquals(StarRating.fromWhole(4), rating(myRatingJson(stars = "4.0")))
    }

    // D2: otro cliente puede haber guardado una media estrella y es válida.
    @Test
    fun `a half star rating is read`() {
        assertEquals(StarRating.of(3.5), rating(myRatingJson(stars = "3.5")))
    }

    @Test
    fun `a rating out of scale is a server failure`() {
        listOf("0", "5.5", "4.3", "-1").forEach { stars ->
            assertEquals(MyRatingOutcome.ServerFailure, decodeMyRating(myRatingJson(stars = stars)), "stars = $stars")
        }
    }

    @Test
    fun `a rating of the wrong type is a server failure`() {
        assertEquals(MyRatingOutcome.ServerFailure, decodeMyRating(myRatingJson(stars = "\"abc\"")))
    }

    @Test
    fun `unknown fields in a rating body are ignored`() {
        assertEquals(StarRating.of(4.5), rating("""{"stars": 4.5, "updatedAt": "2026-11-28T10:00:00Z"}"""))
    }

    @Test
    fun `a rating body without the stars field is a server failure`() {
        assertEquals(MyRatingOutcome.ServerFailure, decodeMyRating("{}"))
    }

    @Test
    fun `a rating body that is not JSON is a server failure`() {
        assertEquals(MyRatingOutcome.ServerFailure, decodeMyRating("esto no es JSON"))
    }

    @Test
    fun `an empty rating body is a server failure`() {
        assertEquals(MyRatingOutcome.ServerFailure, decodeMyRating(""))
    }

    // ── opinions/me ──

    @Test
    fun `an opinion with its text and dates is read`() {
        val own = assertNotNull(opinion(ownOpinionJson()))
        assertEquals("Por fin entiendo Dijkstra", own.text.value)
        assertEquals(Instant.parse("2026-11-28T10:00:00Z"), own.createdAt)
        assertEquals(Instant.parse("2026-11-29T09:30:00Z"), own.updatedAt)
    }

    @Test
    fun `unknown fields in an opinion body are ignored`() {
        val body = """{"comment": "hola", "createdAt": "2026-11-28T10:00:00Z", "updatedAt": "2026-11-28T10:00:00Z", "stars": 5.0}"""
        assertEquals("hola", assertNotNull(opinion(body)).text.value)
    }

    @Test
    fun `the comment of an own opinion is trimmed`() {
        val own = assertNotNull(opinion(ownOpinionJson(comment = "\"  hola \\n\"")))
        assertEquals("hola", own.text.value)
    }

    @Test
    fun `the three fields at null mean no opinion`() {
        assertEquals(null, opinion(NO_OPINION_JSON))
    }

    // El servidor acepta un texto de solo NBSP y la app no: se trata como «sin opinión».
    @Test
    fun `a comment of only non breaking spaces with dates means no opinion`() {
        assertEquals(null, opinion(ownOpinionJson(comment = "\"\\u00a0\\u00a0\"")))
    }

    @Test
    fun `a comment that is too long with dates means no opinion`() {
        assertEquals(null, opinion(ownOpinionJson(comment = "\"${"a".repeat(501)}\"")))
    }

    // Documenta el orden: primero se mira la forma (texto y fechas van juntos) y después el texto.
    @Test
    fun `a comment of only non breaking spaces without dates is a server failure`() {
        val body = ownOpinionJson(comment = "\"\\u00a0\\u00a0\"", createdAt = "null", updatedAt = "null")
        assertEquals(MyOpinionOutcome.ServerFailure, decodeMyOpinion(body))
    }

    @Test
    fun `a comment of only non breaking spaces with an unreadable date is a server failure`() {
        val body = ownOpinionJson(comment = "\"\\u00a0\\u00a0\"", createdAt = "\"ayer\"")
        assertEquals(MyOpinionOutcome.ServerFailure, decodeMyOpinion(body))
    }

    @Test
    fun `a comment without dates is a server failure`() {
        val body = ownOpinionJson(createdAt = "null", updatedAt = "null")
        assertEquals(MyOpinionOutcome.ServerFailure, decodeMyOpinion(body))
    }

    @Test
    fun `dates without a comment are a server failure`() {
        assertEquals(MyOpinionOutcome.ServerFailure, decodeMyOpinion(ownOpinionJson(comment = "null")))
    }

    @Test
    fun `a comment with only one date is a server failure`() {
        assertEquals(MyOpinionOutcome.ServerFailure, decodeMyOpinion(ownOpinionJson(updatedAt = "null")))
        assertEquals(MyOpinionOutcome.ServerFailure, decodeMyOpinion(ownOpinionJson(createdAt = "null")))
    }

    @Test
    fun `an unreadable created date is a server failure`() {
        assertEquals(MyOpinionOutcome.ServerFailure, decodeMyOpinion(ownOpinionJson(createdAt = "\"ayer\"")))
    }

    @Test
    fun `an unreadable updated date is a server failure`() {
        assertEquals(MyOpinionOutcome.ServerFailure, decodeMyOpinion(ownOpinionJson(updatedAt = "\"2026-13-45\"")))
    }

    @Test
    fun `an opinion body with missing fields is a server failure`() {
        assertEquals(MyOpinionOutcome.ServerFailure, decodeMyOpinion("{}"))
    }

    @Test
    fun `an opinion body that is not JSON is a server failure`() {
        assertEquals(MyOpinionOutcome.ServerFailure, decodeMyOpinion("esto no es JSON"))
    }

    @Test
    fun `an empty opinion body is a server failure`() {
        assertEquals(MyOpinionOutcome.ServerFailure, decodeMyOpinion(""))
    }
}
