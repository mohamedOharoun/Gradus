package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.application.rating.RatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;

import javax.sql.DataSource;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.infrastructure.persistence.Timestamps.toColumn;

/**
 * {@link RatingRepository} sobre PostgreSQL con JDBC (tabla {@code course_ratings}, ver
 * {@code 005_create_course_ratings.sql}).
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
    private static final String SELECT_ONE =
            "SELECT half_stars FROM course_ratings WHERE course_id = ? AND user_id = ?";
    // Una agregación sin GROUP BY siempre devuelve una fila: sin valoraciones, COUNT es 0 y SUM es NULL,
    // que COALESCE convierte en 0.
    private static final String SELECT_SUMMARY =
            "SELECT COUNT(*), COALESCE(SUM(half_stars), 0) FROM course_ratings WHERE course_id = ?";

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
}
