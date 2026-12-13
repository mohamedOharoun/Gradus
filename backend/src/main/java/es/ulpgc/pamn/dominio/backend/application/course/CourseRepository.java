package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.domain.course.CourseAuthor;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseOrder;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSearch;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseSummary;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersion;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersionDraft;
import es.ulpgc.pamn.dominio.backend.domain.course.Page;
import es.ulpgc.pamn.dominio.backend.domain.course.PageRequest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de salida: dónde se guardan los cursos y sus versiones. Las versiones son inmutables: nunca se
 * actualizan ni se borran (§4.1). La aplicación no sabe si es PostgreSQL o memoria.
 */
public interface CourseRepository {

    /** Guarda un curso nuevo con su versión 1 (en la misma transacción) y la devuelve. */
    CourseSummary create(UUID courseId, CourseAuthor author, CourseVersionDraft draft);

    /**
     * Añade la versión siguiente a la última, comprobando de forma atómica que el curso existe, que
     * {@code requesterId} es su autor y que el contenido no es idéntico al de la última versión (§4.2).
     */
    AppendVersionResult appendVersion(UUID courseId, UUID requesterId, CourseVersionDraft draft);

    Optional<CourseVersion> findLatest(UUID courseId);

    Optional<CourseVersion> findVersion(UUID courseId, int version);

    /**
     * El id del autor del curso, sin cargar versiones ni contenido; vacío si el curso no existe. Sirve para
     * comprobar la existencia y el autor antes de valorar.
     */
    Optional<UUID> findAuthorId(UUID courseId);

    /**
     * Busca entre las últimas versiones (§4.5) las que cumplen {@link CourseSearch#matches}, cada una con el
     * resumen de sus valoraciones ({@link RatedCourse}), en el orden pedido. El orden es total, para que las
     * páginas no repitan ni salten cursos; el id se compara como texto (byte a byte en PostgreSQL):
     * <ul>
     *   <li>{@code DATE DESC}: {@code publishedAt} descendente, después id ascendente.</li>
     *   <li>{@code DATE ASC}: {@code publishedAt} ascendente, después id ascendente.</li>
     *   <li>{@code RATING DESC} o {@code ASC}: primero los valorados, por
     *   {@link es.ulpgc.pamn.dominio.backend.domain.rating.BayesianRating#score} en ese sentido; los no
     *   valorados <b>siempre al final</b>. A igual puntuación (y entre los no valorados): {@code publishedAt}
     *   descendente y después id ascendente, en los dos sentidos.</li>
     * </ul>
     */
    Page<RatedCourse> search(CourseSearch search, CourseOrder order, PageRequest page);

    /**
     * Devuelve únicamente la última versión de cada curso publicado por {@code authorId}, ordenada por fecha
     * de publicación descendente y desempate por id ascendente en orden de texto (byte a byte en PostgreSQL).
     */
    List<CourseSummary> findByAuthor(UUID authorId);
}
