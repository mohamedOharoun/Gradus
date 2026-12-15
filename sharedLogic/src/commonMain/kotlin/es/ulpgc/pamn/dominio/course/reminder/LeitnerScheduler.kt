package es.ulpgc.pamn.dominio.course.reminder

// Estrategia Leitner (patrón Strategy): cinco cajas, cada una con su intervalo.
object LeitnerScheduler : ReminderScheduler {
    private val INTERVAL_DAYS = listOf(1, 3, 7, 14, 30)
    private const val FIRST_BOX = 0

    override fun review(memory: MemoryState, grade: ReviewGrade, elapsedDays: Double): MemoryState = when (grade) {
        ReviewGrade.AGAIN -> memory.forgotten(INTERVAL_DAYS[FIRST_BOX]).copy(leitnerBox = FIRST_BOX)
        ReviewGrade.HARD -> inBox(memory, memory.leitnerBox)
        ReviewGrade.GOOD, ReviewGrade.EASY -> inBox(memory, minOf(memory.leitnerBox + 1, MemoryState.MAX_LEITNER_BOX))
    }

    // Recordado: pasa a la caja `box` con el intervalo de esa caja.
    private fun inBox(memory: MemoryState, box: Int): MemoryState =
        memory.remembered(INTERVAL_DAYS[box]).copy(leitnerBox = box)
}
