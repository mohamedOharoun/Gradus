package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.application.rating.RatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingDistribution;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Doble de prueba que falla si se invoca cualquier método del repositorio de valoraciones. Sirve para
 * fijar que un caso de uso no consulta valoraciones cuando el resultado está vacío o la operación falla.
 */
final class NoRatingQueries implements RatingRepository {

    @Override
    public void save(UUID courseId, UUID userId, RatingScore score, Instant ratedAt) {
        throw new AssertionError("No debía llamarse a RatingRepository.save");
    }

    @Override
    public void delete(UUID courseId, UUID userId) {
        throw new AssertionError("No debía llamarse a RatingRepository.delete");
    }

    @Override
    public Optional<RatingScore> find(UUID courseId, UUID userId) {
        throw new AssertionError("No debía llamarse a RatingRepository.find");
    }

    @Override
    public RatingSummary summaryOf(UUID courseId) {
        throw new AssertionError("No debía llamarse a RatingRepository.summaryOf");
    }

    @Override
    public Map<UUID, RatingSummary> summariesOf(Collection<UUID> courseIds) {
        throw new AssertionError("No debía llamarse a RatingRepository.summariesOf");
    }

    @Override
    public RatingDistribution distributionOf(UUID courseId) {
        throw new AssertionError("No debía llamarse a RatingRepository.distributionOf");
    }
}
