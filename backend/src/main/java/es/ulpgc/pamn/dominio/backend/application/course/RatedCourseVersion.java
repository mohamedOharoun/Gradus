package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersion;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;

import java.util.Objects;

/**
 * Composición de una versión publicada de un curso (con su contenido) y el resumen de valoraciones del curso
 * (decisiones C y M): aunque se pida una versión antigua, lleva la valoración actual del curso.
 */
public record RatedCourseVersion(CourseVersion version, RatingSummary rating) {

    public RatedCourseVersion {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(rating, "rating");
    }
}
