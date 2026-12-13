package es.ulpgc.pamn.dominio.backend.application.rating;

import es.ulpgc.pamn.dominio.backend.domain.rating.RatingDistribution;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Repositorio falso para tests. La clave es la misma que la clave primaria de la tabla (curso y usuario),
 * así que guardar dos veces sustituye. Los métodos {@code synchronized} hacen el papel de la atomicidad del
 * {@code INSERT … ON CONFLICT} de PostgreSQL.
 */
public final class InMemoryRatingRepository implements RatingRepository {

    private record Key(UUID courseId, UUID userId) {
    }

    private record Entry(RatingScore score, Instant ratedAt) {
    }

    private final Map<Key, Entry> entries = new HashMap<>();

    @Override
    public synchronized void save(UUID courseId, UUID userId, RatingScore score, Instant ratedAt) {
        entries.put(new Key(courseId, userId), new Entry(score, ratedAt));
    }

    @Override
    public synchronized void delete(UUID courseId, UUID userId) {
        entries.remove(new Key(courseId, userId));
    }

    @Override
    public synchronized Optional<RatingScore> find(UUID courseId, UUID userId) {
        return Optional.ofNullable(entries.get(new Key(courseId, userId))).map(Entry::score);
    }

    @Override
    public synchronized RatingSummary summaryOf(UUID courseId) {
        long count = 0;
        long halfStarSum = 0;
        for (Map.Entry<Key, Entry> entry : entries.entrySet()) {
            if (entry.getKey().courseId().equals(courseId)) {
                count++;
                halfStarSum += entry.getValue().score().halfStars();
            }
        }
        return new RatingSummary(count, halfStarSum);
    }

    @Override
    public synchronized Map<UUID, RatingSummary> summariesOf(Collection<UUID> courseIds) {
        if (courseIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, RatingSummary> summaries = new HashMap<>();
        for (UUID courseId : courseIds) {
            summaries.computeIfAbsent(courseId, this::summaryOf);
        }
        return Map.copyOf(summaries);
    }

    @Override
    public synchronized RatingDistribution distributionOf(UUID courseId) {
        return RatingDistribution.of(entries.entrySet().stream()
                .filter(entry -> entry.getKey().courseId().equals(courseId))
                .collect(Collectors.groupingBy(
                        entry -> RatingDistribution.bucketFor(entry.getValue().score()),
                        Collectors.counting())));
    }

    /** Cuándo se guardó la última valoración de un usuario, para comprobar que valorar de nuevo la actualiza. */
    synchronized Optional<Instant> ratedAt(UUID courseId, UUID userId) {
        return Optional.ofNullable(entries.get(new Key(courseId, userId))).map(Entry::ratedAt);
    }

    /** Cuántas valoraciones hay guardadas en total, para comprobar que un rechazo no guarda nada. */
    synchronized int ratingCount() {
        return entries.size();
    }
}
