package es.ulpgc.pamn.dominio.course.reminder

import kotlin.math.max
import kotlin.math.roundToInt

// Estrategia SM-2 (patrón Strategy). Sin estado: por eso es un object.
object Sm2Scheduler : ReminderScheduler {
    private const val FIRST_INTERVAL_DAYS = 1
    private const val SECOND_INTERVAL_DAYS = 6
    private const val PERFECT_QUALITY = 5

    override fun review(memory: MemoryState, grade: ReviewGrade, elapsedDays: Double): MemoryState = when (grade) {
        // Olvidar no toca el factor de facilidad.
        ReviewGrade.AGAIN -> memory.forgotten(FIRST_INTERVAL_DAYS)
        ReviewGrade.HARD, ReviewGrade.GOOD, ReviewGrade.EASY ->
            memory.remembered(nextInterval(memory))
                .copy(easeFactor = nextEaseFactor(memory.easeFactor, quality(grade)))
    }

    // El intervalo dice en qué fase de SM-2 se está, y las repeticiones se ajustan a ella:
    // - FIRST_INTERVAL_DAYS: como mucho 1 repetición, para que la siguiente dé 1 o 6 días. Con más,
    //   multiplicaría 1 día por el factor y con el mínimo 1.3 se quedaría en 1 día para siempre.
    // - Por debajo de SECOND_INTERVAL_DAYS: al menos 1, para que la siguiente dé 6 días y no 1.
    // - Desde SECOND_INTERVAL_DAYS: al menos 2, para que crezca desde el intervalo actual.
    // Una memoria propia de SM-2 ya cumple la regla y sale igual.
    override fun adopt(memory: MemoryState): MemoryState {
        val repetitions = when {
            memory.intervalDays == FIRST_INTERVAL_DAYS -> memory.repetitions.coerceAtMost(1)
            memory.intervalDays < SECOND_INTERVAL_DAYS -> memory.repetitions.coerceAtLeast(1)
            else -> memory.repetitions.coerceAtLeast(2)
        }
        return memory.copy(repetitions = repetitions)
    }

    // La nota en la escala 0..5 de SM-2.
    private fun quality(grade: ReviewGrade): Int = when (grade) {
        ReviewGrade.AGAIN -> 1
        ReviewGrade.HARD -> 3
        ReviewGrade.GOOD -> 4
        ReviewGrade.EASY -> 5
    }

    // Usa el factor de antes de esta revisión. roundToInt lleva los medios hacia arriba (12.5 → 13).
    private fun nextInterval(memory: MemoryState): Int = when (memory.repetitions) {
        0 -> FIRST_INTERVAL_DAYS
        1 -> SECOND_INTERVAL_DAYS
        else -> (memory.intervalDays * memory.easeFactor).roundToInt()
    }

    private fun nextEaseFactor(easeFactor: Double, quality: Int): Double {
        val missing = PERFECT_QUALITY - quality
        return max(MemoryState.MIN_EASE_FACTOR, easeFactor + (0.1 - missing * (0.08 + missing * 0.02)))
    }
}
