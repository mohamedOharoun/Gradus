package es.ulpgc.pamn.dominio.backend.application.rating;

import es.ulpgc.pamn.dominio.backend.application.course.CourseRepository;
import es.ulpgc.pamn.dominio.backend.application.progress.EnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Caso de uso: valorar un curso o cambiar la nota anterior. Orden de las comprobaciones (decisión N): el
 * curso existe (404), no es del solicitante (403), el solicitante está inscrito (403) y la nota es válida
 * (400). Como los cursos no se borran ni cambian de autor, comprobar y después guardar no tiene condición de
 * carrera.
 */
public final class RateCourse {

    private final CourseRepository courses;
    private final RatingRepository ratings;
    private final EnrollmentRepository enrollments;
    private final Clock clock;

    public RateCourse(CourseRepository courses, RatingRepository ratings, EnrollmentRepository enrollments,
                      Clock clock) {
        this.courses = Objects.requireNonNull(courses, "courses");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
        this.enrollments = Objects.requireNonNull(enrollments, "enrollments");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** @param stars la nota en estrellas tal como llega en la API ({@code null} si falta el campo) */
    public RateCourseResult rate(UUID requesterId, UUID courseId, Double stars) {
        Optional<UUID> authorId = courses.findAuthorId(courseId);
        if (authorId.isEmpty()) {
            return new RatingOutcome.CourseNotFound(courseId);
        }
        if (authorId.get().equals(requesterId)) {
            return new RatingOutcome.OwnCourse(courseId);
        }
        if (!enrollments.isEnrolled(requesterId, courseId)) {
            return new RatingOutcome.NotEnrolled(courseId);
        }
        return RatingScore.of(stars).fold(
                RatingOutcome.Rejected::new,
                score -> save(requesterId, courseId, score));
    }

    /** Guarda y después lee el resumen, para que incluya la nota recién guardada. */
    private RateCourseResult save(UUID requesterId, UUID courseId, RatingScore score) {
        ratings.save(courseId, requesterId, score, clock.instant());
        return new RatingOutcome.Rated(score, ratings.summaryOf(courseId));
    }
}
