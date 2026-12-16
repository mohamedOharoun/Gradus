package es.ulpgc.pamn.dominio.course.reminder

// El recordatorio de un curso para el estudiante. Desactivarlo conserva el estado, para que
// reactivarlo no borre el historial del algoritmo. Inmutable: cada cambio devuelve otro.
data class CourseReminder(
    val courseId: String,
    val enabled: Boolean,
    val state: ReminderState,
)
