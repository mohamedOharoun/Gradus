package es.ulpgc.pamn.dominio.course

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

// «La valoración de este curso ha cambiado»: lo que sabe la ficha y necesita Buscar.
data class CourseRatingChange(val courseId: String, val rating: CourseRating)

// Patrón Observer: la ficha publica y Buscar escucha, sin que se conozcan entre sí. Una sola instancia
// compartida (AppContainer).
//
// Son eventos y no estado: sin replay. Si nadie escucha, se pierden. Así un valor viejo no tapa una
// página más reciente del servidor. `publish` no suspende: se puede llamar desde cualquier sitio.
class CourseRatingUpdates {
    private val changes = MutableSharedFlow<CourseRatingChange>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val updates: SharedFlow<CourseRatingChange> = changes.asSharedFlow()

    fun publish(courseId: String, rating: CourseRating) {
        changes.tryEmit(CourseRatingChange(courseId, rating))
    }
}
