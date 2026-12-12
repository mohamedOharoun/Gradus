package es.ulpgc.pamn.dominio.course.opinion.http

// Generadores de JSON para los tests de opiniones. Cada campo es el texto JSON ya escrito (con sus
// comillas si es una cadena) para poder meter valores rotos; `null` en Kotlin significa «no escribir
// el campo» y el texto "null" es el JSON null (el servidor escribe los null, no los omite).

internal const val AUTHOR_JSON = """{"id": "a1", "name": "Laura M."}"""
internal const val COMMENT_JSON = "\"Por fin entiendo Dijkstra\""
internal const val CREATED_AT_JSON = "\"2026-11-28T10:00:00Z\""
internal const val UPDATED_AT_JSON = "\"2026-11-29T09:30:00Z\""
internal const val DISTRIBUTION_JSON = """{"1": 0, "2": 1, "3": 1, "4": 4, "5": 12}"""

// Un curso sin opinión propia: así responde GET /opinions/me (api-cursos.md).
internal const val NO_OPINION_JSON = """{"comment": null, "createdAt": null, "updatedAt": null}"""

private fun objectOf(vararg fields: Pair<String, String?>): String =
    fields.filter { it.second != null }.joinToString(prefix = "{", postfix = "}") { (name, value) -> "\"$name\": $value" }

internal fun itemsOf(vararg items: String): String = items.joinToString(prefix = "[", postfix = "]", separator = ",")

// Un elemento de `items` del listado.
internal fun itemJson(
    author: String? = AUTHOR_JSON,
    stars: String? = "5.0",
    comment: String? = COMMENT_JSON,
    createdAt: String? = CREATED_AT_JSON,
    updatedAt: String? = UPDATED_AT_JSON,
): String = objectOf(
    "author" to author,
    "stars" to stars,
    "comment" to comment,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
)

// El objeto `rating` del listado.
internal fun ratingJson(
    average: String? = "4.5",
    count: String? = "18",
    distribution: String? = DISTRIBUTION_JSON,
): String = objectOf("average" to average, "count" to count, "distribution" to distribution)

// La respuesta completa de GET /opinions.
internal fun opinionsJson(
    rating: String? = ratingJson(),
    items: String? = itemsOf(itemJson()),
    page: String? = "0",
    size: String? = "20",
    total: String? = "1",
): String = objectOf("rating" to rating, "items" to items, "page" to page, "size" to size, "total" to total)

// GET /ratings/me.
internal fun myRatingJson(stars: String? = "4.5"): String = objectOf("stars" to stars)

// GET /opinions/me con opinión.
internal fun ownOpinionJson(
    comment: String? = COMMENT_JSON,
    createdAt: String? = CREATED_AT_JSON,
    updatedAt: String? = UPDATED_AT_JSON,
): String = objectOf("comment" to comment, "createdAt" to createdAt, "updatedAt" to updatedAt)
