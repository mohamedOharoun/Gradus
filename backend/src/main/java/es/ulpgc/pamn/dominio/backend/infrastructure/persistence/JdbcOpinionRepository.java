package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.application.opinion.CourseOpinion;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionRepository;
import es.ulpgc.pamn.dominio.backend.application.opinion.SavedOpinion;
import es.ulpgc.pamn.dominio.backend.domain.course.Page;
import es.ulpgc.pamn.dominio.backend.domain.course.PageRequest;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionSort;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.infrastructure.persistence.Timestamps.toColumn;

/**
 * {@link OpinionRepository} sobre PostgreSQL con JDBC (tabla {@code course_opinions}, ver
 * {@code 008_create_course_opinions.sql}).
 */
public final class JdbcOpinionRepository implements OpinionRepository {

    // Upsert atómico. Al editar no se toca created_at; RETURNING devuelve las fechas tal como han quedado.
    private static final String UPSERT = """
            INSERT INTO course_opinions (course_id, user_id, comment, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (course_id, user_id)
            DO UPDATE SET comment = EXCLUDED.comment, updated_at = EXCLUDED.updated_at
            RETURNING comment, created_at, updated_at
            """;
    private static final String SELECT_ONE = """
            SELECT comment, created_at, updated_at
            FROM course_opinions
            WHERE course_id = ? AND user_id = ?
            """;
    private static final String DELETE = "DELETE FROM course_opinions WHERE course_id = ? AND user_id = ?";
    private static final String COUNT = "SELECT COUNT(*) FROM course_opinions WHERE course_id = ?";
    // LEFT JOIN: se puede opinar sin haber valorado, y entonces half_stars llega como NULL.
    private static final String SELECT_PAGE = """
            SELECT o.user_id, u.name AS author_name, r.half_stars, o.comment, o.created_at, o.updated_at
            FROM course_opinions o
            JOIN users u ON u.id = o.user_id
            LEFT JOIN course_ratings r ON r.course_id = o.course_id AND r.user_id = o.user_id
            WHERE o.course_id = ?
            """;

    private final Transactions transactions;

    public JdbcOpinionRepository(DataSource dataSource) {
        this.transactions = new Transactions(dataSource);
    }

    @Override
    public SavedOpinion save(UUID courseId, UUID userId, OpinionComment comment, Instant now) {
        return transactions.inTransaction(connection -> {
            try (PreparedStatement upsert = connection.prepareStatement(UPSERT)) {
                upsert.setObject(1, courseId);
                upsert.setObject(2, userId);
                upsert.setString(3, comment.value());
                upsert.setObject(4, toColumn(now));
                upsert.setObject(5, toColumn(now));
                try (ResultSet row = upsert.executeQuery()) {
                    row.next();
                    return OpinionRows.saved(row);
                }
            }
        });
    }

    @Override
    public Optional<SavedOpinion> find(UUID courseId, UUID userId) {
        return transactions.inSnapshot(connection -> {
            try (PreparedStatement select = connection.prepareStatement(SELECT_ONE)) {
                select.setObject(1, courseId);
                select.setObject(2, userId);
                try (ResultSet row = select.executeQuery()) {
                    return row.next() ? Optional.of(OpinionRows.saved(row)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public void delete(UUID courseId, UUID userId) {
        transactions.inTransaction(connection -> {
            try (PreparedStatement delete = connection.prepareStatement(DELETE)) {
                delete.setObject(1, courseId);
                delete.setObject(2, userId);
                delete.executeUpdate();
            }
            return null;
        });
    }

    /** El total y la página se leen de la misma foto de la base de datos ({@link Transactions#inSnapshot}). */
    @Override
    public Page<CourseOpinion> list(UUID courseId, OpinionSort sort, int page, int size) {
        PageRequest request = new PageRequest(page, size); // Valida antes de abrir ninguna conexión.
        return transactions.inSnapshot(connection ->
                new Page<>(pageOf(connection, courseId, sort, request), request, count(connection, courseId)));
    }

    private static List<CourseOpinion> pageOf(Connection connection, UUID courseId, OpinionSort sort,
                                              PageRequest request) throws SQLException {
        String sql = SELECT_PAGE + OpinionOrderSql.orderBy(sort) + " LIMIT ? OFFSET ?";
        try (PreparedStatement select = connection.prepareStatement(sql)) {
            select.setObject(1, courseId);
            select.setInt(2, request.size());
            select.setLong(3, request.offset());
            try (ResultSet rows = select.executeQuery()) {
                List<CourseOpinion> items = new ArrayList<>();
                while (rows.next()) {
                    items.add(OpinionRows.courseOpinion(rows));
                }
                return items;
            }
        }
    }

    private static long count(Connection connection, UUID courseId) throws SQLException {
        try (PreparedStatement count = connection.prepareStatement(COUNT)) {
            count.setObject(1, courseId);
            try (ResultSet row = count.executeQuery()) {
                row.next();
                return row.getLong(1);
            }
        }
    }
}
