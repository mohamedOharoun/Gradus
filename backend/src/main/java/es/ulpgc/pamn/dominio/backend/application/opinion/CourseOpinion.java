package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Una opinión tal como se muestra en el listado de un curso (modelo de lectura).
 *
 * @param stars la nota que su autor dio al curso; vacía si opinó sin valorar
 */
public record CourseOpinion(OpinionAuthor author, Optional<RatingScore> stars, OpinionComment comment,
                            Instant createdAt, Instant updatedAt) {

    public CourseOpinion {
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(stars, "stars");
        Objects.requireNonNull(comment, "comment");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }
}
