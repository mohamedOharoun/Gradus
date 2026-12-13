package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.account.Session

// Caso de uso «Eliminar valoración» de la hoja «Valora el curso» (paso 15).
//
// Orden fijo: primero la opinión (solo si `hasOpinion`) y después la nota. Así un fallo a medias deja «nota
// sin opinión», un estado válido (ReviewCard.Mine); al revés quedaría una opinión sin nota.
// - Si falla deleteOpinion, no se llama a deleteRating: Failed.
// - Si deleteOpinion sale bien y deleteRating falla: PartiallyRemoved (solo cuando hubo las dos llamadas).
// - Sin opinión, un fallo de deleteRating es Failed: no se ha borrado nada.
// Sin try/catch: el puerto no lanza, y así la cancelación de la corrutina se propaga.
class RemoveCourseReview(private val gateway: CourseOpinionGateway) {

    suspend operator fun invoke(session: Session, courseId: String, hasOpinion: Boolean): ReviewRemoval {
        if (hasOpinion) {
            gateway.deleteOpinion(session, courseId).failure()?.let { return ReviewRemoval.Failed(it) }
        }
        val ratingFailure = gateway.deleteRating(session, courseId).failure() ?: return ReviewRemoval.Removed
        return if (hasOpinion) {
            ReviewRemoval.PartiallyRemoved(ratingFailure)
        } else {
            ReviewRemoval.Failed(ratingFailure)
        }
    }
}
