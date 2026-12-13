package es.ulpgc.pamn.dominio.course.tag.http

import es.ulpgc.pamn.dominio.account.http.callServer
import es.ulpgc.pamn.dominio.course.tag.CourseTagGateway
import es.ulpgc.pamn.dominio.course.tag.TagSuggestionsOutcome
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.appendPathSegments

// Adaptador HTTP + JSON del puerto CourseTagGateway: habla con GET /api/courses/tags
// (backend/docs/api-cursos.md). No quita la «#» ni normaliza el texto: eso lo decide la lógica de
// la app. Ktor codifica los caracteres especiales de «q»; el servidor los recibe tal cual.
internal class HttpCourseTagGateway(
    private val client: HttpClient,
    private val baseUrl: String,
) : CourseTagGateway {

    override suspend fun suggestTags(query: String): TagSuggestionsOutcome =
        callServer(unreachable = TagSuggestionsOutcome.Unreachable, failure = TagSuggestionsOutcome.ServerFailure) {
            val response = client.get(baseUrl) {
                url {
                    appendPathSegments("api", "courses", "tags")
                    // Sin texto no se manda «q»: el servidor devuelve las más frecuentes.
                    // Sin tamaño de página: el servidor fija el límite.
                    query.trim().takeIf { it.isNotEmpty() }?.let { parameters.append("q", it) }
                }
            }
            if (response.status != HttpStatusCode.OK) {
                TagSuggestionsOutcome.ServerFailure
            } else {
                decodeTagList(response.bodyAsText())?.let(TagSuggestionsOutcome::Found)
                    ?: TagSuggestionsOutcome.ServerFailure
            }
        }
}
