package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.domain.progress.CourseReminderSnapshot;
import es.ulpgc.pamn.dominio.backend.domain.progress.Enrollment;
import es.ulpgc.pamn.dominio.backend.domain.progress.EnrollmentPause;
import es.ulpgc.pamn.dominio.backend.domain.progress.MasteredModule;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static es.ulpgc.pamn.dominio.backend.infrastructure.persistence.Timestamps.fromColumn;
import static es.ulpgc.pamn.dominio.backend.infrastructure.persistence.Timestamps.optionalFromColumn;

/**
 * Filas de {@code enrollments}, {@code mastered_modules} y {@code course_reminders} → {@link Enrollment}.
 * Los constructores del dominio vuelven a comprobar los datos al leerlos. Las filas del recordatorio las
 * lee {@link CourseReminderSql}.
 */
final class EnrollmentRows {

    /** Una fila de {@code enrollments}. */
    record EnrollmentRow(UUID courseId, Instant enrolledAt, Optional<EnrollmentPause> pause) {
    }

    /** Una fila de {@code mastered_modules}. */
    record ModuleRow(UUID courseId, MasteredModule module) {
    }

    /** Una fila de {@code course_reminders}. */
    record ReminderRow(UUID courseId, CourseReminderSnapshot reminder) {
    }

    private EnrollmentRows() {
    }

    static EnrollmentRow enrollment(ResultSet row) throws SQLException {
        UUID courseId = row.getObject("course_id", UUID.class);
        Instant enrolledAt = fromColumn(row, "enrolled_at");
        // Las dos columnas de la pausa van juntas (CHECK enrollments_pause_pair).
        Boolean paused = row.getObject("paused", Boolean.class);
        Optional<EnrollmentPause> pause = optionalFromColumn(row, "paused_updated_at")
                .map(updatedAt -> new EnrollmentPause(paused, updatedAt));
        return new EnrollmentRow(courseId, enrolledAt, pause);
    }

    static ModuleRow module(ResultSet row) throws SQLException {
        return new ModuleRow(row.getObject("course_id", UUID.class),
                new MasteredModule(row.getString("module_id"), fromColumn(row, "mastered_at")));
    }

    /**
     * Función pura: cada módulo y cada recordatorio van con su inscripción; una inscripción sin módulos sale
     * con la lista vacía. Conserva el orden de las inscripciones y el de los módulos de cada una.
     */
    static List<Enrollment> assemble(List<EnrollmentRow> enrollments, List<ModuleRow> modules,
            List<ReminderRow> reminders) {
        Map<UUID, List<MasteredModule>> byCourse = new LinkedHashMap<>();
        for (ModuleRow row : modules) {
            byCourse.computeIfAbsent(row.courseId(), id -> new ArrayList<>()).add(row.module());
        }
        Map<UUID, CourseReminderSnapshot> reminderByCourse = reminders.stream()
                .collect(Collectors.toMap(ReminderRow::courseId, ReminderRow::reminder));
        return enrollments.stream()
                .map(e -> new Enrollment(e.courseId(), e.enrolledAt(), byCourse.getOrDefault(e.courseId(), List.of()),
                        e.pause(), Optional.ofNullable(reminderByCourse.get(e.courseId()))))
                .toList();
    }
}
