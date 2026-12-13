package es.ulpgc.pamn.dominio.backend.domain.opinion;

import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.Result;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;

import java.util.Arrays;
import java.util.List;

/** Orden del listado de opiniones (parámetro {@code sort}). */
public enum OpinionSort {

    /** Valor {@code recent}: primero las editadas más recientemente. */
    RECENT("recent"),
    /** Valor {@code highest}: primero las de nota más alta. */
    HIGHEST("highest"),
    /** Valor {@code lowest}: primero las de nota más baja. */
    LOWEST("lowest");

    private static final String FIELD = "sort";
    private static final String UNKNOWN = "Debe ser «recent», «highest» o «lowest».";

    private final String parameter;

    OpinionSort(String parameter) {
        this.parameter = parameter;
    }

    /**
     * Factory method desde el parámetro tal como llega. Si falta o está en blanco es {@link #RECENT}; si no,
     * tiene que ser exactamente uno de los valores: ni mayúsculas ni espacios alrededor.
     */
    public static Result<OpinionSort> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Result.success(RECENT);
        }
        return Arrays.stream(values())
                .filter(sort -> sort.parameter.equals(raw))
                .findFirst()
                .map(Result::success)
                .orElseGet(() -> Result.failure(
                        List.of(new ValidationError(FIELD, ErrorCode.INVALID_PARAMETER, UNKNOWN))));
    }
}
