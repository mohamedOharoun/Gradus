package es.ulpgc.pamn.dominio.backend.domain.opinion;

import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.Result;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;

import java.util.List;
import java.util.Optional;

import static es.ulpgc.pamn.dominio.backend.domain.validation.Validation.lengthOf;

/**
 * Texto de la opinión de un usuario sobre un curso: sin espacios en los extremos y de 1 a 500 caracteres.
 * Los caracteres se cuentan como en PostgreSQL (code points): un emoji vale uno. No admite el carácter nulo
 * (U+0000), que PostgreSQL no puede guardar en un {@code TEXT}.
 */
public record OpinionComment(String value) {

    public static final int MAX_LENGTH = 500;

    private static final String FIELD = "comment";
    private static final String OUT_OF_LENGTH = "La opinión debe tener entre 1 y " + MAX_LENGTH + " caracteres.";

    private static final String HAS_NULL_CHARACTER = "La opinión no puede contener el carácter nulo (U+0000).";

    public OpinionComment {
        value = normalize(value);
        problemOf(value).ifPresent(problem -> {
            throw new IllegalArgumentException(problem);
        });
    }

    /** @param raw el texto como llega en la API; {@code null} (campo ausente) no es válido. */
    public static Result<OpinionComment> of(String raw) {
        String normalized = normalize(raw);
        return problemOf(normalized)
                .map(problem -> Result.<OpinionComment>failure(
                        List.of(new ValidationError(FIELD, ErrorCode.INVALID_OPINION, problem))))
                .orElseGet(() -> Result.success(new OpinionComment(normalized)));
    }

    private static String normalize(String raw) {
        return raw == null ? null : raw.strip();
    }

    /** Por qué no vale un texto ya recortado; vacío si vale. */
    private static Optional<String> problemOf(String value) {
        if (value == null || value.isEmpty() || lengthOf(value) > MAX_LENGTH) {
            return Optional.of(OUT_OF_LENGTH);
        }
        return value.indexOf('\0') >= 0 ? Optional.of(HAS_NULL_CHARACTER) : Optional.empty();
    }
}
