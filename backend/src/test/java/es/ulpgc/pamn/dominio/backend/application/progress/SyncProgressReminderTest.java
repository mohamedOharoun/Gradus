package es.ulpgc.pamn.dominio.backend.application.progress;

import es.ulpgc.pamn.dominio.backend.application.course.AdjustableClock;
import es.ulpgc.pamn.dominio.backend.domain.progress.EnrollmentDraft;
import es.ulpgc.pamn.dominio.backend.domain.progress.EnrollmentPauseDraft;
import es.ulpgc.pamn.dominio.backend.domain.progress.ReminderDraftBuilder;
import es.ulpgc.pamn.dominio.backend.domain.progress.SkippedEntry;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.ANA;
import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.EARLY;
import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.GRAPHS;
import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.MISSING;
import static es.ulpgc.pamn.dominio.backend.application.progress.ProgressTestData.NOW;
import static es.ulpgc.pamn.dominio.backend.domain.progress.ReminderDraftBuilder.aReminder;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertFailure;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertSuccess;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@link SyncProgress}: pausa y recordatorio de cada inscripción. */
class SyncProgressReminderTest {

    private final InMemoryEnrollmentRepository repository = new InMemoryEnrollmentRepository();
    private final FakeCourseExistence courses = new FakeCourseExistence(GRAPHS);
    private final SyncProgress syncProgress = new SyncProgress(repository, courses, new AdjustableClock(NOW));

    private static EnrollmentDraft draft(UUID courseId, ReminderDraftBuilder reminder) {
        return new EnrollmentDraft(courseId.toString(), EARLY, List.of(),
                Optional.of(new EnrollmentPauseDraft(true, EARLY)), Optional.of(reminder.draft()));
    }

    @Test
    void pauseAndReminderAreSavedAndReturned() {
        SyncResult result = assertSuccess(syncProgress.sync(ANA, List.of(draft(GRAPHS, aReminder()))));

        assertTrue(result.enrollments().get(0).pause().isPresent());
        assertTrue(result.enrollments().get(0).reminder().isPresent());
    }

    @Test
    void anUnknownCourseWithReminderIsSkipped() {
        SyncResult result = assertSuccess(syncProgress.sync(ANA, List.of(draft(MISSING, aReminder()))));

        assertEquals(List.of(SkippedEntry.enrollment(MISSING.toString(), ErrorCode.COURSE_NOT_FOUND)),
                result.skipped());
        assertTrue(repository.mergeCalls().isEmpty());
    }

    @Test
    void anInvalidReminderSavesAndAsksNothing() {
        assertFailure(syncProgress.sync(ANA,
                List.of(draft(GRAPHS, aReminder()), draft(MISSING, aReminder().intervalDays(0)))));

        assertTrue(repository.mergeCalls().isEmpty());
        assertEquals(0, repository.findAllCalls());
        assertTrue(courses.calls().isEmpty());
    }
}
