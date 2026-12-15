package es.ulpgc.pamn.dominio.course.reminder

import kotlin.time.DurationUnit
import kotlin.time.Instant

// La memoria del algoritmo más las fechas del aviso. Inmutable: cada práctica devuelve otro estado.
data class ReminderState(
    val nextDueAt: Instant,
    val lastReviewedAt: Instant? = null,
    val memory: MemoryState = MemoryState(),
) {
    fun isDue(now: Instant): Boolean = now >= nextDueAt

    // `dueIn` convierte «dentro de N días» en una fecha; depende de la hora local, que aquí no se conoce.
    fun practiced(
        grade: ReviewGrade,
        now: Instant,
        scheduler: ReminderScheduler,
        dueIn: (days: Int) -> Instant,
    ): ReminderState {
        val passed = grade != ReviewGrade.AGAIN
        // Anti-inflación: aprobar varias veces antes de que toque no alarga el intervalo.
        if (passed && !isDue(now) && lastReviewedAt != null) return this

        val newMemory = scheduler.review(memory, grade, elapsedDays(now))
        val newDueAt = dueIn(newMemory.intervalDays)
        // Suspender nunca retrasa el aviso: si el que había llega antes, se conserva.
        val dueAt = if (!passed && !isDue(now)) minOf(nextDueAt, newDueAt) else newDueAt
        return copy(nextDueAt = dueAt, lastReviewedAt = now, memory = newMemory)
    }

    // Las fechas no se mueven porque adoptar no cambia el intervalo.
    fun adaptTo(algorithm: ReminderAlgorithm): ReminderState =
        copy(memory = ReminderSchedulers.forAlgorithm(algorithm).adopt(memory))

    // Con decimales; nunca negativo aunque el reloj del móvil se haya atrasado.
    private fun elapsedDays(now: Instant): Double =
        lastReviewedAt?.let { (now - it).toDouble(DurationUnit.DAYS).coerceAtLeast(0.0) } ?: 0.0
}
