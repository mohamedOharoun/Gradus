package es.ulpgc.pamn.dominio.backend.domain.progress;

import java.time.Instant;
import java.util.Objects;

/** Una pausa tal como llega en la petición: la fecha aún no está recortada. */
public record EnrollmentPauseDraft(boolean paused, Instant updatedAt) {

    public EnrollmentPauseDraft {
        Objects.requireNonNull(updatedAt, "updatedAt");
    }
}
