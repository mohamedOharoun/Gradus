package es.ulpgc.pamn.dominio.backend.domain.course;

import java.util.Comparator;
import java.util.Objects;

/**
 * Una etiqueta sugerida y en cuántos cursos (últimas versiones) está.
 *
 * @param name        la forma normalizada ({@code search_tags}), no la que escribió el autor
 * @param courseCount cursos distintos que la tienen, al menos 1
 */
public record TagCount(String name, int courseCount) {

    /**
     * Más cursos primero y, a igualdad, por nombre con {@link String#compareTo}: orden por punto de código,
     * que equivale a {@code COLLATE "C"} en PostgreSQL (lo usará el SQL del Paso 8b). Un {@code Comparator}
     * es un valor funcional: se pasa a {@code sorted} y se puede reutilizar o combinar.
     */
    public static final Comparator<TagCount> RANKING =
            Comparator.comparingInt(TagCount::courseCount).reversed().thenComparing(TagCount::name);

    public TagCount {
        Objects.requireNonNull(name, "name");
        if (courseCount < 1) {
            throw new IllegalArgumentException("Una etiqueta sugerida está en al menos un curso");
        }
    }
}
