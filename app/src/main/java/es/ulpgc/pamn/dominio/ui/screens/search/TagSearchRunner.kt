package es.ulpgc.pamn.dominio.ui.screens.search

import es.ulpgc.pamn.dominio.course.search.FilterSheetState
import es.ulpgc.pamn.dominio.course.tag.CourseTagGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration

// La parte «viva» del campo «#» de la hoja de filtros: espera a que se deje de teclear, pide las
// sugerencias al servidor y cancela la petición que sobra. FilterSheetState decide QUÉ pasa con cada
// respuesta; esto decide CUÁNDO pedir. No conoce el ViewModel: solo sabe leer la hoja y cambiarla
// (colaborador con dos funciones, como un Mediator mínimo), así se mantiene pequeño y SearchViewModel
// no crece. Con la hoja cerrada (`sheet() == null`) no pide ni cambia nada.
//
// Dos trabajos, como `typing` y `request` en SearchViewModel: la espera y la petición. Teclear cancela
// solo la espera: la petición en camino sigue y su respuesta se ve mientras se escribe. Una petición
// nueva sí cancela la anterior.
class TagSearchRunner(
    private val gateway: CourseTagGateway,
    private val scope: CoroutineScope,
    private val pause: Duration,
    private val sheet: () -> FilterSheetState?,
    private val edit: ((FilterSheetState) -> FilterSheetState) -> Unit,
) {
    private var waiting: Job? = null
    private var request: Job? = null

    // Hay texto nuevo: espera la pausa y, si sigue habiendo algo que pedir, pide.
    fun schedule() {
        waiting?.cancel()
        waiting = scope.launch {
            delay(pause)
            if (sheet()?.tagSearchNeeded != true) return@launch
            edit { it.startTagSearch() }
            sheet()?.pendingTagFragment?.let(::launchRequest)
        }
    }

    // «Reintentar»: al momento, sin espera. Solo pide si de verdad había un fallo que reintentar (la hoja
    // cambió): en mitad de una carga, un segundo toque no debe cancelar la petición que ya va en camino.
    fun retry() {
        val before = sheet() ?: return
        edit { it.retryTagSearch() }
        val after = sheet()
        if (after != before) after?.pendingTagFragment?.let(::launchRequest)
    }

    fun stop() {
        waiting?.cancel()
        request?.cancel()
    }

    private fun launchRequest(fragment: String) {
        request?.cancel()
        request = scope.launch {
            val outcome = try {
                gateway.suggestTags(fragment)
            } catch (cancelled: CancellationException) {
                // Una petición cancelada a medias no va a terminar: su fragmento vuelve a «nada pedido».
                // Si la nueva ya está cargando, `cancelTagSearch` no la toca (es de otro fragmento).
                edit { it.cancelTagSearch(fragment) }
                throw cancelled
            }
            edit { it.receiveTags(fragment, outcome) }
        }
    }
}
