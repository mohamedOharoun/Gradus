package es.ulpgc.pamn.dominio.backend.application.opinion;

import java.util.Objects;
import java.util.UUID;

/** Quién firma una opinión del listado. El nombre no se vuelve a validar, como en {@code CourseAuthor}. */
public record OpinionAuthor(UUID id, String name) {

    public OpinionAuthor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
    }
}
