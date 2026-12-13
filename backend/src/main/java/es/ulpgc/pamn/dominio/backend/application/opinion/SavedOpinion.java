package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;

import java.time.Instant;
import java.util.Objects;

/**
 * La opinión guardada de un usuario sobre un curso.
 *
 * @param createdAt cuándo se publicó por primera vez; editar no la cambia
 * @param updatedAt cuándo se guardó el texto actual
 */
public record SavedOpinion(OpinionComment comment, Instant createdAt, Instant updatedAt) {

    public SavedOpinion {
        Objects.requireNonNull(comment, "comment");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }
}
