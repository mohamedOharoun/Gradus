package es.ulpgc.pamn.dominio.backend.domain.progress;

import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.Result;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static es.ulpgc.pamn.dominio.backend.domain.progress.ReminderDraftBuilder.NEXT_DUE;
import static es.ulpgc.pamn.dominio.backend.domain.progress.ReminderDraftBuilder.REVIEWED;
import static es.ulpgc.pamn.dominio.backend.domain.progress.ReminderDraftBuilder.aReminder;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertFailure;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertSuccess;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CourseReminderSnapshotTest {

    private static final Instant NOW = Instant.parse("2026-11-24T12:00:00Z");

    private static Result<CourseReminderSnapshot> from(ReminderDraftBuilder reminder) {
        return CourseReminderSnapshot.from(reminder.draft(), NOW);
    }

    private static void assertValid(ReminderDraftBuilder... reminders) {
        for (ReminderDraftBuilder reminder : reminders) {
            assertSuccess(from(reminder));
        }
    }

    private static void assertInvalid(ReminderDraftBuilder... reminders) {
        for (ReminderDraftBuilder reminder : reminders) {
            assertEquals(1, assertFailure(from(reminder)).size());
        }
    }

    @Test
    void aValidDraftKeepsItsValues() {
        CourseReminderSnapshot result = assertSuccess(from(aReminder().fsrs(4.2, 5.0)));

        assertEquals(new CourseReminderSnapshot(true, NEXT_DUE, Optional.of(REVIEWED), 1, 0, 6, 2.5, 1,
                Optional.of(new CourseReminderSnapshot.Fsrs(4.2, 5.0)), REVIEWED), result);
    }

    @Test
    void lastReviewedAtAndFsrsAreOptional() {
        CourseReminderSnapshot result = assertSuccess(from(aReminder().lastReviewedAt(null)));

        assertEquals(Optional.empty(), result.lastReviewedAt());
        assertEquals(Optional.empty(), result.fsrs());
    }

    @Test
    void countersCannotBeNegative() {
        assertValid(aReminder().repetitions(0).lapses(0));
        assertInvalid(aReminder().repetitions(-1), aReminder().lapses(-1));
    }

    @Test
    void intervalDaysLimits() {
        assertValid(aReminder().intervalDays(1), aReminder().intervalDays(36_500));
        assertInvalid(aReminder().intervalDays(0), aReminder().intervalDays(36_501));
    }

    @Test
    void easeFactorLimits() {
        assertValid(aReminder().easeFactor(1.3));
        assertInvalid(aReminder().easeFactor(1.29), aReminder().easeFactor(Double.NaN),
                aReminder().easeFactor(Double.POSITIVE_INFINITY), aReminder().easeFactor(Double.NEGATIVE_INFINITY));
    }

    @Test
    void leitnerBoxLimits() {
        assertValid(aReminder().leitnerBox(0), aReminder().leitnerBox(4));
        assertInvalid(aReminder().leitnerBox(-1), aReminder().leitnerBox(5));
    }

    @Test
    void fsrsStabilityLimits() {
        assertValid(aReminder().fsrs(0.01, 5.0), aReminder().fsrs(36_500.0, 5.0));
        assertInvalid(aReminder().fsrs(0.009, 5.0), aReminder().fsrs(36_500.01, 5.0), aReminder().fsrs(Double.NaN, 5.0),
                aReminder().fsrs(Double.POSITIVE_INFINITY, 5.0), aReminder().fsrs(Double.NEGATIVE_INFINITY, 5.0));
    }

    @Test
    void fsrsDifficultyLimits() {
        assertValid(aReminder().fsrs(1.0, 1.0), aReminder().fsrs(1.0, 10.0));
        assertInvalid(aReminder().fsrs(1.0, 0.9), aReminder().fsrs(1.0, 10.1), aReminder().fsrs(1.0, Double.NaN),
                aReminder().fsrs(1.0, Double.POSITIVE_INFINITY), aReminder().fsrs(1.0, Double.NEGATIVE_INFINITY));
    }

    @Test
    void partialFsrsGivesFailure() {
        assertInvalid(aReminder().fsrs(4.2, null), aReminder().fsrs(null, 5.0));
    }

    @Test
    void nextDueAtOutOfYearRangeGivesFailure() {
        assertValid(aReminder().nextDueAt(Instant.parse("0001-01-01T00:00:00Z")),
                aReminder().nextDueAt(Instant.parse("9999-12-31T23:59:59.999999999Z")));
        assertInvalid(aReminder().nextDueAt(Instant.parse("0000-12-31T23:59:59Z")),
                aReminder().nextDueAt(Instant.parse("+10000-01-01T00:00:00Z")));
    }

    @Test
    void theErrorsAreAccumulatedAsMalformedBody() {
        List<ValidationError> errors = assertFailure(from(aReminder().repetitions(-1).leitnerBox(9)));

        assertEquals(List.of("body", "body"), errors.stream().map(ValidationError::field).toList());
        assertEquals(List.of(ErrorCode.MALFORMED_BODY, ErrorCode.MALFORMED_BODY),
                errors.stream().map(ValidationError::code).toList());
    }

    @Test
    void theConstructorRejectsBrokenInvariants() {
        assertThrows(IllegalArgumentException.class, () -> new CourseReminderSnapshot(true, NEXT_DUE,
                Optional.empty(), -1, 0, 6, 2.5, 1, Optional.empty(), REVIEWED));
    }
}
