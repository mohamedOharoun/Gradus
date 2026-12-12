package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class NewOpinionsTest {

    private val moment = Instant.parse("2026-12-12T12:00:00Z")

    private fun opinionBy(authorId: String, text: String = "Muy buen curso") = CourseOpinion(
        authorId = authorId,
        authorName = "Autor $authorId",
        stars = StarRating.fromWhole(4),
        text = (OpinionText.parse(text) as OpinionTextParse.Valid).text,
        createdAt = moment,
        updatedAt = moment,
    )

    private fun authors(opinions: List<CourseOpinion>) = opinions.map { it.authorId }

    @Test
    fun opinionsOfNewAuthorsAreAllReturnedInOrder() {
        val shown = listOf(opinionBy("a"), opinionBy("b"))
        val incoming = listOf(opinionBy("c"), opinionBy("d"))

        assertEquals(incoming, newOpinions(shown, incoming))
    }

    @Test
    fun anAuthorThatIsAlreadyShownIsDropped() {
        val shown = listOf(opinionBy("a"), opinionBy("b"))
        val incoming = listOf(opinionBy("b"), opinionBy("c"))

        assertEquals(listOf("c"), authors(newOpinions(shown, incoming)))
    }

    @Test
    fun theAuthorIsTheIdentityEvenIfTheTextChanged() {
        val shown = listOf(opinionBy("a", text = "Primera versión"))
        val incoming = listOf(opinionBy("a", text = "Texto editado"))

        assertEquals(emptyList<CourseOpinion>(), newOpinions(shown, incoming))
    }

    @Test
    fun anAuthorRepeatedInsideTheIncomingListKeepsOnlyTheFirst() {
        val incoming = listOf(opinionBy("c", text = "Primera"), opinionBy("c", text = "Segunda"))

        val result = newOpinions(emptyList(), incoming)

        assertEquals(listOf("Primera"), result.map { it.text.value })
    }

    @Test
    fun withNothingShownEverythingIsReturned() {
        val incoming = listOf(opinionBy("a"), opinionBy("b"))

        assertEquals(incoming, newOpinions(emptyList(), incoming))
    }

    @Test
    fun withNothingIncomingNothingIsReturned() {
        assertEquals(emptyList<CourseOpinion>(), newOpinions(listOf(opinionBy("a")), emptyList()))
    }

    @Test
    fun everyIncomingAuthorAlreadyShownGivesNothing() {
        val shown = listOf(opinionBy("a"), opinionBy("b"))

        assertEquals(emptyList<CourseOpinion>(), newOpinions(shown, listOf(opinionBy("b"), opinionBy("a"))))
    }
}
