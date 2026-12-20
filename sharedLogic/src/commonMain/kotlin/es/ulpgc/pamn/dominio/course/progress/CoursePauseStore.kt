package es.ulpgc.pamn.dominio.course.progress

import kotlinx.coroutines.flow.Flow

// Puerto (patrón Strategy, segregado de EnrollmentStore como EnrolledCourses): qué cursos ha
// pausado el estudiante (docs/tareas/recordatorios.md, D6). Desde sincronizacion-recordatorios.md
// (D1) la pausa se sube al servidor con su inscripción.
// Va aparte para no tocar EnrollmentStore ni sus dobles de test. Lo implementan InMemoryProgressStore
// y RoomProgressStore; ambos deben cumplir el contrato de estos comentarios.
interface CoursePauseStore {

    // Si el curso está pausado para el estudiante de la sesión actual.
    // - La sesión se lee al empezar a escuchar: quien ya escucha sigue con su usuario aunque luego
    //   entre otro.
    // - Sin sesión emite false y termina.
    // - Avisa de cada cambio y no repite el valor si cambia otra cosa (p. ej. dominar un módulo o
    //   pausar otro curso).
    fun paused(courseId: String): Flow<Boolean>

    // Los ids de todos los cursos pausados por el estudiante de la sesión actual.
    // - La sesión se lee al empezar a escuchar: quien ya escucha sigue con su usuario aunque luego
    //   entre otro.
    // - Sin sesión emite emptySet() y termina.
    // - Avisa de cada cambio y no repite el valor si cambia otra cosa (p. ej. dominar un módulo).
    fun pausedCourseIds(): Flow<Set<String>>

    // Guarda la pausa (estado y fecha de edición) del estudiante de la sesión actual.
    // - Sin sesión lanza IllegalStateException, igual que EnrollmentStore.enroll.
    // - Si no está inscrito en el curso, no hace nada ni crea la inscripción (una baja puede
    //   terminar justo al pulsar «Pausar»).
    // - Repetir el mismo estado (aunque cambie la fecha) no cambia nada, no deja nada pendiente ni
    //   vuelve a avisar a los Flow. Reanudar un curso que nunca se pausó tampoco escribe.
    // - Si cambia, la pausa queda pendiente de subir; la inscripción y los módulos, no.
    // - No borra progreso. La baja borra la pausa con el curso.
    suspend fun setPause(courseId: String, pause: EnrollmentPause)
}
