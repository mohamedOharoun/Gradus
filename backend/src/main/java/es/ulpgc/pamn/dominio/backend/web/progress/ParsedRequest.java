package es.ulpgc.pamn.dominio.backend.web.progress;

import es.ulpgc.pamn.dominio.backend.domain.progress.EnrollmentDraft;
import es.ulpgc.pamn.dominio.backend.domain.progress.ReminderSettingsDraft;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Resultado de leer el cuerpo de {@code POST /api/progress/sync}: o los borradores (ya con todos sus campos
 * presentes y las fechas parseadas) o «no tiene la forma del contrato» (respuesta 400).
 */
public sealed interface ParsedRequest {

    record Parsed(List<EnrollmentDraft> enrollments, Optional<ReminderSettingsDraft> reminderSettings)
            implements ParsedRequest {

        public Parsed {
            enrollments = List.copyOf(enrollments);
            Objects.requireNonNull(reminderSettings, "reminderSettings");
        }

        public Parsed(List<EnrollmentDraft> enrollments) {
            this(enrollments, Optional.empty());
        }
    }

    record Malformed() implements ParsedRequest {
    }
}
