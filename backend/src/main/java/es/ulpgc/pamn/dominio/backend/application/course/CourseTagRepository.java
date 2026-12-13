package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.domain.course.TagCount;
import es.ulpgc.pamn.dominio.backend.domain.course.TagQuery;

import java.util.List;

/**
 * Puerto de salida segregado: las etiquetas de los cursos publicados, aparte de {@link CourseRepository}
 * para que quien solo sugiere etiquetas no dependa de todo el catálogo.
 */
public interface CourseTagRepository {

    /**
     * Cuenta las etiquetas de los cursos (§3.4) que cumplen {@link TagQuery#matches}:
     * <ul>
     *   <li>solo cuentan las <b>últimas versiones</b> de cada curso;</li>
     *   <li>se agrupa por etiqueta normalizada ({@code searchTags}): «Grafos» y «grafos» son una;</li>
     *   <li>cada curso cuenta <b>una sola vez</b> por etiqueta, aunque la repita (aviso {@code DUPLICATE_TAG});</li>
     *   <li>el orden es {@link TagCount#RANKING};</li>
     *   <li>se devuelven como mucho {@code limit}.</li>
     * </ul>
     */
    List<TagCount> countTags(TagQuery query, int limit);
}
