package es.ulpgc.pamn.dominio.backend.application.progress;

import es.ulpgc.pamn.dominio.backend.domain.progress.Enrollment;

import java.util.List;
import java.util.UUID;

/**
 * Puerto de salida: dónde se guarda el progreso de cada usuario. La aplicación no sabe si es PostgreSQL
 * o memoria. La sincronización ({@link #mergeAll}) nunca borra nada: el progreso crece al fusionar y la pausa
 * y el recordatorio solo se sustituyen por un cambio más reciente; la baja explícita de un curso se hace con
 * {@link #delete}.
 */
public interface EnrollmentRepository {

    /**
     * Fusiona las inscripciones con lo que ya había guardado de ese usuario: unión de cursos y módulos, y gana
     * la fecha más antigua; en la pausa y el recordatorio gana el cambio más reciente (reglas 11 y 12 de
     * {@code api-progreso.md}), y si no vienen se conserva lo guardado. Nunca borra inscripciones ni módulos
     * existentes. La fusión la hace el repositorio y de forma atómica (en PostgreSQL, {@code INSERT … ON
     * CONFLICT}): quien llama no lee, fusiona y guarda, porque dos móviles pueden sincronizar a la vez.
     */
    void mergeAll(UUID userId, List<Enrollment> enrollments);

    /** Todo el progreso del usuario; vacío si no tiene ninguno. */
    List<Enrollment> findAll(UUID userId);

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
