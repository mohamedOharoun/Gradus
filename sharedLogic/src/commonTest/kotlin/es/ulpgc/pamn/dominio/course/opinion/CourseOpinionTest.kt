package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Instant

class CourseOpinionTest {

    private val createdAt = Instant.parse("2026-12-01T10:00:00Z")
    private val updatedAt = Instant.parse("2026-12-05T18:30:00Z")

    private fun text(raw: String): OpinionText = assertIs<OpinionTextParse.Valid>(OpinionText.parse(raw)).text

    @Test
    fun buildsAnOpinionWithoutStars() {
        val opinion = CourseOpinion(
            authorId = "6f1c0c9e-0000-4000-8000-000000000001",
            authorName = "Ana Ruiz",
            stars = null,
            text = text("Muy buen curso"),
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
        assertNull(opinion.stars)
        assertEquals("Muy buen curso", opinion.text.value)
    }

    @Test
    fun buildsAnOpinionWithStars() {
        val opinion = CourseOpinion(
            authorId = "6f1c0c9e-0000-4000-8000-000000000002",
            authorName = "Luis Pérez",
            stars = StarRating.of(4.5),
            text = text("Me ha gustado"),
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
        assertEquals(StarRating.of(4.5), opinion.stars)
        assertEquals(updatedAt, opinion.updatedAt)
    }
}
