package es.ulpgc.pamn.dominio.backend.domain.course;

import java.util.Arrays;
import java.util.Optional;

/** Criterio del parámetro {@code sort} de la búsqueda (§4.5): por fecha de publicación o por valoración. */
public enum CourseSort {

    /** Valor {@code date}. */
    DATE("date"),
    /** Valor {@code rating}. */
    RATING("rating");

    private final String parameter;

    CourseSort(String parameter) {
        this.parameter = parameter;
    }

    /**
     * El valor del parámetro {@code sort}. Se admiten espacios alrededor, pero solo en minúsculas (como
     * {@link PublishedWithin#fromParameter}). Nulo, vacío o desconocido da vacío.
     */
    public static Optional<CourseSort> fromParameter(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String value = raw.strip();
        return Arrays.stream(values()).filter(sort -> sort.parameter.equals(value)).findFirst();
    }
}
