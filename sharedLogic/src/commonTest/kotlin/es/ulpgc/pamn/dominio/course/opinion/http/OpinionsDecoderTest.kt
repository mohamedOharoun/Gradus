package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.course.opinion.CourseOpinion
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinions
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

// Conversor del listado (GET /opinions): del texto JSON a CourseOpinions, sin red.
// El resumen y la página son estrictos (si fallan, ServerFailure); cada elemento es tolerante.
class OpinionsDecoderTest {

    private fun decoded(body: String): CourseOpinions =
        assertIs<OpinionsOutcome.Found>(decodeOpinions(body)).opinions

    private fun keptItems(body: String): List<CourseOpinion> = decoded(body).page.items

    private fun assertFailure(body: String) = assertEquals(OpinionsOutcome.ServerFailure, decodeOpinions(body))

    // ── Lo que llega bien ──

    @Test
    fun `a full page is read with its summary and its items`() {
        val opinions = decoded(opinionsJson(total = "12"))

        assertEquals(4.5, opinions.summary.average)
        assertEquals(18, opinions.summary.count)
        assertEquals(mapOf(1 to 0, 2 to 1, 3 to 1, 4 to 4, 5 to 12), opinions.summary.distribution)
        assertEquals(0, opinions.page.page)
        assertEquals(20, opinions.page.size)
        assertEquals(12, opinions.page.total)

        val opinion = opinions.page.items.single()
        assertEquals("a1", opinion.authorId)
        assertEquals("Laura M.", opinion.authorName)
        assertEquals(StarRating.fromWhole(5), opinion.stars)
        assertEquals("Por fin entiendo Dijkstra", opinion.text.value)
        assertEquals(Instant.parse("2026-11-28T10:00:00Z"), opinion.createdAt)
        assertEquals(Instant.parse("2026-11-29T09:30:00Z"), opinion.updatedAt)
    }

    @Test
    fun `a null average is kept as null`() {
        val body = opinionsJson(rating = ratingJson(average = "null", count = "0"), items = "[]", total = "0")
        assertNull(decoded(body).summary.average)
    }

    @Test
    fun `a null stars gives an opinion without stars`() {
        assertNull(keptItems(opinionsJson(items = itemsOf(itemJson(stars = "null")))).single().stars)
    }

    @Test
    fun `a half star is kept`() {
        val stars = keptItems(opinionsJson(items = itemsOf(itemJson(stars = "4.5")))).single().stars
        assertEquals(StarRating.of(4.5), stars)
    }

    @Test
    fun `dates with fractions of a second are read`() {
        val body = opinionsJson(items = itemsOf(itemJson(createdAt = "\"2026-11-28T10:00:00.123456Z\"")))
        assertEquals(Instant.parse("2026-11-28T10:00:00.123456Z"), keptItems(body).single().createdAt)
    }

    @Test
    fun `an empty page is read`() {
        val body = opinionsJson(items = "[]", page = "3", total = "12")
        assertTrue(decoded(body).page.items.isEmpty())
        assertEquals(12, decoded(body).page.total)
    }

    @Test
    fun `missing distribution keys count as zero`() {
        val body = opinionsJson(rating = ratingJson(distribution = """{"5": 3}"""))
        assertEquals(mapOf(1 to 0, 2 to 0, 3 to 0, 4 to 0, 5 to 3), decoded(body).summary.distribution)
    }

    @Test
    fun `distribution keys outside 1 to 5 are ignored`() {
        val body = opinionsJson(rating = ratingJson(distribution = """{"0": 9, "1": 2, "6": 9, "x": 9}"""))
        assertEquals(mapOf(1 to 2, 2 to 0, 3 to 0, 4 to 0, 5 to 0), decoded(body).summary.distribution)
    }

    // ── Un elemento malo se descarta, la página sigue ──

    @Test
    fun `an item whose comment is only non breaking spaces is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(comment = "\"\\u00a0\\u00a0\""), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item whose comment is too long is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(comment = "\"${"a".repeat(501)}\""), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item whose comment has a null character is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(comment = "\"hola\\u0000\""), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item with stars out of scale is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(stars = "5.5"), itemJson(stars = "4.3"), itemJson(stars = "0"), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item with an unreadable created date is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(createdAt = "\"ayer\""), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item with an unreadable updated date is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(updatedAt = "\"2026-13-45\""), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item without author is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(author = null), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    // Campo ausente (no escrito), distinto de `null`: el servidor siempre escribe `stars`, aunque sea null,
    // y los DTO no tienen valor por defecto. Si alguien lo añadiera, estos tests lo avisarían.
    @Test
    fun `an item without the stars field is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(stars = null), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item without comment is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(comment = null), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item with a null comment is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(comment = "null"), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item without a created date is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(createdAt = null), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item without an updated date is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(updatedAt = null), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item with an author of the wrong type is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(author = "\"Laura M.\""), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item with stars of the wrong type is dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(stars = "\"abc\""), itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `an item that is not an object is dropped`() {
        val body = opinionsJson(items = itemsOf("42", "null", itemJson()))
        assertEquals(1, keptItems(body).size)
    }

