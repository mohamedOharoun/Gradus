package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.account.http.json
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.OpinionTextParse
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import kotlin.test.assertIs

// Ayudas comunes a los tests de las escrituras (rate, saveOpinion, deleteOpinion) de HttpCourseOpinionGateway.

internal const val WRITE_COURSE_ID = "6f1c0c9e-0000-4000-8000-000000000001"

internal fun stars(value: Double): StarRating = checkNotNull(StarRating.of(value)) { "nota no válida: $value" }

internal fun opinionText(raw: String): OpinionText =
    assertIs<OpinionTextParse.Valid>(OpinionText.parse(raw)).text

// Hace la llamada de escritura y devuelve la petición que llegó al servidor. El servidor falso responde 200.
internal suspend fun sentByWrite(call: suspend CourseOpinionGateway.() -> Any): HttpRequestData {
    var sent: HttpRequestData? = null
    opinionGatewayAnswering { sent = it; json(HttpStatusCode.OK, "{}") }.call()
    return checkNotNull(sent) { "no ha salido ninguna petición" }
}

// El cuerpo tal como salió, en UTF-8.
internal suspend fun HttpRequestData.bodyText(): String = body.toByteArray().decodeToString()

// Un 400 como lo escribe el servidor: {"errors": [{"field", "code", "message"}]}.
internal fun errorsJson(field: String, code: String): String =
    """{"errors": [{"field": "$field", "code": "$code", "message": "…"}]}"""
