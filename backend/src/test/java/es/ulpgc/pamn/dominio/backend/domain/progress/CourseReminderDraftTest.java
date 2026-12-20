package es.ulpgc.pamn.dominio.backend.domain.progress;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static es.ulpgc.pamn.dominio.backend.domain.progress.ReminderDraftBuilder.NEXT_DUE;
import static es.ulpgc.pamn.dominio.backend.domain.progress.ReminderDraftBuilder.REVIEWED;
import static es.ulpgc.pamn.dominio.backend.domain.progress.ReminderDraftBuilder.aReminder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CourseReminderDraftTest {

    @Test
    void doesNotValidateTheValuesThatArrive() {
        assertEquals(-1, aReminder().repetitions(-1).draft().repetitions());
    }

    @Test
    void requiresEveryReference() {
        assertThrows(NullPointerException.class, () -> new CourseReminderDraft(true, null, Optional.empty(),
                0, 0, 1, 2.5, 0, Optional.empty(), Optional.empty(), REVIEWED));
        assertThrows(NullPointerException.class, () -> new CourseReminderDraft(true, NEXT_DUE, null,
                0, 0, 1, 2.5, 0, Optional.empty(), Optional.empty(), REVIEWED));
        assertThrows(NullPointerException.class, () -> new CourseReminderDraft(true, NEXT_DUE, Optional.empty(),
                0, 0, 1, 2.5, 0, null, Optional.empty(), REVIEWED));
        assertThrows(NullPointerException.class, () -> new CourseReminderDraft(true, NEXT_DUE, Optional.empty(),
                0, 0, 1, 2.5, 0, Optional.empty(), null, REVIEWED));
        assertThrows(NullPointerException.class, () -> new CourseReminderDraft(true, NEXT_DUE, Optional.empty(),
                0, 0, 1, 2.5, 0, Optional.empty(), Optional.empty(), null));
    }
}
