package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.account.ServerFieldError
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.account.http.ErrorResponseDto
import es.ulpgc.pamn.dominio.account.http.callServer
import es.ulpgc.pamn.dominio.account.http.toServerFieldErrors
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.DeleteOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.DeleteRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.MyOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.MyRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.OpinionPage
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import es.ulpgc.pamn.dominio.course.opinion.RateOutcome
import es.ulpgc.pamn.dominio.course.opinion.SaveOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import io.ktor.http.isSuccess

// Adaptador HTTP + JSON del puerto CourseOpinionGateway: habla con GET /api/courses/{id}/opinions,
// /ratings/me y /opinions/me (backend/docs/api-cursos.md). Las lecturas leen el cuerpo como texto y lo
// traducen con CourseOpinionDtoMappers; un 400 en ellas es ServerFailure: la app solo manda parámetros válidos.
// Las escrituras (PUT y DELETE) no leen el cuerpo del éxito: cualquier 2xx es «guardado». Solo se lee el de un
// 400 (los errores por campo).
internal class HttpCourseOpinionGateway(
    private val client: HttpClient,
    private val baseUrl: String,
) : CourseOpinionGateway {

    override suspend fun opinions(courseId: String, sort: OpinionSort, page: Int): OpinionsOutcome =
        callServer(unreachable = OpinionsOutcome.Unreachable, failure = OpinionsOutcome.ServerFailure) {
            val response = client.get(baseUrl) {
                url {
                    appendCoursePath(courseId, "opinions")
                    parameters.append("sort", sort.apiName)
                    parameters.append("page", page.toString())
                    parameters.append("size", OpinionPage.DEFAULT_SIZE.toString())
                }
            }
            when (response.status) {
                HttpStatusCode.OK -> decodeOpinions(response.bodyAsText())
                HttpStatusCode.NotFound -> OpinionsOutcome.NotFound
                else -> OpinionsOutcome.ServerFailure
            }
        }

    override suspend fun myRating(session: Session, courseId: String): MyRatingOutcome =
        callServer(unreachable = MyRatingOutcome.Unreachable, failure = MyRatingOutcome.ServerFailure) {
            val response = getOwn(session, courseId, "ratings", "me")
            when (response.status) {
                HttpStatusCode.OK -> decodeMyRating(response.bodyAsText())
                HttpStatusCode.NotFound -> MyRatingOutcome.NotFound
                HttpStatusCode.Unauthorized -> MyRatingOutcome.SessionExpired
                else -> MyRatingOutcome.ServerFailure
            }
        }

    override suspend fun myOpinion(session: Session, courseId: String): MyOpinionOutcome =
        callServer(unreachable = MyOpinionOutcome.Unreachable, failure = MyOpinionOutcome.ServerFailure) {
            val response = getOwn(session, courseId, "opinions", "me")
            when (response.status) {
                HttpStatusCode.OK -> decodeMyOpinion(response.bodyAsText())
                HttpStatusCode.NotFound -> MyOpinionOutcome.NotFound
                HttpStatusCode.Unauthorized -> MyOpinionOutcome.SessionExpired
                else -> MyOpinionOutcome.ServerFailure
            }
        }

    override suspend fun rate(session: Session, courseId: String, stars: StarRating): RateOutcome =
        callServer(unreachable = RateOutcome.Unreachable, failure = RateOutcome.ServerFailure) {
            val response = putOwn(session, courseId, "ratings", RateRequestDto(stars.value))
            when {
                response.status.isSuccess() -> RateOutcome.Rated
                response.status == HttpStatusCode.BadRequest -> RateOutcome.Rejected(response.fieldErrors())
                response.status == HttpStatusCode.Forbidden ->
                    if (response.isNotEnrolled()) RateOutcome.NotEnrolled else RateOutcome.OwnCourse
                response.status == HttpStatusCode.NotFound -> RateOutcome.NotFound
                response.status == HttpStatusCode.Unauthorized -> RateOutcome.SessionExpired
                else -> RateOutcome.ServerFailure
            }
        }

    override suspend fun saveOpinion(session: Session, courseId: String, text: OpinionText): SaveOpinionOutcome =
        callServer(unreachable = SaveOpinionOutcome.Unreachable, failure = SaveOpinionOutcome.ServerFailure) {
            val response = putOwn(session, courseId, "opinions", SaveOpinionRequestDto(text.value))
            when {
                response.status.isSuccess() -> SaveOpinionOutcome.Saved
                response.status == HttpStatusCode.BadRequest -> SaveOpinionOutcome.Rejected(response.fieldErrors())
                response.status == HttpStatusCode.Forbidden ->
                    if (response.isNotEnrolled()) SaveOpinionOutcome.NotEnrolled else SaveOpinionOutcome.OwnCourse
                response.status == HttpStatusCode.NotFound -> SaveOpinionOutcome.NotFound
                response.status == HttpStatusCode.Unauthorized -> SaveOpinionOutcome.SessionExpired
                else -> SaveOpinionOutcome.ServerFailure
            }
        }

    // Sin cuerpo y sin Content-Type. Aquí un 400 o un 403 no tienen desenlace propio: son ServerFailure.
    override suspend fun deleteOpinion(session: Session, courseId: String): DeleteOpinionOutcome =
        callServer(unreachable = DeleteOpinionOutcome.Unreachable, failure = DeleteOpinionOutcome.ServerFailure) {
            val response = client.delete(baseUrl) { ownResource(session, courseId, "opinions", "me") }
            when {
                response.status.isSuccess() -> DeleteOpinionOutcome.Deleted
                response.status == HttpStatusCode.NotFound -> DeleteOpinionOutcome.NotFound
                response.status == HttpStatusCode.Unauthorized -> DeleteOpinionOutcome.SessionExpired
                else -> DeleteOpinionOutcome.ServerFailure
            }
        }

    // Igual que deleteOpinion, sobre ratings/me: sin cuerpo y sin Content-Type; 400 y 403 son ServerFailure.
    override suspend fun deleteRating(session: Session, courseId: String): DeleteRatingOutcome =
        callServer(unreachable = DeleteRatingOutcome.Unreachable, failure = DeleteRatingOutcome.ServerFailure) {
            val response = client.delete(baseUrl) { ownResource(session, courseId, "ratings", "me") }
            when {
                response.status.isSuccess() -> DeleteRatingOutcome.Deleted
                response.status == HttpStatusCode.NotFound -> DeleteRatingOutcome.NotFound
                response.status == HttpStatusCode.Unauthorized -> DeleteRatingOutcome.SessionExpired
                else -> DeleteRatingOutcome.ServerFailure
            }
        }

    // GET con el token de la sesión: lo comparten las dos lecturas propias.
    private suspend fun getOwn(session: Session, courseId: String, vararg tail: String): HttpResponse =
        client.get(baseUrl) { ownResource(session, courseId, *tail) }

    // PUT con el token de la sesión y un cuerpo JSON: lo comparten rate y saveOpinion.
    private suspend fun putOwn(session: Session, courseId: String, resource: String, body: Any): HttpResponse =
        client.put(baseUrl) {
            ownResource(session, courseId, resource, "me")
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    // Lo que tienen en común las cuatro peticiones propias: la ruta del curso y el token de la sesión.
    private fun HttpRequestBuilder.ownResource(session: Session, courseId: String, vararg tail: String) {
        url { appendCoursePath(courseId, *tail) }
        bearerAuth(session.token)
    }

    // Los errores por campo de un 400. Si el cuerpo no se entiende lanza, y callServer lo deja en ServerFailure.
    private suspend fun HttpResponse.fieldErrors(): List<ServerFieldError> =
        body<ErrorResponseDto>().toServerFieldErrors()

    // El 403 es NOT_ENROLLED solo si el cuerpo lo dice; cualquier otro 403 (o un cuerpo ilegible) es el del autor.
    // Un fallo al leer el cuerpo (corte de red) no se atrapa: sube a callServer y da Unreachable.
    private suspend fun HttpResponse.isNotEnrolled(): Boolean = isNotEnrolled(bodyAsText())

    // /api/courses/{id}/…; encodeSlash: un «/» dentro del id se manda como %2F, así que no puede cambiar la ruta pedida.
    private fun URLBuilder.appendCoursePath(courseId: String, vararg tail: String) {
        appendPathSegments(listOf("api", "courses", courseId) + tail, encodeSlash = true)
    }
}
