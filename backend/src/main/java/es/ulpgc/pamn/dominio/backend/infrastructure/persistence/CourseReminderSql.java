package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.domain.progress.CourseReminderSnapshot;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.EnrollmentRows.ReminderRow;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.infrastructure.persistence.Timestamps.fromColumn;
import static es.ulpgc.pamn.dominio.backend.infrastructure.persistence.Timestamps.optionalFromColumn;
import static es.ulpgc.pamn.dominio.backend.infrastructure.persistence.Timestamps.toColumn;

/**
 * La tabla {@code course_reminders} (migración 010): sus sentencias, sus parámetros y la lectura de sus
 * filas (<i>Data Mapper</i>). La transacción la abre {@link JdbcEnrollmentRepository}.
 */
final class CourseReminderSql {

    /**
     * Regla 12 de {@code api-progreso.md}, igual que {@code ProgressMerge}: el recordatorio entrante sustituye
     * entero al guardado solo si es más reciente; en empate, si suma más repasos y fallos; y si sigue el
     * empate, si está activado y el guardado no ({@code false < true}). La suma es {@code bigint}: dos
     * enteros grandes desbordarían un {@code integer}.
     */
    static final String MERGE = """
            INSERT INTO course_reminders (user_id, course_id, enabled, next_due_at, last_reviewed_at, repetitions,
                                          lapses, interval_days, ease_factor, leitner_box, fsrs_stability,
                                          fsrs_difficulty, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (user_id, course_id)
            DO UPDATE SET enabled = EXCLUDED.enabled, next_due_at = EXCLUDED.next_due_at,
                          last_reviewed_at = EXCLUDED.last_reviewed_at, repetitions = EXCLUDED.repetitions,
                          lapses = EXCLUDED.lapses, interval_days = EXCLUDED.interval_days,
                          ease_factor = EXCLUDED.ease_factor, leitner_box = EXCLUDED.leitner_box,
                          fsrs_stability = EXCLUDED.fsrs_stability, fsrs_difficulty = EXCLUDED.fsrs_difficulty,
                          updated_at = EXCLUDED.updated_at
            WHERE (EXCLUDED.updated_at, EXCLUDED.repetitions::bigint + EXCLUDED.lapses, EXCLUDED.enabled)
                > (course_reminders.updated_at,
                   course_reminders.repetitions::bigint + course_reminders.lapses, course_reminders.enabled)
            """;

    static final String SELECT = """
            SELECT course_id, enabled, next_due_at, last_reviewed_at, repetitions, lapses, interval_days,
                   ease_factor, leitner_box, fsrs_stability, fsrs_difficulty, updated_at
            FROM course_reminders
            WHERE user_id = ?
            """;

    private CourseReminderSql() {
    }

    /** Añade al lote de {@link #MERGE} el recordatorio de un curso. */
    static void addToBatch(PreparedStatement merge, UUID userId, UUID courseId, CourseReminderSnapshot reminder)
            throws SQLException {
        merge.setObject(1, userId);
        merge.setObject(2, courseId);
        merge.setBoolean(3, reminder.enabled());
        merge.setObject(4, toColumn(reminder.nextDueAt()));
        merge.setObject(5, reminder.lastReviewedAt().map(Timestamps::toColumn).orElse(null),
                Types.TIMESTAMP_WITH_TIMEZONE);
        merge.setInt(6, reminder.repetitions());
        merge.setInt(7, reminder.lapses());
        merge.setInt(8, reminder.intervalDays());
        merge.setDouble(9, reminder.easeFactor());
        merge.setInt(10, reminder.leitnerBox());
        merge.setObject(11, reminder.fsrs().map(CourseReminderSnapshot.Fsrs::stability).orElse(null), Types.DOUBLE);
        merge.setObject(12, reminder.fsrs().map(CourseReminderSnapshot.Fsrs::difficulty).orElse(null), Types.DOUBLE);
        merge.setObject(13, toColumn(reminder.updatedAt()));
        merge.addBatch();
    }

    /** Una fila de {@link #SELECT}; el constructor del dominio vuelve a comprobar sus rangos. */
    static ReminderRow row(ResultSet row) throws SQLException {
        UUID courseId = row.getObject("course_id", UUID.class);
        // Las dos columnas de FSRS van juntas (CHECK course_reminders_fsrs_pair): basta mirar una.
        Optional<CourseReminderSnapshot.Fsrs> fsrs = Optional.empty();
        Double stability = row.getObject("fsrs_stability", Double.class);
        if (stability != null) {
            fsrs = Optional.of(new CourseReminderSnapshot.Fsrs(stability, row.getObject("fsrs_difficulty", Double.class)));
        }
        return new ReminderRow(courseId, new CourseReminderSnapshot(
                row.getObject("enabled", Boolean.class),
                fromColumn(row, "next_due_at"),
                optionalFromColumn(row, "last_reviewed_at"),
                row.getInt("repetitions"),
                row.getInt("lapses"),
                row.getInt("interval_days"),
                row.getObject("ease_factor", Double.class),
                row.getInt("leitner_box"),
                fsrs,
                fromColumn(row, "updated_at")));
    }
}
