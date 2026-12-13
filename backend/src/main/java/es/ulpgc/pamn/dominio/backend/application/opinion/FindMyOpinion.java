package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.course.CourseRepository;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: consultar la opinión propia sobre un curso. Solo un curso que no existe es un error: «no has
 * opinado» (también el autor sobre su curso) es una respuesta correcta y vacía.
 */
public final class FindMyOpinion {

    private final CourseRepository courses;
    private final OpinionRepository opinions;

    public FindMyOpinion(CourseRepository courses, OpinionRepository opinions) {
        this.courses = Objects.requireNonNull(courses, "courses");
        this.opinions = Objects.requireNonNull(opinions, "opinions");
    }

    public FindMyOpinionResult find(UUID requesterId, UUID courseId) {
        Objects.requireNonNull(requesterId, "requesterId");
        Objects.requireNonNull(courseId, "courseId");
        if (courses.findAuthorId(courseId).isEmpty()) {
            return new OpinionOutcome.CourseNotFound(courseId);
        }
        return new OpinionOutcome.Found(opinions.find(courseId, requesterId));
    }
}
