package es.ulpgc.pamn.dominio.backend.application.rating;

import es.ulpgc.pamn.dominio.backend.domain.rating.RatingDistribution;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de salida: dónde se guardan las valoraciones (una por usuario y curso). La aplicación no sabe si
 * es PostgreSQL o memoria.
 */
public interface RatingRepository {

    /**
     * <i>Upsert</i>: guarda la nota de {@code userId} para el curso o, si ya había una, la sustituye junto
     * con su fecha. Debe ser atómico: dos peticiones a la vez no pueden dejar dos notas.
     */
    void save(UUID courseId, UUID userId, RatingScore score, Instant ratedAt);

    /** Borra la nota de ese usuario en ese curso; idempotente: si no había nota, no hace nada. */
    void delete(UUID courseId, UUID userId);

    /** La nota de ese usuario en ese curso; vacío si aún no ha valorado. */
    Optional<RatingScore> find(UUID courseId, UUID userId);

    /** Número y suma de las valoraciones del curso; {@link RatingSummary#NONE} si no tiene ninguna. */
    RatingSummary summaryOf(UUID courseId);

    /**
     * Resúmenes de varios cursos en una sola consulta: todos los ids pedidos aparecen en el mapa (los cursos
     * sin valoraciones, con {@link RatingSummary#NONE}). Si la colección está vacía devuelve un mapa vacío
     * sin tocar la base de datos.
     */
    Map<UUID, RatingSummary> summariesOf(Collection<UUID> courseIds);

    /**
     * Cuántas valoraciones del curso caen en cada barra ({@link RatingDistribution#bucketFor});
     * {@link RatingDistribution#EMPTY} si no tiene ninguna.
     */
    RatingDistribution distributionOf(UUID courseId);
}
