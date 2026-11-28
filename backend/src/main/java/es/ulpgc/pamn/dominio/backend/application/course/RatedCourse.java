package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.domain.course.CourseSummary;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;

import java.util.Objects;

/**
 * Composición de los metadatos de un curso y el resumen de sus valoraciones (decisión M).
 * {@link CourseSummary} no conoce las valoraciones; los casos de uso componen ambos aquí.
 */
public record RatedCourse(CourseSummary course, RatingSummary rating) {

    public RatedCourse {
        Objects.requireNonNull(course, "course");
        Objects.requireNonNull(rating, "rating");
    }

    /** Factory method: un curso recién publicado o sin valoraciones ({@link RatingSummary#NONE}). */
    public static RatedCourse unrated(CourseSummary course) {
        return new RatedCourse(course, RatingSummary.NONE);
    }
}
