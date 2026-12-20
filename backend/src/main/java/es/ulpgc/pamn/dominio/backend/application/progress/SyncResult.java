package es.ulpgc.pamn.dominio.backend.application.progress;

import es.ulpgc.pamn.dominio.backend.domain.progress.Enrollment;
import es.ulpgc.pamn.dominio.backend.domain.progress.ReminderSettings;
import es.ulpgc.pamn.dominio.backend.domain.progress.SkippedEntry;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Resultado de sincronizar: todo el progreso del usuario tras fusionar (inscripciones y preferencias globales
 * de recordatorios), y lo enviado que no se guardó (primero lo omitido al validar, después los cursos
 * inexistentes, cada grupo en orden de petición).
 */
public record SyncResult(List<Enrollment> enrollments, Optional<ReminderSettings> reminderSettings,
        List<SkippedEntry> skipped) {

    public SyncResult {
        enrollments = List.copyOf(enrollments);
        Objects.requireNonNull(reminderSettings, "reminderSettings");
        skipped = List.copyOf(skipped);
    }

    public SyncResult(List<Enrollment> enrollments, List<SkippedEntry> skipped) {
        this(enrollments, Optional.empty(), skipped);
    }
}