    @Test
    fun `the good items keep their order when others are dropped`() {
        val body = opinionsJson(
            items = itemsOf(
                itemJson(author = """{"id": "first", "name": "A"}"""),
                itemJson(stars = "9"),
                itemJson(author = """{"id": "third", "name": "C"}"""),
            ),
        )
        assertEquals(listOf("first", "third"), keptItems(body).map { it.authorId })
    }

    @Test
    fun `a page where every item is dropped still comes`() {
        val body = opinionsJson(items = itemsOf(itemJson(stars = "9")), total = "1")
        assertTrue(keptItems(body).isEmpty())
    }

    // ── total se conserva ──

    @Test
    fun `the total is kept when items are dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(stars = "9"), itemJson()), total = "45")
        assertEquals(45, decoded(body).page.total)
    }

    @Test
    fun `hasMore is calculated with the server total and not with the items kept`() {
        // 1 elemento bueno en la página 0 de 20, pero el servidor dice que hay 45 en total.
        val body = opinionsJson(items = itemsOf(itemJson(stars = "9"), itemJson()), page = "0", total = "45")
        assertTrue(decoded(body).page.hasMore)
    }

    @Test
    fun `hasMore is false on the last page even when items were dropped`() {
        val body = opinionsJson(items = itemsOf(itemJson(stars = "9")), page = "2", total = "45")
        assertFalse(decoded(body).page.hasMore)
    }

    // ── Campos desconocidos ──

    // Si el servidor añade campos nuevos (en la envoltura, el resumen, el autor o un elemento), la app no se rompe.
    @Test
    fun `unknown fields are ignored`() {
        val body = """
            {"rating": {"average": 4.5, "count": 1, "distribution": {"5": 1}, "median": 5},
             "items": [{"author": {"id": "a1", "name": "Laura M.", "avatar": "x"}, "stars": 5.0,
                        "comment": "hola", "createdAt": "2026-11-28T10:00:00Z",
                        "updatedAt": "2026-11-28T10:00:00Z", "likes": 3}],
             "page": 0, "size": 20, "total": 1, "next": "x"}
        """.trimIndent()

        val opinions = decoded(body)
        assertEquals(4.5, opinions.summary.average)
        assertEquals("hola", opinions.page.items.single().text.value)
    }

    // ── Envoltura imposible: ServerFailure ──

    @Test
    fun `a negative count is a server failure`() {
        assertFailure(opinionsJson(rating = ratingJson(count = "-1")))
    }

    @Test
    fun `a negative distribution bar is a server failure`() {
        assertFailure(opinionsJson(rating = ratingJson(distribution = """{"1": -2, "5": 3}""")))
    }

    @Test
    fun `a size of zero is a server failure`() {
        assertFailure(opinionsJson(size = "0"))
    }

    @Test
    fun `a size of 101 is a server failure`() {
        assertFailure(opinionsJson(size = "101"))
    }

    @Test
    fun `a negative page is a server failure`() {
        assertFailure(opinionsJson(page = "-1"))
    }

    @Test
    fun `a negative total is a server failure`() {
        assertFailure(opinionsJson(total = "-1"))
    }

    @Test
    fun `a missing rating is a server failure`() {
        assertFailure(opinionsJson(rating = null))
    }

    @Test
    fun `missing items are a server failure`() {
        assertFailure(opinionsJson(items = null))
    }

    // Igual que con los elementos: un campo ausente no es lo mismo que `null`.
    @Test
    fun `a rating without the average field is a server failure`() {
        assertFailure(opinionsJson(rating = ratingJson(average = null)))
    }

    @Test
    fun `a rating without the count field is a server failure`() {
        assertFailure(opinionsJson(rating = ratingJson(count = null)))
    }

    @Test
    fun `a rating without the distribution field is a server failure`() {
        assertFailure(opinionsJson(rating = ratingJson(distribution = null)))
    }

    @Test
    fun `a missing page is a server failure`() {
        assertFailure(opinionsJson(page = null))
    }

    @Test
    fun `a missing size is a server failure`() {
        assertFailure(opinionsJson(size = null))
    }

    @Test
    fun `a missing total is a server failure`() {
        assertFailure(opinionsJson(total = null))
    }

    @Test
    fun `items that are not a list are a server failure`() {
        assertFailure(opinionsJson(items = """{"a": 1}"""))
    }

    @Test
    fun `a count of the wrong type is a server failure`() {
        assertFailure(opinionsJson(rating = ratingJson(count = "\"muchas\"")))
    }

    @Test
    fun `text that is not JSON is a server failure`() {
        assertFailure("esto no es JSON")
    }

    @Test
    fun `an empty body is a server failure`() {
        assertFailure("")
    }

    @Test
    fun `a JSON array instead of an object is a server failure`() {
        assertFailure("[]")
    }
}
