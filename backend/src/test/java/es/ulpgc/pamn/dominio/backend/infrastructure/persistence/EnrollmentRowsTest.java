package es.ulpgc.pamn.dominio.backend.infrastructure.persistence;

import es.ulpgc.pamn.dominio.backend.domain.progress.CourseReminderSnapshot;
import es.ulpgc.pamn.dominio.backend.domain.progress.Enrollment;
import es.ulpgc.pamn.dominio.backend.domain.progress.EnrollmentPause;
import es.ulpgc.pamn.dominio.backend.domain.progress.MasteredModule;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.EnrollmentRows.EnrollmentRow;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.EnrollmentRows.ModuleRow;
import es.ulpgc.pamn.dominio.backend.infrastructure.persistence.EnrollmentRows.ReminderRow;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnrollmentRowsTest {

    private static final UUID C1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID C2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Instant T1 = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-02-01T00:00:00Z");
    private static final Instant T3 = Instant.parse("2026-03-01T00:00:00Z");

    private static ModuleRow module(UUID courseId, String moduleId, Instant at) {
        return new ModuleRow(courseId, new MasteredModule(moduleId, at));
    }

    private static EnrollmentRow enrollmentRow(UUID courseId, Instant enrolledAt) {
        return new EnrollmentRow(courseId, enrolledAt, Optional.empty());
    }

    /** {@code Map.of} no admite {@code null}, y aquí un {@code null} es un {@code NULL} de SQL. */
    private static Map<String, Object> columns(Object... pairs) {
        Map<String, Object> columns = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            columns.put((String) pairs[i], pairs[i + 1]);
        }
        return columns;
    }

    private static OffsetDateTime at(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    @Test
    void anEnrollmentRowWithNullPauseColumnsHasNoPause() throws SQLException {
        EnrollmentRow row = EnrollmentRows.enrollment(FakeRow.of(columns(
                "course_id", C1, "enrolled_at", at(T1), "paused", null, "paused_updated_at", null)));

        assertEquals(enrollmentRow(C1, T1), row);
    }

    @Test
    void anEnrollmentRowReadsItsPause() throws SQLException {
        EnrollmentRow row = EnrollmentRows.enrollment(FakeRow.of(columns(
                "course_id", C1, "enrolled_at", at(T1), "paused", false, "paused_updated_at", at(T2))));

        assertEquals(new EnrollmentRow(C1, T1, Optional.of(new EnrollmentPause(false, T2))), row);
    }

    @Test
    void aReminderRowReadsEveryColumn() throws SQLException {
        ReminderRow row = CourseReminderSql.row(FakeRow.of(columns(
                "course_id", C1, "enabled", true, "next_due_at", at(T3), "last_reviewed_at", at(T1),
                "repetitions", 3, "lapses", 1, "interval_days", 6, "ease_factor", 2.5, "leitner_box", 2,
                "fsrs_stability", 4.2, "fsrs_difficulty", 5.0, "updated_at", at(T2))));

        assertEquals(new ReminderRow(C1, new CourseReminderSnapshot(true, T3, Optional.of(T1), 3, 1, 6, 2.5, 2,
                Optional.of(new CourseReminderSnapshot.Fsrs(4.2, 5.0)), T2)), row);
    }

    @Test
    void aReminderRowWithNullColumnsHasNoLastReviewNorFsrs() throws SQLException {
        ReminderRow row = CourseReminderSql.row(FakeRow.of(columns(
                "course_id", C1, "enabled", false, "next_due_at", at(T3), "last_reviewed_at", null,
                "repetitions", 0, "lapses", 0, "interval_days", 1, "ease_factor", 1.3, "leitner_box", 0,
                "fsrs_stability", null, "fsrs_difficulty", null, "updated_at", at(T2))));

        assertEquals(new ReminderRow(C1, new CourseReminderSnapshot(false, T3, Optional.empty(), 0, 0, 1, 1.3, 0,
                Optional.empty(), T2)), row);
    }

    @Test
    void eachEnrollmentGetsItsOwnPauseAndReminder() {
        EnrollmentPause pause = new EnrollmentPause(true, T2);
        CourseReminderSnapshot reminder = new CourseReminderSnapshot(
                true, T3, Optional.empty(), 0, 0, 1, 2.5, 0, Optional.empty(), T2);

        List<Enrollment> result = EnrollmentRows.assemble(
                List.of(new EnrollmentRow(C1, T1, Optional.of(pause)), enrollmentRow(C2, T1)),
                List.of(), List.of(new ReminderRow(C2, reminder)));

        assertEquals(List.of(
                new Enrollment(C1, T1, List.of(), Optional.of(pause), Optional.empty()),
                new Enrollment(C2, T1, List.of(), Optional.empty(), Optional.of(reminder))), result);
    }

    @Test
    void eachModuleGoesWithItsEnrollment() {
        List<Enrollment> result = EnrollmentRows.assemble(
                List.of(enrollmentRow(C1, T1), enrollmentRow(C2, T2)),
                List.of(module(C1, "a", T3), module(C2, "b", T3), module(C1, "c", T3)), List.of());

        assertEquals(List.of(
                new Enrollment(C1, T1, List.of(new MasteredModule("a", T3), new MasteredModule("c", T3)),
                        Optional.empty(), Optional.empty()),
                new Enrollment(C2, T2, List.of(new MasteredModule("b", T3)),
                        Optional.empty(), Optional.empty())), result);
    }

    @Test
    void anEnrollmentWithoutModulesHasAnEmptyList() {
        List<Enrollment> result = EnrollmentRows.assemble(
                List.of(enrollmentRow(C1, T1), enrollmentRow(C2, T2)),
                List.of(module(C2, "b", T3)), List.of());

        assertTrue(result.get(0).mastered().isEmpty());
        assertEquals(1, result.get(1).mastered().size());
    }

    @Test
    void theOrderOfTheEnrollmentsIsKept() {
        List<Enrollment> result = EnrollmentRows.assemble(
                List.of(enrollmentRow(C2, T1), enrollmentRow(C1, T2)), List.of(), List.of());

        assertEquals(List.of(C2, C1), result.stream().map(Enrollment::courseId).toList());
    }

    @Test
    void theOrderOfTheModulesOfEachEnrollmentIsKept() {
        List<Enrollment> result = EnrollmentRows.assemble(
                List.of(enrollmentRow(C1, T1)),
                List.of(module(C1, "z", T2), module(C1, "a", T2), module(C1, "m", T2)), List.of());

        assertEquals(List.of("z", "a", "m"),
                result.get(0).mastered().stream().map(MasteredModule::moduleId).toList());
    }

    @Test
    void withoutRowsTheResultIsAnEmptyList() {
        assertTrue(EnrollmentRows.assemble(List.of(), List.of(), List.of()).isEmpty());
    }
}
