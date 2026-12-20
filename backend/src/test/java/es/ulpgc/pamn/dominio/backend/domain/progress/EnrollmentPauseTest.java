package es.ulpgc.pamn.dominio.backend.domain.progress;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnrollmentPauseTest {

    private static final Instant NOW = Instant.parse("2026-11-24T12:00:00Z");
    private static final Instant PAST = Instant.parse("2026-11-24T10:00:00Z");

    @Test
    void fromKeepsAPastDate() {
        assertEquals(new EnrollmentPause(true, PAST),
                EnrollmentPause.from(new EnrollmentPauseDraft(true, PAST), NOW));
    }

    @Test
    void fromClipsAFutureDateToNow() {
        assertEquals(new EnrollmentPause(false, NOW),
                EnrollmentPause.from(new EnrollmentPauseDraft(false, NOW.plusSeconds(60)), NOW));
    }

    @Test
    void fromTruncatesToMicroseconds() {
        assertEquals(new EnrollmentPause(true, PAST.plusNanos(123_456_000)),
                EnrollmentPause.from(new EnrollmentPauseDraft(true, PAST.plusNanos(123_456_789)), NOW));
    }

    @Test
    void requiresUpdatedAt() {
        assertThrows(NullPointerException.class, () -> new EnrollmentPause(true, null));
    }

    @Test
    void anEnrollmentRequiresPauseAndReminderToBePresentOrEmpty() {
        UUID course = UUID.randomUUID();

        assertThrows(NullPointerException.class,
                () -> new Enrollment(course, PAST, List.of(), null, Optional.empty()));
        assertThrows(NullPointerException.class,
                () -> new Enrollment(course, PAST, List.of(), Optional.empty(), null));
    }
}
