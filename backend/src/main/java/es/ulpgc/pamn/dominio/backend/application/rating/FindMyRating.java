package es.ulpgc.pamn.dominio.backend.application.rating;

import es.ulpgc.pamn.dominio.backend.application.course.CourseRepository;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: consultar la nota que el usuario dio a un curso. Solo un curso que no existe es un error:
 * «no has valorado» (también el autor sobre su curso) es una respuesta correcta y vacía.
 */
public final class FindMyRating {

    private final CourseRepository courses;
    private final RatingRepository ratings;

    public FindMyRating(CourseRepository courses, RatingRepository ratings) {
        this.courses = Objects.requireNonNull(courses, "courses");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
    }

    public FindMyRatingResult find(UUID requesterId, UUID courseId) {
        if (courses.findAuthorId(courseId).isEmpty()) {
            return new RatingOutcome.CourseNotFound(courseId);
        }
        return new RatingOutcome.Found(ratings.find(courseId, requesterId));
    }
}
