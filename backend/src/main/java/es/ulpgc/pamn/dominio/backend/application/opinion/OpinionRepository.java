package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.domain.course.Page;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionSort;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de salida: dónde se guardan las opiniones (una por usuario y curso). La aplicación no sabe si es
 * PostgreSQL o memoria.
 */
public interface OpinionRepository {

    /**
     * <i>Upsert</i>: guarda la opinión de {@code userId} o, si ya había una, sustituye el texto y
     * {@code updatedAt} <b>conservando {@code createdAt}</b>. Debe ser atómico.
     *
     * @return la opinión tal como ha quedado guardada
     */
    SavedOpinion save(UUID courseId, UUID userId, OpinionComment comment, Instant now);

    /** La opinión de ese usuario en ese curso; vacío si no ha opinado. */
    Optional<SavedOpinion> find(UUID courseId, UUID userId);

    /** Borra la opinión de ese usuario en ese curso; si no había, no hace nada. No toca su valoración. */
    void delete(UUID courseId, UUID userId);

    /**
     * Una página de las opiniones del curso, cada una con la nota de su autor si lo valoró. El orden es total:
     * <ul>
     *   <li>{@code RECENT}: {@code updatedAt} descendente y después id de usuario ascendente;</li>
     *   <li>{@code HIGHEST} / {@code LOWEST}: nota descendente / ascendente, <b>las opiniones sin nota al
     *       final en ambos casos</b>, y los empates como en {@code RECENT}.</li>
     * </ul>
     * El id se compara como texto, que coincide con el orden de los UUID en PostgreSQL. El {@code total} de la
     * página cuenta todas las opiniones del curso, no las valoraciones.
     *
     * @param page número de página desde 0
     * @param size elementos por página, de 1 a 100
     */
    Page<CourseOpinion> list(UUID courseId, OpinionSort sort, int page, int size);
}
