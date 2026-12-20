package es.ulpgc.pamn.dominio.backend.domain.progress;

import es.ulpgc.pamn.dominio.backend.domain.validation.Result;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static es.ulpgc.pamn.dominio.backend.domain.progress.ReminderDraftBuilder.aReminder;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertFailure;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertSuccess;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ProgressValidationReminderTest {

    private static final Instant NOW = Instant.parse("2026-11-24T12:00:00Z");
    private static final Instant PAST = Instant.parse("2026-11-24T10:00:00.123456789Z");
    private static final Instant FUTURE = Instant.parse("2027-01-01T00:00:00Z");
    private static final String COURSE = "0b8f6d2e-0000-4000-8000-000000000001";

    private static EnrollmentDraft draft(String courseId, Instant date, ReminderDraftBuilder reminder) {
        return new EnrollmentDraft(courseId, date, List.of(new MasteredModuleDraft("bfs", date)),
                Optional.of(new EnrollmentPauseDraft(true, date)), Optional.of(reminder.draft()));
    }

    private static Result<ValidatedProgress> validate(EnrollmentDraft... drafts) {
        return ProgressValidation.validate(List.of(drafts), NOW);
    }

    private static Enrollment onlyEnrollment(Instant date, ReminderDraftBuilder reminder) {
        return assertSuccess(validate(draft(COURSE, date, reminder))).valid().get(0);
    }

    @Test
    void clipsPastDates() {
        Enrollment result = onlyEnrollment(FUTURE, aReminder().lastReviewedAt(FUTURE).updatedAt(FUTURE));
        CourseReminderSnapshot reminder = result.reminder().orElseThrow();

        assertEquals(NOW, result.enrolledAt());
        assertEquals(NOW, result.mastered().get(0).masteredAt());
        assertEquals(NOW, result.pause().orElseThrow().updatedAt());
        assertEquals(Optional.of(NOW), reminder.lastReviewedAt());
        assertEquals(NOW, reminder.updatedAt());
    }

    @Test
    void truncatesToMicros() {
        // Con 999 ns de sobra, redondear subiría un microsegundo.
        EnrollmentDraft precise = new EnrollmentDraft(COURSE, Instant.parse("2026-11-24T10:00:00.000001999Z"),
                List.of(new MasteredModuleDraft("bfs", Instant.parse("2026-11-24T10:00:00.000002999Z"))),
                Optional.of(new EnrollmentPauseDraft(true, Instant.parse("2026-11-24T10:00:00.000003999Z"))),
                Optional.of(aReminder()
                        .lastReviewedAt(Instant.parse("2026-11-24T10:00:00.000004999Z"))
                        .updatedAt(Instant.parse("2026-11-24T10:00:00.000005999Z"))
                        .draft()));

        Enrollment result = assertSuccess(validate(precise)).valid().get(0);
        CourseReminderSnapshot reminder = result.reminder().orElseThrow();

        assertEquals(Instant.parse("2026-11-24T10:00:00.000001Z"), result.enrolledAt());
        assertEquals(Instant.parse("2026-11-24T10:00:00.000002Z"), result.mastered().get(0).masteredAt());
        assertEquals(Instant.parse("2026-11-24T10:00:00.000003Z"), result.pause().orElseThrow().updatedAt());
        assertEquals(Optional.of(Instant.parse("2026-11-24T10:00:00.000004Z")), reminder.lastReviewedAt());
        assertEquals(Instant.parse("2026-11-24T10:00:00.000005Z"), reminder.updatedAt());
    }

    @Test
    void aClippedDateIsTruncatedSoItNeverEndsUpInTheFuture() {
        Instant now = Instant.parse("2026-11-24T12:00:00.123456999Z");
        Instant truncatedNow = Instant.parse("2026-11-24T12:00:00.123456Z");

        Enrollment result = assertSuccess(ProgressValidation.validate(List.of(
                draft(COURSE, FUTURE, aReminder().lastReviewedAt(FUTURE).updatedAt(FUTURE))), now)).valid().get(0);
        CourseReminderSnapshot reminder = result.reminder().orElseThrow();

        assertEquals(truncatedNow, result.enrolledAt());
        assertEquals(truncatedNow, result.mastered().get(0).masteredAt());
        assertEquals(truncatedNow, result.pause().orElseThrow().updatedAt());
        assertEquals(Optional.of(truncatedNow), reminder.lastReviewedAt());
        assertEquals(truncatedNow, reminder.updatedAt());
    }

    @Test
    void keepsAFutureNextDueAt() {
        Enrollment result = onlyEnrollment(PAST, aReminder().nextDueAt(FUTURE));

        assertEquals(FUTURE, result.reminder().orElseThrow().nextDueAt());
    }

    @Test
    void truncatesNextDueAtToMicros() {
        Enrollment result = onlyEnrollment(PAST,
                aReminder().nextDueAt(Instant.parse("9999-12-31T23:59:59.999999999Z")));

        assertEquals(Instant.parse("9999-12-31T23:59:59.999999Z"), result.reminder().orElseThrow().nextDueAt());
    }

    @Test
    void invalidReminderGivesFailureEvenIfCourseIsSkipped() {
        assertFailure(validate(draft("not-a-uuid", PAST, aReminder().repetitions(-1))));
    }

    @Test
    void theErrorsOfEveryEnrollmentAreAccumulated() {
        assertEquals(2, assertFailure(validate(
                draft(COURSE, PAST, aReminder().repetitions(-1)),
                draft(COURSE, PAST, aReminder()),
                draft(COURSE, PAST, aReminder().leitnerBox(9)))).size());
    }

    @Test
    void anEnrollmentWithoutPauseOrReminderStaysWithoutThem() {
        EnrollmentDraft bare = new EnrollmentDraft(COURSE, PAST, List.of(), Optional.empty(), Optional.empty());

        Enrollment result = assertSuccess(validate(bare)).valid().get(0);

        assertEquals(Optional.empty(), result.pause());
        assertEquals(Optional.empty(), result.reminder());
    }
}
