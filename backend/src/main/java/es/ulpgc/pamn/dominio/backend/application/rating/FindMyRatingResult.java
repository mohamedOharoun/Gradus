package es.ulpgc.pamn.dominio.backend.application.rating;

/** Desenlaces de consultar la nota propia: 200 (con o sin nota) y 404. */
public sealed interface FindMyRatingResult permits RatingOutcome.Found, RatingOutcome.CourseNotFound {
}
