package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.account.ApiErrorCode
import es.ulpgc.pamn.dominio.account.http.ErrorResponseDto
import es.ulpgc.pamn.dominio.account.http.toServerFieldErrors
import es.ulpgc.pamn.dominio.course.http.courseJson
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinion
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinions
import es.ulpgc.pamn.dominio.course.opinion.MyOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.MyRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.OpinionPage
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.OpinionTextParse
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import es.ulpgc.pamn.dominio.course.opinion.OwnOpinion
import es.ulpgc.pamn.dominio.course.opinion.RatingSummary
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import kotlin.time.Instant

// Mappers puros entre el JSON de valoraciones y opiniones y el modelo de la app. Cada `decodeX` devuelve
// directamente el desenlace (Found o ServerFailure), porque `Found(null)` («no hay nada») y «respuesta
// ilegible» tienen que poder distinguirse. Reutilizan `courseJson` (ignoreUnknownKeys = true).
//
// Por qué solo se atrapa IllegalArgumentException (y no Exception ni Throwable): SerializationException
// (JSON roto, campo que falta, tipo equivocado) y el fallo de Instant.parse la heredan, igual que los
// `require` de RatingSummary y OpinionPage. Atrapar algo más ancho se tragaría también la cancelación
// de corrutinas (CancellationException).

// ── GET /opinions ──

// Estricto con la envoltura (rating, page, size, total): si falla, ServerFailure. Tolerante con cada
// elemento de `items`: el que no se entiende se descarta y la página sigue. `total` es el del servidor
// aunque se descarten elementos, así que una página puede traer menos de `size` y hasMore no cambia.
internal fun decodeOpinions(body: String): OpinionsOutcome = try {
    val dto = courseJson.decodeFromString<OpinionsResponseDto>(body)
    OpinionsOutcome.Found(
        CourseOpinions(
            summary = dto.rating.toRatingSummary(),
            page = OpinionPage(
                items = dto.items.mapNotNull(::decodeOpinionItem),
                page = dto.page,
                size = dto.size,
                total = dto.total,
            ),
        ),
    )
} catch (_: IllegalArgumentException) {
    OpinionsOutcome.ServerFailure
}

// Las claves que no son un número se ignoran; RatingSummary.of descarta las que no están entre 1 y 5.
// Un count o una barra negativos lanzan IllegalArgumentException (respuesta imposible).
private fun RatingSummaryDto.toRatingSummary(): RatingSummary = RatingSummary.of(
    average = average,
    count = count,
    distribution = distribution.mapNotNull { (key, votes) -> key.toIntOrNull()?.let { it to votes } }.toMap(),
)

// null = elemento descartado: no se entiende (campo que falta o de otro tipo), su nota no es una
// StarRating, su texto no pasa OpinionText.parse (el servidor acepta textos solo de NBSP) o una
// fecha no se lee.
private fun decodeOpinionItem(element: JsonElement): CourseOpinion? = try {
    courseJson.decodeFromJsonElement<OpinionItemDto>(element).toCourseOpinion()
} catch (_: IllegalArgumentException) {
    null
}

private fun OpinionItemDto.toCourseOpinion(): CourseOpinion? {
    // Sin nota (null) es válido; una nota que no es de la escala descarta el elemento.
    val rating = if (stars == null) null else StarRating.of(stars) ?: return null
    val text = (OpinionText.parse(comment) as? OpinionTextParse.Valid)?.text ?: return null
    return CourseOpinion(
        authorId = author.id,
        authorName = author.name,
        stars = rating,
        text = text,
        createdAt = Instant.parse(createdAt),
        updatedAt = Instant.parse(updatedAt),
    )
}

// ── GET /ratings/me ──

internal fun decodeMyRating(body: String): MyRatingOutcome = try {
    val stars = courseJson.decodeFromString<MyRatingResponseDto>(body).stars
    when {
        stars == null -> MyRatingOutcome.Found(null)
        else -> StarRating.of(stars)?.let { MyRatingOutcome.Found(it) } ?: MyRatingOutcome.ServerFailure
    }
} catch (_: IllegalArgumentException) {
    MyRatingOutcome.ServerFailure
}

// ── GET /opinions/me ──

// Orden de las comprobaciones: primero la forma (texto y fechas van juntos) y después el texto.
// Los tres a null = sin opinión; solo una parte presente = respuesta ilegible; con los tres presentes
// se leen las fechas (ilegibles = respuesta ilegible) y, si el texto no pasa OpinionText.parse
// (por ejemplo solo NBSP), se trata como «sin opinión».
internal fun decodeMyOpinion(body: String): MyOpinionOutcome = try {
    val dto = courseJson.decodeFromString<OwnOpinionResponseDto>(body)
    val comment = dto.comment
    val createdAt = dto.createdAt
    val updatedAt = dto.updatedAt
    when {
        comment == null && createdAt == null && updatedAt == null -> MyOpinionOutcome.Found(null)
        comment == null || createdAt == null || updatedAt == null -> MyOpinionOutcome.ServerFailure
        else -> {
            val created = Instant.parse(createdAt)
            val updated = Instant.parse(updatedAt)
            val text = (OpinionText.parse(comment) as? OpinionTextParse.Valid)?.text
            MyOpinionOutcome.Found(text?.let { OwnOpinion(it, created, updated) })
        }
    }
} catch (_: IllegalArgumentException) {
    MyOpinionOutcome.ServerFailure
}

// ── 403 de PUT /ratings/me y PUT /opinions/me ──

// ¿El cuerpo de un 403 trae el código NOT_ENROLLED (en cualquier campo)? Un cuerpo vacío o ilegible es `false`: ese
// 403 es el del autor. SerializationException hereda de IllegalArgumentException; un fallo de lectura (IOException)
// no se atrapa aquí: se lee antes, en el adaptador, y llega a callServer como Unreachable.
internal fun isNotEnrolled(body: String): Boolean = try {
    courseJson.decodeFromString<ErrorResponseDto>(body).toServerFieldErrors()
        .any { it.apiCode == ApiErrorCode.NOT_ENROLLED }
} catch (_: IllegalArgumentException) {
    false
}
