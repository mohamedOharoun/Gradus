package es.ulpgc.pamn.dominio.backend.domain.progress;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.domain.progress.ReminderDraftBuilder.aReminder;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertSuccess;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ProgressMergeReminderTest {

    private static final UUID COURSE = UUID.fromString("0b8f6d2e-0000-4000-8000-00000000000a");
    private static final Instant T1 = Instant.parse("2026-11-20T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-11-21T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-11-24T12:00:00Z");

    private static final Optional<CourseReminderSnapshot> NONE = Optional.empty();

    private static Optional<CourseReminderSnapshot> reminder(ReminderDraftBuilder builder) {
        return Optional.of(assertSuccess(CourseReminderSnapshot.from(builder.draft(), NOW)));
    }

    private static Enrollment enrollment(Optional<CourseReminderSnapshot> reminder) {
        return new Enrollment(COURSE, T1, List.of(), Optional.empty(), reminder);
    }

    private static Optional<CourseReminderSnapshot> merge(
            Optional<CourseReminderSnapshot> a, Optional<CourseReminderSnapshot> b) {
        return ProgressMerge.merge(List.of(enrollment(a)), List.of(enrollment(b))).get(0).reminder();
    }

    private static void assertWins(
            Optional<CourseReminderSnapshot> winner, Optional<CourseReminderSnapshot> loser) {
        assertEquals(winner, merge(winner, loser));
        assertEquals(winner, merge(loser, winner));
    }

    @Test
    void theNewerChangeWinsAsAWholeAndTheOlderLoses() {
        assertWins(reminder(aReminder().updatedAt(T2).repetitions(0).enabled(false).intervalDays(1)),
                reminder(aReminder().updatedAt(T1).repetitions(9).intervalDays(30)));
    }

    @Test
    void noReminderLosesAgainstAnyReminder() {
        assertWins(reminder(aReminder()), NONE);
        assertEquals(NONE, merge(NONE, NONE));
    }

    @Test
    void aTieOnDateIsWonByMoreReviewsAndThenByEnabled() {
        assertWins(reminder(aReminder().repetitions(1).lapses(2).enabled(false)),
                reminder(aReminder().repetitions(2).lapses(0).enabled(true)));
        assertWins(reminder(aReminder().enabled(true).intervalDays(1)),
                reminder(aReminder().enabled(false).intervalDays(30)));
    }

    @Test
    void theReviewSumDoesNotOverflow() {
        assertWins(reminder(aReminder().repetitions(Integer.MAX_VALUE).lapses(1)),
                reminder(aReminder().repetitions(Integer.MAX_VALUE).lapses(0)));
    }

    @Test
    void aFullTieKeepsTheExistingOneSoItIsNotCommutative() {
        Optional<CourseReminderSnapshot> first = reminder(aReminder().intervalDays(1));
        Optional<CourseReminderSnapshot> second = reminder(aReminder().intervalDays(30));

        assertEquals(first, merge(first, second));
        assertEquals(second, merge(second, first));
    }

    @Test
    void isIdempotent() {
        assertEquals(reminder(aReminder()), merge(reminder(aReminder()), reminder(aReminder())));
    }

    @Test
    void duplicatesInTheSameRequestAreMerged() {
        List<Enrollment> result = ProgressMerge.merge(List.of(), List.of(
                enrollment(reminder(aReminder().updatedAt(T1))), enrollment(reminder(aReminder().updatedAt(T2))),
                enrollment(NONE)));

        assertEquals(List.of(enrollment(reminder(aReminder().updatedAt(T2)))), result);
    }
}
