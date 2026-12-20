package es.ulpgc.pamn.dominio.backend.domain.progress;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;

class EnrollmentPauseDraftTest {

    private static final Instant PAST = Instant.parse("2026-11-24T10:00:00Z");

    @Test
    void requiresUpdatedAt() {
        assertThrows(NullPointerException.class, () -> new EnrollmentPauseDraft(true, null));
    }

    @Test
    void anEnrollmentDraftRequiresPauseAndReminderToBePresentOrEmpty() {
        assertThrows(NullPointerException.class,
                () -> new EnrollmentDraft("c", PAST, List.of(), null, Optional.empty()));
        assertThrows(NullPointerException.class,
                () -> new EnrollmentDraft("c", PAST, List.of(), Optional.empty(), null));
    }
}
