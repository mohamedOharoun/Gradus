package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.domain.progress.ProgressMerge;
import es.ulpgc.pamn.dominio.backend.domain.progress.ReminderAlgorithm;
import es.ulpgc.pamn.dominio.backend.domain.progress.ReminderSettings;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.infrastructure.persistence.Timestamps.fromColumn;
import static es.ulpgc.pamn.dominio.backend.infrastructure.persistence.Timestamps.toColumn;

/**
 * La tabla {@code user_reminder_settings} (migración 011): sus sentencias, sus parámetros y la lectura de su
 * fila (<i>Data Mapper</i>). La transacción la abre {@link JdbcEnrollmentRepository} y la decisión LWW vive
 * siempre en el dominio ({@link ProgressMerge#mergeReminderSettings}).
 */
final class UserReminderSettingsSql {

    private static final String INSERT_IF_ABSENT = """
            INSERT INTO user_reminder_settings (user_id, algorithm, hour, minute, updated_at)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (user_id) DO NOTHING
            """;

    private static final String SELECT_FOR_UPDATE = """
            SELECT algorithm, hour, minute, updated_at
            FROM user_reminder_settings
            WHERE user_id = ?
            FOR UPDATE
            """;

    private static final String UPDATE = """
            UPDATE user_reminder_settings
            SET algorithm = ?, hour = ?, minute = ?, updated_at = ?
            WHERE user_id = ?
            """;

    private static final String SELECT = """
            SELECT algorithm, hour, minute, updated_at
            FROM user_reminder_settings
            WHERE user_id = ?
            """;

    private UserReminderSettingsSql() {
    }

    /**
     * Inserta si no había fila ({@code ON CONFLICT DO NOTHING}); si ya existía (o ganó un alta concurrente),
     * bloquea la fila con {@code SELECT … FOR UPDATE}, delega la fusión LWW en el dominio y solo ejecuta
     * {@code UPDATE} si gana el valor entrante.
     */
    static void merge(Connection connection, UUID userId, ReminderSettings incoming) throws SQLException {
        if (insertIfAbsent(connection, userId, incoming)) {
            return;
        }
        Optional<ReminderSettings> stored = selectForUpdate(connection, userId);
        if (stored.isEmpty()) {
            return;
        }
        ReminderSettings winner = ProgressMerge.mergeReminderSettings(stored, Optional.of(incoming)).orElseThrow();
        if (!winner.equals(stored.get())) {
            update(connection, userId, winner);
        }
    }

    static Optional<ReminderSettings> find(Connection connection, UUID userId) throws SQLException {
        return select(connection, SELECT, userId);
    }

    private static boolean insertIfAbsent(Connection connection, UUID userId, ReminderSettings incoming)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(INSERT_IF_ABSENT)) {
            insert.setObject(1, userId);
            insert.setString(2, incoming.algorithm().name());
            insert.setShort(3, (short) incoming.hour());
            insert.setShort(4, (short) incoming.minute());
            insert.setObject(5, toColumn(incoming.updatedAt()));
            return insert.executeUpdate() == 1;
        }
    }

    private static Optional<ReminderSettings> selectForUpdate(Connection connection, UUID userId) throws SQLException {
        return select(connection, SELECT_FOR_UPDATE, userId);
    }

    private static void update(Connection connection, UUID userId, ReminderSettings winner) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement(UPDATE)) {
            update.setString(1, winner.algorithm().name());
            update.setShort(2, (short) winner.hour());
            update.setShort(3, (short) winner.minute());
            update.setObject(4, toColumn(winner.updatedAt()));
            update.setObject(5, userId);
            update.executeUpdate();
        }
    }

    private static Optional<ReminderSettings> select(Connection connection, String sql, UUID userId)
            throws SQLException {
        try (PreparedStatement select = connection.prepareStatement(sql)) {
            select.setObject(1, userId);
            try (ResultSet rows = select.executeQuery()) {
                return rows.next() ? Optional.of(row(rows)) : Optional.empty();
            }
        }
    }

    /** Una fila de {@code user_reminder_settings}; el constructor del dominio vuelve a comprobar sus rangos. */
    static ReminderSettings row(ResultSet row) throws SQLException {
        String rawAlgorithm = row.getString("algorithm");
        ReminderAlgorithm algorithm = ReminderAlgorithm.fromName(rawAlgorithm)
                .orElseThrow(() -> new SQLException("Algoritmo desconocido en user_reminder_settings: " + rawAlgorithm));
        return new ReminderSettings(
                algorithm,
                row.getShort("hour"),
                row.getShort("minute"),
                fromColumn(row, "updated_at"));
    }
}
