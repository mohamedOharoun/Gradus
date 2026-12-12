package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.account.Session

// Caso de uso «Publicar» de la hoja «Valora el curso» (D3): ejecuta el ReviewPlan que decidió ReviewDraft.
//
// Orden fijo: primero la nota (si el plan la trae) y después la opinión (guardar o borrar, si la trae).
// - Si la primera llamada falla, no se hace la segunda: Failed.
// - Si la nota se guarda y la opinión falla: PartiallyPublished (solo cuando el plan traía las dos).
// - Un plan vacío (sin nota y con Keep) da Published sin ninguna llamada. ReviewDraft.plan() nunca lo
//   produce, pero el caso de uso lo acepta.
// Sin try/catch: el puerto no lanza, y así la cancelación de la corrutina se propaga.
class SubmitCourseReview(private val gateway: CourseOpinionGateway) {

    suspend operator fun invoke(session: Session, courseId: String, plan: ReviewPlan): ReviewSubmission {
        plan.rate?.let { stars ->
            gateway.rate(session, courseId, stars).failure()?.let { return ReviewSubmission.Failed(it) }
        }
        val opinionFailure = when (val action = plan.opinion) {
            OpinionAction.Keep -> null
            is OpinionAction.Save -> gateway.saveOpinion(session, courseId, action.text).failure()
            OpinionAction.Delete -> gateway.deleteOpinion(session, courseId).failure()
        } ?: return ReviewSubmission.Published
        return if (plan.rate != null) {
            ReviewSubmission.PartiallyPublished(opinionFailure)
        } else {
            ReviewSubmission.Failed(opinionFailure)
        }
    }
}
