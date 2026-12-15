package es.ulpgc.pamn.dominio.course.progress

import kotlinx.coroutines.flow.Flow

// Puerto (patrón Strategy, segregado de EnrollmentStore como EnrolledCourses): qué cursos ha
// pausado el estudiante en este móvil (docs/tareas/recordatorios.md, decisión D6).
// Va aparte para no tocar EnrollmentStore ni sus dobles de test. Lo implementan InMemoryProgressStore
// y, en el Paso 3, RoomProgressStore; ambos deben cumplir el contrato de estos comentarios.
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

    // Pausa o reanuda el curso para el estudiante de la sesión actual.
    // - Sin sesión lanza IllegalStateException, igual que EnrollmentStore.enroll.
    // - Si no está inscrito en el curso, no hace nada ni crea la inscripción (una baja puede
    //   terminar justo al pulsar «Pausar»).
    // - Repetir el mismo valor no cambia nada ni vuelve a avisar a los Flow.
    // - No borra progreso ni deja nada pendiente de subir: la pausa es local del móvil.
    suspend fun setPaused(courseId: String, paused: Boolean)
}
