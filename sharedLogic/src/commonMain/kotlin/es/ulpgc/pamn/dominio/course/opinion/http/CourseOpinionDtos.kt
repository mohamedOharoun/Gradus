package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.course.http.AuthorDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

// DTO: el JSON de «Valoraciones» y «Opiniones» (backend/docs/api-cursos.md), campo a campo. No son el
// modelo de la app: si el JSON cambia, cambian estas clases y su mapper (CourseOpinionDtoMappers.kt).
// Los campos que el servidor escribe como null (average, stars, comment, fechas) no tienen valor por
// defecto: si faltan, la respuesta no es la del contrato.

// GET /opinions: el objeto `rating`. Las claves de `distribution` llegan como texto ("1" a "5").
@Serializable
internal data class RatingSummaryDto(
    val average: Double?,
    val count: Int,
    val distribution: Map<String, Int>,
)

// GET /opinions. `items` se guarda sin leer (JsonElement) para que un elemento roto no tumbe la página:
// cada uno se lee por separado como OpinionItemDto.
@Serializable
internal data class OpinionsResponseDto(
    val rating: RatingSummaryDto,
    val items: List<JsonElement>,
    val page: Int,
    val size: Int,
    val total: Int,
)

// Un elemento de `items`. Las fechas llegan como texto ISO-8601.
@Serializable
internal data class OpinionItemDto(
    val author: AuthorDto,
    val stars: Double?,
    val comment: String,
    val createdAt: String,
    val updatedAt: String,
)

// GET /ratings/me.
@Serializable
internal data class MyRatingResponseDto(val stars: Double?)

// GET /opinions/me: los tres campos a null = sin opinión.
@Serializable
internal data class OwnOpinionResponseDto(
    val comment: String?,
    val createdAt: String?,
    val updatedAt: String?,
)

// Lo que se envía en las escrituras. Un solo campo cada uno y sin valores por defecto: el servidor
// responde 400 MALFORMED_BODY a un campo desconocido, así que no puede salir nada de más.

// PUT /ratings/me.
@Serializable
internal data class RateRequestDto(val stars: Double)

// PUT /opinions/me.
@Serializable
internal data class SaveOpinionRequestDto(val comment: String)
