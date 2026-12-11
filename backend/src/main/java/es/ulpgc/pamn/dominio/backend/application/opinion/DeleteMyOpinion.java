package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.course.CourseRepository;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: borrar la opinión propia (las estrellas se quedan). Es idempotente: si el curso existe, el
 * resultado es el mismo hubiera opinión o no.
 */
public final class DeleteMyOpinion {

    private final CourseRepository courses;
    private final OpinionRepository opinions;

    public DeleteMyOpinion(CourseRepository courses, OpinionRepository opinions) {
        this.courses = Objects.requireNonNull(courses, "courses");
        this.opinions = Objects.requireNonNull(opinions, "opinions");
    }

    public DeleteMyOpinionResult delete(UUID requesterId, UUID courseId) {
        Objects.requireNonNull(requesterId, "requesterId");
        Objects.requireNonNull(courseId, "courseId");
        if (courses.findAuthorId(courseId).isEmpty()) {
            return new OpinionOutcome.CourseNotFound(courseId);
        }
        opinions.delete(courseId, requesterId);
        return new OpinionOutcome.Deleted();
    }
}
