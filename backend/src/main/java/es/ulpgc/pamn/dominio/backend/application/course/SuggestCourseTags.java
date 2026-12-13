package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.domain.course.TagCount;
import es.ulpgc.pamn.dominio.backend.domain.course.TagQuery;

import java.util.List;
import java.util.Objects;

/**
 * Caso de uso: sugerir etiquetas existentes para el campo «#» de los filtros (decisión D4). Ningún valor de
 * {@code q} es inválido (nulo o en blanco devuelve las más frecuentes), así que no hay resultado de rechazo.
 */
public final class SuggestCourseTags {

    private final CourseTagRepository repository;

    public SuggestCourseTags(CourseTagRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public List<TagCount> suggest(String q) {
        return repository.countTags(TagQuery.of(q), TagQuery.LIMIT);
    }
}
