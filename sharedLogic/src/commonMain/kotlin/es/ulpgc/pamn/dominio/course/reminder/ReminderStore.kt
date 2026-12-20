package es.ulpgc.pamn.dominio.course.reminder

import kotlinx.coroutines.flow.Flow

// Puerto (patrón Strategy): dónde se guardan los recordatorios de cada usuario. Lo implementan
// InMemoryReminderStore (Fake que no conoce inscripciones), InMemoryProgressStore y la versión Room;
// todos deben cumplir este contrato. Los que sincronizan (InMemoryProgressStore y Room) dejan
// pendiente de subir lo que escriben si cambia (sincronizacion-recordatorios.md, D1).
interface ReminderStore {

    // Los recordatorios del estudiante de la sesión actual, también los desactivados.
    // - La sesión se lee al empezar a escuchar: quien ya escucha sigue con su usuario aunque luego
    //   entre otro.
    // - Sin sesión emite emptyList() y termina.
    // - No repite el valor si una escritura lo deja igual.
    fun reminders(): Flow<List<CourseReminder>>

    // El recordatorio de un curso del estudiante de la sesión actual, o null si no tiene.
    // Mismas reglas que reminders(); sin sesión emite null y termina.
    fun reminder(courseId: String): Flow<CourseReminder?>

    // Lee y escribe el recordatorio del curso de forma atómica (ninguna otra escritura se cuela
    // entre la lectura y la escritura).
    // - `change` debe ser pura, porque puede ejecutarse más de una vez. Recibe null si no existía.
    // - Si `change` devuelve null, no se escribe nada. Si devuelve otro courseId, lanza
    //   IllegalArgumentException y no escribe.
    // - Sin sesión no hace nada y no llama a `change`.
    // - Si el almacén conoce las inscripciones y el estudiante ya no está inscrito en el curso, no
    //   escribe nada ni lanza error: la baja puede terminar justo al activar el recordatorio.
    suspend fun update(courseId: String, change: (CourseReminder?) -> CourseReminder?)
}
