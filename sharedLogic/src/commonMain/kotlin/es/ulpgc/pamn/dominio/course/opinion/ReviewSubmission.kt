package es.ulpgc.pamn.dominio.course.opinion

// Resultado de publicar la hoja «Valora el curso» (SubmitCourseReview).
sealed interface ReviewSubmission {
    // Todo lo que traía el plan está guardado.
    data object Published : ReviewSubmission

    // La nota está guardada pero la opinión no (D3). Solo si el plan traía las dos: la hoja avisa y conserva
    // el texto para reintentar (ReviewDraft.withSavedRating).
    data class PartiallyPublished(val failure: ReviewFailure) : ReviewSubmission

    // No se ha guardado nada.
    data class Failed(val failure: ReviewFailure) : ReviewSubmission
}

// Por qué ha fallado una llamada de la publicación, tal como lo necesita la hoja.
enum class ReviewFailure {
    // 400 con stars/INVALID_RATING en PUT ratings/me.
    RATING_REJECTED,

    // 400 con comment/INVALID_OPINION en PUT opinions/me: se marca el campo de texto.
    OPINION_REJECTED,

    // 403 (cualquiera salvo NOT_ENROLLED): el autor no puede valorar ni opinar sobre su curso.
    OWN_COURSE,

    // 403 NOT_ENROLLED: la inscripción aún no ha llegado al servidor; se puede reintentar en un momento.
    NOT_ENROLLED,

    COURSE_NOT_FOUND,

    // 401: la sesión ya no vale.
    SESSION_EXPIRED,

    // Sin conexión: se puede reintentar.
    UNREACHABLE,

    // Cualquier otra respuesta, también un 400 que la app no reconoce (fallo de la app, no del usuario).
    SERVER_FAILURE,
}
