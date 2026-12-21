package es.ulpgc.pamn.dominio.backend.application.progress;

import es.ulpgc.pamn.dominio.backend.domain.progress.Enrollment;
import es.ulpgc.pamn.dominio.backend.domain.progress.ReminderSettings;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de salida: dónde se guarda el progreso de cada usuario. La aplicación no sabe si es PostgreSQL
 * o memoria. La sincronización ({@link #mergeAll}) nunca borra nada: el progreso crece al fusionar y la pausa,
 * el recordatorio y las preferencias globales solo se sustituyen por un cambio más reciente; la baja explícita
 * de un curso se hace con {@link #delete}.
 */
public interface EnrollmentRepository {

    /** Foto atómica del progreso de un usuario: inscripciones y preferencias globales de recordatorios. */
    record ProgressSnapshot(List<Enrollment> enrollments, Optional<ReminderSettings> reminderSettings) {

        public ProgressSnapshot {
            enrollments = List.copyOf(enrollments);
            Objects.requireNonNull(reminderSettings, "reminderSettings");
        }
    }

    /**
     * Fusiona las inscripciones y, si vienen, las preferencias globales de recordatorios con lo guardado del
     * usuario en una única transacción atómica (reglas 1, 3, 11, 12 y 13 de {@code api-progreso.md}).
     * Un {@code reminderSettings} vacío nunca escribe ni borra lo guardado.
     */
    void mergeAll(UUID userId, List<Enrollment> enrollments, Optional<ReminderSettings> reminderSettings);

    /** Atajo sin preferencias de recordatorios entrantes. */
    default void mergeAll(UUID userId, List<Enrollment> enrollments) {
        mergeAll(userId, enrollments, Optional.empty());
    }

    /** Todo el progreso del usuario en una lectura atómica: inscripciones y preferencias de recordatorios. */
    ProgressSnapshot findProgress(UUID userId);

    /** Todas las inscripciones del usuario; vacío si no tiene ninguna. */
    default List<Enrollment> findAll(UUID userId) {
        return findProgress(userId).enrollments();
    }

    /**
     * Elimina la inscripción del usuario en el curso indicado, con su pausa, y en cascada todos sus módulos
     * dominados y su recordatorio.
     * Es idempotente: si el usuario no estaba inscrito en ese curso, no hace nada y no lanza error.
     */
    void delete(UUID userId, UUID courseId);

    /**
     * Si el usuario está inscrito en el curso. Es una consulta de existencia: no trae las inscripciones ni
     * los módulos dominados.
     */
    boolean isEnrolled(UUID userId, UUID courseId);
}
