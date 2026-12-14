package es.ulpgc.pamn.dominio.backend.domain.course;

import java.util.Objects;

/**
 * El orden de una búsqueda: criterio y sentido. {@link #DEFAULT} es lo que se usa si {@code sort} y
 * {@code dir} faltan: la fecha de publicación, la más reciente primero (Null object del orden).
 */
public record CourseOrder(CourseSort sort, SortDirection direction) {

    public static final CourseOrder DEFAULT = new CourseOrder(CourseSort.DATE, SortDirection.DESC);

    public CourseOrder {
        Objects.requireNonNull(sort, "sort");
        Objects.requireNonNull(direction, "direction");
    }
}
