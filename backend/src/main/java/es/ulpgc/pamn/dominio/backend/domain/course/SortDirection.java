package es.ulpgc.pamn.dominio.backend.domain.course;

import java.util.Arrays;
import java.util.Optional;

/** Sentido del parámetro {@code dir} de la búsqueda (§4.5): descendente o ascendente. */
public enum SortDirection {

    /** Valor {@code desc}. */
    DESC("desc"),
    /** Valor {@code asc}. */
    ASC("asc");

    private final String parameter;

    SortDirection(String parameter) {
        this.parameter = parameter;
    }

    /**
     * El valor del parámetro {@code dir}. Se admiten espacios alrededor, pero solo en minúsculas (como
     * {@link PublishedWithin#fromParameter}). Nulo, vacío o desconocido da vacío.
     */
    public static Optional<SortDirection> fromParameter(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String value = raw.strip();
        return Arrays.stream(values()).filter(direction -> direction.parameter.equals(value)).findFirst();
    }
}
