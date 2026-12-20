package es.ulpgc.pamn.dominio.course.reminder

import kotlin.time.Instant

// El recordatorio de un curso para el estudiante. Desactivarlo conserva el estado, para que
// reactivarlo no borre el historial del algoritmo. Inmutable: cada cambio devuelve otro.
// `updatedAt` es la fecha de la última edición (no la del aviso): la usa la fusión LWW.
data class CourseReminder(
    val courseId: String,
    val enabled: Boolean,
    val state: ReminderState,
    val updatedAt: Instant,
)

// Fusión LWW del recordatorio (sincronizacion-recordatorios.md, D3), idéntica a la del servidor. Pura y
// pública: la reutiliza el almacén Room del módulo app.
// - null pierde contra cualquier recordatorio.
// - Entre dos, gana el mayor según `precedence`; en empate total se queda el existente.
// - Solo fusiona recordatorios del mismo curso: si no, lanza IllegalArgumentException.
fun mergeReminder(existing: CourseReminder?, incoming: CourseReminder?): CourseReminder? = when {
    existing == null -> incoming
    incoming == null -> existing
    else -> {
        require(existing.courseId == incoming.courseId) { "Cannot merge reminders of different courses" }
        if (precedence.compare(incoming, existing) > 0) incoming else existing
    }
}

// Orden de desempate (patrón Strategy con Comparator): fecha de edición, después prácticas
// (repeticiones + olvidos sumadas en Long para no desbordar), después activado antes que desactivado.
private val precedence: Comparator<CourseReminder> =
    compareBy<CourseReminder> { it.updatedAt }
        .thenBy { it.state.memory.repetitions.toLong() + it.state.memory.lapses }
        .thenBy { it.enabled }
