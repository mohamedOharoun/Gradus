package es.ulpgc.pamn.dominio.backend.domain.progress;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReminderSettingsMergeTest {

    private static final Instant T1 = Instant.parse("2026-11-20T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-11-21T10:00:00Z");
    private static final Optional<ReminderSettings> NONE = Optional.empty();

    private static Optional<ReminderSettings> settings(ReminderAlgorithm algorithm, int hour, int minute, Instant at) {
        return Optional.of(new ReminderSettings(algorithm, hour, minute, at));
    }

    @Test
    void newerUpdatedAtWinsOverOlder() {
        Optional<ReminderSettings> older = settings(ReminderAlgorithm.SM2, 23, 59, T1);
        Optional<ReminderSettings> newer = settings(ReminderAlgorithm.FSRS, 0, 0, T2);

        assertEquals(newer, ProgressMerge.mergeReminderSettings(older, newer));
    }

    @Test
    void olderUpdatedAtLosesToNewer() {
        Optional<ReminderSettings> newer = settings(ReminderAlgorithm.FSRS, 0, 0, T2);
        Optional<ReminderSettings> older = settings(ReminderAlgorithm.SM2, 23, 59, T1);

        assertEquals(newer, ProgressMerge.mergeReminderSettings(newer, older));
    }

    @Test
    void nullLosesInBothOrders() {
        Optional<ReminderSettings> value = settings(ReminderAlgorithm.LEITNER, 9, 30, T1);

        assertEquals(value, ProgressMerge.mergeReminderSettings(NONE, value));
        assertEquals(value, ProgressMerge.mergeReminderSettings(value, NONE));
    }

    @Test
    void nullAgainstNullReturnsNull() {
        assertEquals(NONE, ProgressMerge.mergeReminderSettings(NONE, NONE));
    }

    @Test
    void exactTieBreaksByAlgorithmNameLexicographically() {
        Optional<ReminderSettings> fsrs = settings(ReminderAlgorithm.FSRS, 23, 59, T1);
        Optional<ReminderSettings> leitner = settings(ReminderAlgorithm.LEITNER, 23, 59, T1);
        Optional<ReminderSettings> sm2 = settings(ReminderAlgorithm.SM2, 0, 0, T1);

        assertEquals(leitner, ProgressMerge.mergeReminderSettings(fsrs, leitner));
        assertEquals(leitner, ProgressMerge.mergeReminderSettings(leitner, fsrs));
        assertEquals(sm2, ProgressMerge.mergeReminderSettings(leitner, sm2));
        assertEquals(sm2, ProgressMerge.mergeReminderSettings(sm2, leitner));
    }

    @Test
    void exactTieWithSameAlgorithmBreaksByHourNumerically() {
        Optional<ReminderSettings> nine = settings(ReminderAlgorithm.SM2, 9, 59, T1);
        Optional<ReminderSettings> twenty = settings(ReminderAlgorithm.SM2, 20, 0, T1);

        assertEquals(twenty, ProgressMerge.mergeReminderSettings(nine, twenty));
        assertEquals(twenty, ProgressMerge.mergeReminderSettings(twenty, nine));
    }

    @Test
    void exactTieWithSameAlgorithmAndHourBreaksByMinuteNumerically() {
        Optional<ReminderSettings> five = settings(ReminderAlgorithm.FSRS, 10, 5, T1);
        Optional<ReminderSettings> fortyFive = settings(ReminderAlgorithm.FSRS, 10, 45, T1);

        assertEquals(fortyFive, ProgressMerge.mergeReminderSettings(five, fortyFive));
        assertEquals(fortyFive, ProgressMerge.mergeReminderSettings(fortyFive, five));
    }

    @Test
    void mergeIsCommutativeAcrossAllPairs() {
        List<Optional<ReminderSettings>> samples = List.of(
                NONE,
                settings(ReminderAlgorithm.FSRS, 9, 5, T1),
                settings(ReminderAlgorithm.FSRS, 9, 45, T1),
                settings(ReminderAlgorithm.FSRS, 20, 0, T1),
                settings(ReminderAlgorithm.LEITNER, 8, 0, T1),
                settings(ReminderAlgorithm.SM2, 0, 0, T1),
                settings(ReminderAlgorithm.FSRS, 0, 0, T2));

        for (Optional<ReminderSettings> a : samples) {
            for (Optional<ReminderSettings> b : samples) {
                assertEquals(
                        ProgressMerge.mergeReminderSettings(a, b),
                        ProgressMerge.mergeReminderSettings(b, a));
            }
        }
    }

    @Test
    void mergeIsIdempotent() {
        Optional<ReminderSettings> value = settings(ReminderAlgorithm.SM2, 9, 15, T1);

        assertEquals(value, ProgressMerge.mergeReminderSettings(value, value));
        assertEquals(NONE, ProgressMerge.mergeReminderSettings(NONE, NONE));
    }
}
