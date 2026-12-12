package es.ulpgc.pamn.dominio.course.opinion

// Quién puede valorar u opinar (D1): con sesión, inscrito y no autor del curso.
// La app solo necesita `canReview` para decidir si enseña la tarjeta «¿Qué te está pareciendo el curso?»;
// el motivo (el resto de constantes) sirve para otros estados y para los tests.
enum class ReviewEligibility(val canReview: Boolean) {
    NO_SESSION(false),
    OWN_COURSE(false),
    NOT_ENROLLED(false),
    CAN_REVIEW(true);

    companion object {
        // Prioridad: NO_SESSION → OWN_COURSE (aunque esté inscrito) → NOT_ENROLLED → CAN_REVIEW.
        // `authorId` es null si el curso no trae `publication`: autor desconocido = no es el autor.
        fun of(sessionUserId: String?, enrolled: Boolean, authorId: String?): ReviewEligibility = when {
            sessionUserId == null -> NO_SESSION
            sessionUserId == authorId -> OWN_COURSE
            !enrolled -> NOT_ENROLLED
            else -> CAN_REVIEW
        }
    }
}
