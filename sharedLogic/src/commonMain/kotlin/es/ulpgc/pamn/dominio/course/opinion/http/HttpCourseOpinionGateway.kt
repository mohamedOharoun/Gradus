package es.ulpgc.pamn.dominio.course.opinion.http

import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.account.http.callServer
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.MyOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.MyRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.OpinionPage
import es.ulpgc.pamn.dominio.course.opinion.OpinionSort
import es.ulpgc.pamn.dominio.course.opinion.OpinionsOutcome
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments

// Adaptador HTTP + JSON del puerto CourseOpinionGateway: habla con GET /api/courses/{id}/opinions,
// /ratings/me y /opinions/me (backend/docs/api-cursos.md). Lee el cuerpo como texto y lo traduce con
// CourseOpinionDtoMappers. Un 400 también es ServerFailure: la app solo manda parámetros válidos.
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

    // GET con el token de la sesión: lo comparten las dos lecturas propias.
    private suspend fun getOwn(session: Session, courseId: String, vararg tail: String): HttpResponse =
        client.get(baseUrl) {
            url { appendCoursePath(courseId, *tail) }
            bearerAuth(session.token)
        }

    // /api/courses/{id}/…; encodeSlash: un «/» dentro del id se manda como %2F, así que no puede cambiar la ruta pedida.
    private fun URLBuilder.appendCoursePath(courseId: String, vararg tail: String) {
        appendPathSegments(listOf("api", "courses", courseId) + tail, encodeSlash = true)
    }
}
