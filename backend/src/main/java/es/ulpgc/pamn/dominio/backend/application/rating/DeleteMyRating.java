package es.ulpgc.pamn.dominio.backend.application.rating;

import es.ulpgc.pamn.dominio.backend.application.course.CourseRepository;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: borrar la nota propia (la opinión se queda, es otro recurso). Es idempotente: si el curso
 * existe, el resultado es el mismo hubiera nota o no. No exige inscripción ni mira al autor.
 */
public final class DeleteMyRating {

    private final CourseRepository courses;
    private final RatingRepository ratings;

    public DeleteMyRating(CourseRepository courses, RatingRepository ratings) {
        this.courses = Objects.requireNonNull(courses, "courses");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
    }

    public DeleteMyRatingResult delete(UUID requesterId, UUID courseId) {
        Objects.requireNonNull(requesterId, "requesterId");
        Objects.requireNonNull(courseId, "courseId");
        if (courses.findAuthorId(courseId).isEmpty()) {
            return new RatingOutcome.CourseNotFound(courseId);
        }
        ratings.delete(courseId, requesterId);
        return new RatingOutcome.Deleted();
    }
}
