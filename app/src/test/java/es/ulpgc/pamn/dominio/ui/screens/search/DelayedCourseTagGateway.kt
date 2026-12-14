package es.ulpgc.pamn.dominio.ui.screens.search

import es.ulpgc.pamn.dominio.course.tag.CourseTagGateway
import es.ulpgc.pamn.dominio.course.tag.FakeCourseTagGateway
import es.ulpgc.pamn.dominio.course.tag.TagSuggestionsOutcome
import kotlinx.coroutines.CompletableDeferred
import kotlin.coroutines.cancellation.CancellationException

// Solo para tests. Decorator: cada petición se queda esperando hasta que el test la suelta con
// `release` o `releaseAll`; entonces responde lo que diga el gateway de dentro. Así se puede teclear,
// elegir o cerrar la hoja mientras una petición está en camino. `requests` apunta lo pedido (en orden)
// y `cancelled` lo que se canceló a medias: una petición cancelada nunca responde.
class DelayedCourseTagGateway(
    private val inner: CourseTagGateway = FakeCourseTagGateway(),
) : CourseTagGateway {

    val requests: List<String> get() = asked.toList()
    val cancelled: List<String> get() = cancelledRequests.toList()

    private val asked = mutableListOf<String>()
    private val cancelledRequests = mutableListOf<String>()
    private val gates = mutableListOf<Pair<String, CompletableDeferred<Unit>>>()

    override suspend fun suggestTags(query: String): TagSuggestionsOutcome {
        val gate = CompletableDeferred<Unit>()
        asked += query
        gates += query to gate
        try {
            gate.await()
        } catch (e: CancellationException) {
            cancelledRequests += query
            throw e
        }
        return inner.suggestTags(query)
    }

    // Deja responder a las peticiones de ese texto que estén esperando.
    fun release(query: String) {
        gates.filter { it.first == query }.forEach { it.second.complete(Unit) }
    }

    fun releaseAll() {
        gates.forEach { it.second.complete(Unit) }
    }
}
