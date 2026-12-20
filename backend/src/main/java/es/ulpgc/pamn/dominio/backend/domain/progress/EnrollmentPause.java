package es.ulpgc.pamn.dominio.backend.domain.progress;

import java.time.Instant;
import java.util.Objects;

/** Si el alumno tiene un curso en pausa, y cuándo lo cambió por última vez. Ya validada. */
public record EnrollmentPause(boolean paused, Instant updatedAt) {

    public EnrollmentPause {
        Objects.requireNonNull(updatedAt, "updatedAt");
    }

    /** No puede fallar: solo aplica la regla de las fechas pasadas. */
    public static EnrollmentPause from(EnrollmentPauseDraft draft, Instant now) {
        return new EnrollmentPause(draft.paused(), ProgressValidation.pastDate(draft.updatedAt(), now));
    }
}
