package es.ulpgc.pamn.dominio.course.reminder

// Patrón Strategy: cada algoritmo de repetición espaciada es una implementación intercambiable.
// `elapsedDays` son los días desde la última práctica (0.0 en la primera). Lleva decimales porque
// entre las 20:00 de hoy y las 19:30 de mañana no pasa un día entero y truncarlo daría 0.
// SM-2 y Leitner no lo usan; FSRS sí.
interface ReminderScheduler {
    fun review(memory: MemoryState, grade: ReviewGrade, elapsedDays: Double): MemoryState
}
