package es.ulpgc.pamn.dominio.course.opinion

// Resultado de quitar la valoración de la hoja «Valora el curso» (RemoveCourseReview).
sealed interface ReviewRemoval {
    // La nota y, si la había, la opinión están borradas.
    data object Removed : ReviewRemoval

    // La opinión está borrada pero la nota no. Solo si hubo dos llamadas: la hoja avisa y conserva el borrador
    // sin opinión (ReviewDraft.withDeletedOpinion).
    data class PartiallyRemoved(val failure: ReviewFailure) : ReviewRemoval

    // No se ha borrado nada: falló la primera llamada (y no se hizo la segunda).
    data class Failed(val failure: ReviewFailure) : ReviewRemoval
}
