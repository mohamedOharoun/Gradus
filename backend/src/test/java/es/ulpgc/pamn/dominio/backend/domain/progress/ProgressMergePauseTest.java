package es.ulpgc.pamn.dominio.backend.domain.progress;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProgressMergePauseTest {

    private static final UUID COURSE = UUID.fromString("0b8f6d2e-0000-4000-8000-00000000000a");
    private static final Instant T1 = Instant.parse("2026-11-24T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-11-24T11:00:00Z");

    private static final Optional<EnrollmentPause> NONE = Optional.empty();

    private static Optional<EnrollmentPause> pause(boolean paused, Instant updatedAt) {
        return Optional.of(new EnrollmentPause(paused, updatedAt));
    }

    private static Enrollment enrollment(Optional<EnrollmentPause> pause) {
        return new Enrollment(COURSE, T1, List.of(), pause, Optional.empty());
    }

    private static Optional<EnrollmentPause> merge(Optional<EnrollmentPause> a, Optional<EnrollmentPause> b) {
        return ProgressMerge.merge(List.of(enrollment(a)), List.of(enrollment(b))).get(0).pause();
    }

    private static void assertWins(Optional<EnrollmentPause> winner, Optional<EnrollmentPause> loser) {
        assertEquals(winner, merge(winner, loser));
        assertEquals(winner, merge(loser, winner));
    }

    @Test
    void theNewerChangeWinsAndTheOlderLoses() {
        assertWins(pause(false, T2), pause(true, T1));
        assertWins(pause(true, T2), pause(false, T1));
    }

    @Test
    void noPauseLosesAgainstAnyPause() {
        assertWins(pause(false, T1), NONE);
        assertEquals(NONE, merge(NONE, NONE));
    }

    @Test
    void anExactTieStaysPausedInBothOrders() {
        assertWins(pause(true, T1), pause(false, T1));
    }

    @Test
    void isIdempotent() {
        assertEquals(pause(true, T1), merge(pause(true, T1), pause(true, T1)));
    }

    @Test
    void duplicatesInTheSameRequestAreMerged() {
        List<Enrollment> result = ProgressMerge.merge(List.of(),
                List.of(enrollment(pause(true, T1)), enrollment(pause(false, T2)), enrollment(NONE)));

        assertEquals(List.of(enrollment(pause(false, T2))), result);
    }

    @Test
    void aSingleEnrollmentKeepsItsPause() {
        assertEquals(List.of(enrollment(pause(true, T1))),
                ProgressMerge.merge(List.of(), List.of(enrollment(pause(true, T1)))));
    }
}
