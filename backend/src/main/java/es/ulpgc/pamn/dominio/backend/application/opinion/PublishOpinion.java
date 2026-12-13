package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.course.CourseRepository;
import es.ulpgc.pamn.dominio.backend.application.progress.EnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Caso de uso: publicar una opinión sobre un curso o editar la anterior. Orden de las comprobaciones: el
 * curso existe (404), no es del solicitante (403), el solicitante está inscrito (403) y el texto es válido
 * (400). Como en {@code RateCourse}, los cursos no se borran ni cambian de autor, así que comprobar y después
 * guardar no tiene condición de carrera.
 */
public final class PublishOpinion {

    private final CourseRepository courses;
    private final OpinionRepository opinions;
    private final EnrollmentRepository enrollments;
    private final Clock clock;

    public PublishOpinion(CourseRepository courses, OpinionRepository opinions, EnrollmentRepository enrollments,
                          Clock clock) {
        this.courses = Objects.requireNonNull(courses, "courses");
        this.opinions = Objects.requireNonNull(opinions, "opinions");
        this.enrollments = Objects.requireNonNull(enrollments, "enrollments");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** @param comment el texto tal como llega en la API ({@code null} si falta el campo) */
    public PublishOpinionResult publish(UUID requesterId, UUID courseId, String comment) {
        Objects.requireNonNull(requesterId, "requesterId");
        Objects.requireNonNull(courseId, "courseId");
        Optional<UUID> authorId = courses.findAuthorId(courseId);
        if (authorId.isEmpty()) {
            return new OpinionOutcome.CourseNotFound(courseId);
        }
        if (authorId.get().equals(requesterId)) {
            return new OpinionOutcome.OwnCourse(courseId);
        }
        if (!enrollments.isEnrolled(requesterId, courseId)) {
            return new OpinionOutcome.NotEnrolled(courseId);
        }
        return OpinionComment.of(comment).fold(
                OpinionOutcome.Rejected::new,
                valid -> new OpinionOutcome.Published(
                        opinions.save(courseId, requesterId, valid, clock.instant())));
    }
}
