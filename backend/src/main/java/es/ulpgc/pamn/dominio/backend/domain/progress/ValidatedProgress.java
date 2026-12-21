package es.ulpgc.pamn.dominio.backend.domain.progress;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Resultado de validar una petición: lo que se puede guardar y lo que se omite, en orden de petición. */
public record ValidatedProgress(List<Enrollment> valid, List<SkippedEntry> skipped,
        Optional<ReminderSettings> reminderSettings) {

    public ValidatedProgress {
        valid = List.copyOf(valid);
        skipped = List.copyOf(skipped);
        Objects.requireNonNull(reminderSettings, "reminderSettings");
    }

    public ValidatedProgress(List<Enrollment> valid, List<SkippedEntry> skipped) {
        this(valid, skipped, Optional.empty());
    }
}
