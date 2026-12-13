package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.account.ApiErrorCode
import es.ulpgc.pamn.dominio.account.ServerFieldError

// Traduce el desenlace de cada escritura del puerto a ReviewFailure; null significa que la llamada salió bien.
// Cada llamada tiene su propia tabla de Rejected (como ProfileApplyingOutcome): rate solo reconoce
// stars/INVALID_RATING y saveOpinion solo comment/INVALID_OPINION, así la hoja nunca marca el texto por culpa
// de una llamada de nota. Otro campo, otro código o la lista vacía → SERVER_FAILURE.

internal fun RateOutcome.failure(): ReviewFailure? = when (this) {
    RateOutcome.Rated -> null
    is RateOutcome.Rejected -> errors.rejectedBy(rateErrors)
    RateOutcome.OwnCourse -> ReviewFailure.OWN_COURSE
    RateOutcome.NotEnrolled -> ReviewFailure.NOT_ENROLLED
    RateOutcome.NotFound -> ReviewFailure.COURSE_NOT_FOUND
    RateOutcome.SessionExpired -> ReviewFailure.SESSION_EXPIRED
    RateOutcome.Unreachable -> ReviewFailure.UNREACHABLE
    RateOutcome.ServerFailure -> ReviewFailure.SERVER_FAILURE
}

internal fun SaveOpinionOutcome.failure(): ReviewFailure? = when (this) {
    SaveOpinionOutcome.Saved -> null
    is SaveOpinionOutcome.Rejected -> errors.rejectedBy(saveOpinionErrors)
    SaveOpinionOutcome.OwnCourse -> ReviewFailure.OWN_COURSE
    SaveOpinionOutcome.NotEnrolled -> ReviewFailure.NOT_ENROLLED
    SaveOpinionOutcome.NotFound -> ReviewFailure.COURSE_NOT_FOUND
    SaveOpinionOutcome.SessionExpired -> ReviewFailure.SESSION_EXPIRED
    SaveOpinionOutcome.Unreachable -> ReviewFailure.UNREACHABLE
    SaveOpinionOutcome.ServerFailure -> ReviewFailure.SERVER_FAILURE
}

internal fun DeleteOpinionOutcome.failure(): ReviewFailure? = when (this) {
    DeleteOpinionOutcome.Deleted -> null
    DeleteOpinionOutcome.NotFound -> ReviewFailure.COURSE_NOT_FOUND
    DeleteOpinionOutcome.SessionExpired -> ReviewFailure.SESSION_EXPIRED
    DeleteOpinionOutcome.Unreachable -> ReviewFailure.UNREACHABLE
    DeleteOpinionOutcome.ServerFailure -> ReviewFailure.SERVER_FAILURE
}

internal fun DeleteRatingOutcome.failure(): ReviewFailure? = when (this) {
    DeleteRatingOutcome.Deleted -> null
    DeleteRatingOutcome.NotFound -> ReviewFailure.COURSE_NOT_FOUND
    DeleteRatingOutcome.SessionExpired -> ReviewFailure.SESSION_EXPIRED
    DeleteRatingOutcome.Unreachable -> ReviewFailure.UNREACHABLE
    DeleteRatingOutcome.ServerFailure -> ReviewFailure.SERVER_FAILURE
}

// El primer error que la tabla reconoce; si ninguno, es un fallo de la app o del servidor.
private fun List<ServerFieldError>.rejectedBy(table: Map<Pair<String, ApiErrorCode>, ReviewFailure>): ReviewFailure =
    firstNotNullOfOrNull { table[it.field to it.apiCode] } ?: ReviewFailure.SERVER_FAILURE

// Tablas de traducción (campo, código) → fallo.
private val rateErrors: Map<Pair<String, ApiErrorCode>, ReviewFailure> = mapOf(
    ("stars" to ApiErrorCode.INVALID_RATING) to ReviewFailure.RATING_REJECTED,
)

private val saveOpinionErrors: Map<Pair<String, ApiErrorCode>, ReviewFailure> = mapOf(
    ("comment" to ApiErrorCode.INVALID_OPINION) to ReviewFailure.OPINION_REJECTED,
)
