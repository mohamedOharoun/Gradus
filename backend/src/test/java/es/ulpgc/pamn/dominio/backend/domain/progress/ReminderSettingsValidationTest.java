package es.ulpgc.pamn.dominio.backend.domain.progress;

import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertFailure;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertSuccess;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReminderSettingsValidationTest {

    private static final Instant NOW = Instant.parse("2026-11-24T12:00:00.987654321Z");
    private static final Instant NOW_MICROS = Instant.parse("2026-11-24T12:00:00.987654Z");
    private static final Instant PAST = Instant.parse("2026-11-24T10:00:00Z");
    private static final Instant FUTURE = Instant.parse("2027-01-01T00:00:00Z");
    private static final String COURSE = "0b8f6d2e-0000-4000-8000-000000000001";

    @ParameterizedTest
    @ValueSource(strings = {"UNKNOWN", "sm2", "leitner", "fsrs", "", "  ", "SM-2"})
    void rejectsInvalidAlgorithm(String algorithm) {
        List<ValidationError> errors = assertFailure(ReminderSettings.from(
                new ReminderSettingsDraft(algorithm, 9, 0, PAST), NOW));

        assertEquals(1, errors.size());
        assertEquals("body", errors.get(0).field());
        assertEquals(ErrorCode.MALFORMED_BODY, errors.get(0).code());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 24, -100, 99})
    void rejectsHourOutOfRange(int hour) {
        List<ValidationError> errors = assertFailure(ReminderSettings.from(
                new ReminderSettingsDraft("SM2", hour, 0, PAST), NOW));

        assertEquals(1, errors.size());
        assertEquals(ErrorCode.MALFORMED_BODY, errors.get(0).code());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 60, -50, 120})
    void rejectsMinuteOutOfRange(int minute) {
        List<ValidationError> errors = assertFailure(ReminderSettings.from(
                new ReminderSettingsDraft("SM2", 9, minute, PAST), NOW));

        assertEquals(1, errors.size());
        assertEquals(ErrorCode.MALFORMED_BODY, errors.get(0).code());
    }

    @Test
    void acceptsValidAlgorithmsAndBoundaryTimes() {
        ReminderSettings min = assertSuccess(ReminderSettings.from(
                new ReminderSettingsDraft("SM2", 0, 0, PAST), NOW));
        ReminderSettings mid = assertSuccess(ReminderSettings.from(
                new ReminderSettingsDraft("LEITNER", 12, 30, PAST), NOW));
        ReminderSettings max = assertSuccess(ReminderSettings.from(
                new ReminderSettingsDraft("FSRS", 23, 59, PAST), NOW));

        assertEquals(new ReminderSettings(ReminderAlgorithm.SM2, 0, 0, PAST), min);
        assertEquals(new ReminderSettings(ReminderAlgorithm.LEITNER, 12, 30, PAST), mid);
        assertEquals(new ReminderSettings(ReminderAlgorithm.FSRS, 23, 59, PAST), max);
    }

    @Test
    void clampsFutureUpdatedAtToNowAndTruncatesToMicros() {
        ReminderSettings result = assertSuccess(ReminderSettings.from(
                new ReminderSettingsDraft("FSRS", 20, 15, FUTURE), NOW));

        assertEquals(NOW_MICROS, result.updatedAt());
    }

    @Test
    void truncatesPastUpdatedAtToMicros() {
        Instant withNanos = Instant.parse("2026-11-24T10:00:00.123456789Z");

        ReminderSettings result = assertSuccess(ReminderSettings.from(
                new ReminderSettingsDraft("SM2", 9, 0, withNanos), NOW));

        assertEquals(Instant.parse("2026-11-24T10:00:00.123456Z"), result.updatedAt());
    }

    @Test
    void invalidReminderSettingsFailsWholeProgressValidationAndNeverSkips() {
        EnrollmentDraft validEnrollment = new EnrollmentDraft(
                COURSE, PAST, List.of(), Optional.empty(), Optional.empty());
        ReminderSettingsDraft invalidSettings = new ReminderSettingsDraft("XYZ", 24, 60, PAST);

        List<ValidationError> errors = assertFailure(ProgressValidation.validate(
                List.of(validEnrollment), Optional.of(invalidSettings), NOW));

        assertEquals(3, errors.size());
        assertTrue(errors.stream().allMatch(e -> e.code() == ErrorCode.MALFORMED_BODY));
    }

    @Test
    void progressValidationAcceptsEmptyEnrollmentsWithValidReminderSettings() {
        ReminderSettingsDraft draft = new ReminderSettingsDraft("LEITNER", 8, 45, PAST);

        ValidatedProgress validated = assertSuccess(ProgressValidation.validate(
                List.of(), Optional.of(draft), NOW));

        assertEquals(List.of(), validated.valid());
        assertEquals(List.of(), validated.skipped());
        assertEquals(Optional.of(new ReminderSettings(ReminderAlgorithm.LEITNER, 8, 45, PAST)),
                validated.reminderSettings());
    }

    @Test
    void constructorEnforcesInvariants() {
        assertThrows(NullPointerException.class, () -> new ReminderSettings(null, 9, 0, PAST));
        assertThrows(NullPointerException.class, () -> new ReminderSettings(ReminderAlgorithm.SM2, 9, 0, null));
        assertThrows(IllegalArgumentException.class, () -> new ReminderSettings(ReminderAlgorithm.SM2, -1, 0, PAST));
        assertThrows(IllegalArgumentException.class, () -> new ReminderSettings(ReminderAlgorithm.SM2, 24, 0, PAST));
        assertThrows(IllegalArgumentException.class, () -> new ReminderSettings(ReminderAlgorithm.SM2, 9, -1, PAST));
        assertThrows(IllegalArgumentException.class, () -> new ReminderSettings(ReminderAlgorithm.SM2, 9, 60, PAST));
    }
}
