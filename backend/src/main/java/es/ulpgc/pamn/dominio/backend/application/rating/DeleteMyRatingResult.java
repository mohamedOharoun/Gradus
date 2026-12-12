package es.ulpgc.pamn.dominio.backend.application.rating;

/** Desenlaces de borrar la nota propia: 204 y 404. */
public sealed interface DeleteMyRatingResult permits RatingOutcome.Deleted, RatingOutcome.CourseNotFound {
}
