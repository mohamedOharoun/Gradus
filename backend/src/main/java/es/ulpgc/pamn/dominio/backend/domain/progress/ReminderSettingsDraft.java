package es.ulpgc.pamn.dominio.backend.domain.progress;

import java.time.Instant;
import java.util.Objects;

/** Borrador de las preferencias de recordatorios tal como llegan en el JSON, antes de validar sus rangos. */
public record ReminderSettingsDraft(String algorithm, int hour, int minute, Instant updatedAt) {

    public ReminderSettingsDraft {
        Objects.requireNonNull(algorithm, "algorithm");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }
}
