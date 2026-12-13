package es.ulpgc.pamn.dominio.backend.domain.course;

import java.util.Objects;

/**
 * Qué etiquetas se sugieren (decisión D4). Es una Specification, como {@link CourseSearch}: {@link #matches}
 * define qué significa «coincidir» y el repositorio JDBC lo traducirá a SQL con el mismo significado.
 *
 * @param fragment trozo ya normalizado (§3.4) que debe contener la etiqueta; vacío acepta todas. Es
 *                 <b>literal</b>: «%», «_» y «#» no son especiales (la app quita la «#» inicial; el servidor no)
 */
public record TagQuery(String fragment) {

    /** Cuántas etiquetas se devuelven como máximo; fijo, sin parámetro en la API. */
    public static final int LIMIT = 10;

    public TagQuery {
        Objects.requireNonNull(fragment, "fragment");
    }

    /**
     * Factory method a partir del parámetro {@code q} tal como llega: nulo da un fragmento vacío; si no, se
     * normaliza como las etiquetas (minúsculas, espacios agrupados y recortados; las tildes se conservan).
     */
    public static TagQuery of(String raw) {
        return new TagQuery(raw == null ? "" : TextNormalizer.normalize(raw));
    }

    /** Si la etiqueta normalizada ({@code searchTags}) contiene el fragmento, en cualquier posición. */
    public boolean matches(String searchTag) {
        return searchTag.contains(fragment);
    }
}
