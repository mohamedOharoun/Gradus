package es.ulpgc.pamn.dominio.backend.application.rating;

/** Desenlaces de valorar un curso: 200, 400, 403 (curso propio o sin inscripción) y 404. */
public sealed interface RateCourseResult permits RatingOutcome.Rated, RatingOutcome.Rejected,
        RatingOutcome.OwnCourse, RatingOutcome.NotEnrolled, RatingOutcome.CourseNotFound {
}
