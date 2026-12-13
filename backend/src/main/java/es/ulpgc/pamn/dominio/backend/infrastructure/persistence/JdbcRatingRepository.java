package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.application.rating.RatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingDistribution;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;

import javax.sql.DataSource;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.infrastructure.persistence.Timestamps.toColumn;

/**
 * {@link RatingRepository} sobre PostgreSQL con JDBC (tabla {@code course_ratings}, ver
 * {@code 007_create_course_ratings.sql}).
 */
public final class JdbcRatingRepository implements RatingRepository {

    // ON CONFLICT hace el upsert en una sola sentencia atómica: dos peticiones a la vez no pueden dejar
    // dos notas, y no hace falta FOR UPDATE. Se sustituyen la nota y su fecha.
    private static final String UPSERT = """
            INSERT INTO course_ratings (course_id, user_id, half_stars, rated_at)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (course_id, user_id)
            DO UPDATE SET half_stars = EXCLUDED.half_stars, rated_at = EXCLUDED.rated_at
            """;
    private static final String DELETE =
            "DELETE FROM course_ratings WHERE course_id = ? AND user_id = ?";
    private static final String SELECT_ONE =
            "SELECT half_stars FROM course_ratings WHERE course_id = ? AND user_id = ?";
    // Una agregación sin GROUP BY siempre devuelve una fila: sin valoraciones, COUNT es 0 y SUM es NULL,
    // que COALESCE convierte en 0.
    private static final String SELECT_SUMMARY =
            "SELECT COUNT(*), COALESCE(SUM(half_stars), 0) FROM course_ratings WHERE course_id = ?";
    // GROUP BY solo devuelve filas para los cursos con al menos una valoración; los demás se rellenan con
    // RatingSummary.NONE para que todos los ids pedidos estén presentes en el mapa.
    private static final String SELECT_SUMMARIES = """
            SELECT course_id, COUNT(*), SUM(half_stars)
            FROM course_ratings
            WHERE course_id = ANY(?)
            GROUP BY course_id
            """;
    // La barra de cada nota es la de RatingDistribution.bucketFor: (half_stars + 1) / 2, división entera.
    private static final String SELECT_DISTRIBUTION = """
            SELECT (half_stars + 1) / 2 AS bucket, COUNT(*)
            FROM course_ratings
            WHERE course_id = ?
            GROUP BY bucket
            """;

    private final Transactions transactions;

    public JdbcRatingRepository(DataSource dataSource) {
        this.transactions = new Transactions(dataSource);
    }

    @Override
    public void save(UUID courseId, UUID userId, RatingScore score, Instant ratedAt) {
        transactions.inTransaction(connection -> {
            try (PreparedStatement upsert = connection.prepareStatement(UPSERT)) {
                upsert.setObject(1, courseId);
                upsert.setObject(2, userId);
                upsert.setShort(3, (short) score.halfStars());
                upsert.setObject(4, toColumn(ratedAt));
                upsert.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public void delete(UUID courseId, UUID userId) {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(userId, "userId");
        transactions.inTransaction(connection -> {
            try (PreparedStatement delete = connection.prepareStatement(DELETE)) {
                delete.setObject(1, courseId);
                delete.setObject(2, userId);
                delete.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public Optional<RatingScore> find(UUID courseId, UUID userId) {
        return transactions.inSnapshot(connection -> {
            try (PreparedStatement select = connection.prepareStatement(SELECT_ONE)) {
                select.setObject(1, courseId);
                select.setObject(2, userId);
                try (ResultSet row = select.executeQuery()) {
                    return row.next() ? Optional.of(new RatingScore(row.getInt("half_stars"))) : Optional.empty();
                }
            }
        });
    }

    /** COUNT y SUM son {@code bigint} en PostgreSQL: de ahí el {@code long} de {@link RatingSummary}. */
    @Override
    public RatingSummary summaryOf(UUID courseId) {
        return transactions.inSnapshot(connection -> {
            try (PreparedStatement select = connection.prepareStatement(SELECT_SUMMARY)) {
                select.setObject(1, courseId);
                try (ResultSet row = select.executeQuery()) {
                    row.next();
                    return new RatingSummary(row.getLong(1), row.getLong(2));
                }
            }
        });
    }

    @Override
    public Map<UUID, RatingSummary> summariesOf(Collection<UUID> courseIds) {
        if (courseIds.isEmpty()) {
            return Map.of(); // Respuesta ya conocida: no hace falta abrir conexión.
        }
        Set<UUID> uniqueIds = Set.copyOf(courseIds);
        return transactions.inSnapshot(connection -> {
            Map<UUID, RatingSummary> summaries = HashMap.newHashMap(uniqueIds.size());
            for (UUID courseId : uniqueIds) {
                summaries.put(courseId, RatingSummary.NONE);
            }
            try (PreparedStatement select = connection.prepareStatement(SELECT_SUMMARIES)) {
                select.setArray(1, connection.createArrayOf("uuid", uniqueIds.toArray()));
                try (ResultSet rows = select.executeQuery()) {
                    while (rows.next()) {
                        UUID courseId = rows.getObject(1, UUID.class);
                        summaries.put(courseId, new RatingSummary(rows.getLong(2), rows.getLong(3)));
                    }
                }
            }
            return Map.copyOf(summaries);
        });
    }

    @Override
    public RatingDistribution distributionOf(UUID courseId) {
        return transactions.inSnapshot(connection -> {
            Map<Integer, Long> counts = new HashMap<>();
            try (PreparedStatement select = connection.prepareStatement(SELECT_DISTRIBUTION)) {
                select.setObject(1, courseId);
                try (ResultSet rows = select.executeQuery()) {
                    while (rows.next()) {
                        counts.put(rows.getInt(1), rows.getLong(2));
                    }
                }
            }
            return counts.isEmpty() ? RatingDistribution.EMPTY : RatingDistribution.of(counts);
        });
    }
}
