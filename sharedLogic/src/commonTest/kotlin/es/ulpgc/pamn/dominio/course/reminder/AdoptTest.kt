package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AdoptTest {

    // Practica en orden con un algoritmo, siempre el día en que vence, y devuelve cada estado.
    private fun ReminderScheduler.history(vararg grades: ReviewGrade, from: MemoryState = MemoryState()): List<MemoryState> {
        var memory = from
        return grades.map { grade -> review(memory, grade, memory.intervalDays.toDouble()).also { memory = it } }
    }

    // Recorrido real: dos aprobados, un suspenso justo después y otro aprobado.
    private fun ReminderScheduler.realHistory() =
        history(ReviewGrade.GOOD, ReviewGrade.GOOD, ReviewGrade.AGAIN, ReviewGrade.GOOD)

    private val algorithms = ReminderAlgorithm.entries.map { it to ReminderSchedulers.forAlgorithm(it) }

    @Test
    fun `each algorithm leaves its own memory unchanged`() {
        algorithms.forEach { (algorithm, scheduler) ->
            scheduler.realHistory().forEachIndexed { step, memory ->
                assertEquals(memory, scheduler.adopt(memory), "$algorithm tras la práctica ${step + 1}")
            }
        }
    }

    @Test
    fun `each algorithm leaves a new memory unchanged`() {
        algorithms.forEach { (algorithm, scheduler) ->
            assertEquals(MemoryState(), scheduler.adopt(MemoryState()), "$algorithm")
        }
    }

    @Test
    fun `SM-2 keeps a long interval that comes after one repetition`() {
        // Un primer EASY en FSRS deja 1 repetición y 14 días.
        val fromFsrs = FsrsScheduler.history(ReviewGrade.EASY).last()
        assertEquals(1, fromFsrs.repetitions)
        assertEquals(14, fromFsrs.intervalDays)

        val adopted = Sm2Scheduler.adopt(fromFsrs)
        assertEquals(2, adopted.repetitions)
        val next = Sm2Scheduler.review(adopted, ReviewGrade.GOOD, 14.0)
        assertTrue(next.intervalDays >= 14, "la siguiente GOOD da ${next.intervalDays} días")
    }

    @Test
    fun `SM-2 leaves one repetition with a short interval unchanged`() {
        // Un primer GOOD en Leitner deja 1 repetición y 3 días.
        val fromLeitner = LeitnerScheduler.history(ReviewGrade.GOOD).last()
        assertEquals(fromLeitner, Sm2Scheduler.adopt(fromLeitner))
    }

    @Test
    fun `SM-2 keeps the interval left by an FSRS failure`() {
        // Tras un suspenso FSRS deja 0 repeticiones pero varios días.
        val fromFsrs = FsrsScheduler.history(ReviewGrade.GOOD, ReviewGrade.GOOD, ReviewGrade.AGAIN).last()
        assertEquals(0, fromFsrs.repetitions)
        assertTrue(fromFsrs.intervalDays > 1, "FSRS deja ${fromFsrs.intervalDays} días")

        val adopted = Sm2Scheduler.adopt(fromFsrs)
        val next = Sm2Scheduler.review(adopted, ReviewGrade.GOOD, adopted.intervalDays.toDouble())
        assertTrue(
            next.intervalDays >= fromFsrs.intervalDays,
            "la siguiente GOOD da ${next.intervalDays} días y había ${fromFsrs.intervalDays}",
        )
    }

    @Test
    fun `SM-2 grows again after Leitner hard answers at one day`() {
        // Con el factor mínimo 1.3 y 2 repeticiones en 1 día, SM-2 daría 1 día para siempre.
        val fromLeitner = LeitnerScheduler.history(
            ReviewGrade.AGAIN, ReviewGrade.HARD, ReviewGrade.HARD,
            from = MemoryState(easeFactor = 1.3),
        ).last()
        assertEquals(2, fromLeitner.repetitions)
        assertEquals(1, fromLeitner.intervalDays)

        val steps = Sm2Scheduler.history(ReviewGrade.GOOD, ReviewGrade.GOOD, ReviewGrade.GOOD, from = Sm2Scheduler.adopt(fromLeitner))
        assertEquals(6, steps.first().intervalDays)
        steps.drop(1).forEachIndexed { index, memory ->
            assertTrue(memory.intervalDays > 6, "GOOD número ${index + 2} da ${memory.intervalDays} días")
        }
    }

    @Test
    fun `SM-2 counts six days with one repetition as two repetitions`() {
        val memory = MemoryState(repetitions = 1, intervalDays = 6)
        assertEquals(2, Sm2Scheduler.adopt(memory).repetitions)
    }

    @Test
    fun `Leitner picks the highest box whose interval fits`() {
        listOf(1 to 0, 3 to 1, 6 to 1, 7 to 2, 15 to 3, 30 to 4, 100 to 4).forEach { (days, box) ->
            val memory = MemoryState(repetitions = 2, intervalDays = days)
            assertEquals(box, LeitnerScheduler.adopt(memory).leitnerBox, "$days días")
        }
    }

    @Test
    fun `Leitner ignores an old box`() {
        // Caja 4 en Leitner y después un suspenso en SM-2: la caja guardada ya no vale.
        val inLastBox = LeitnerScheduler.history(*Array(5) { ReviewGrade.GOOD }).last()
        assertEquals(4, inLastBox.leitnerBox)
        val forgottenInSm2 = Sm2Scheduler.review(inLastBox, ReviewGrade.AGAIN, 30.0)
        assertEquals(4, forgottenInSm2.leitnerBox)

        assertEquals(0, LeitnerScheduler.adopt(forgottenInSm2).leitnerBox)
    }

    @Test
    fun `FSRS takes the stability from an SM-2 interval`() {
        val fromSm2 = Sm2Scheduler.history(ReviewGrade.GOOD, ReviewGrade.GOOD, ReviewGrade.GOOD).last()
        assertEquals(15, fromSm2.intervalDays)

        val fsrs = assertNotNull(FsrsScheduler.adopt(fromSm2).fsrs)
        assertEquals(15.0, fsrs.stability, TOLERANCE)
        assertEquals(5.1618, fsrs.difficulty, TOLERANCE)
    }

    @Test
    fun `FSRS keeps the difficulty it already had`() {
        // Primer HARD en FSRS (dificultad 6.3916) y después un GOOD en SM-2 que da 6 días.
        val afterHard = FsrsScheduler.history(ReviewGrade.HARD).last()
        val fromSm2 = Sm2Scheduler.review(afterHard, ReviewGrade.GOOD, 1.0)
        assertEquals(6, fromSm2.intervalDays)

        val fsrs = assertNotNull(FsrsScheduler.adopt(fromSm2).fsrs)
        assertEquals(6.0, fsrs.stability, TOLERANCE)
        assertEquals(6.3916, fsrs.difficulty, TOLERANCE)
    }

    @Test
    fun `FSRS keeps a stability under one day for a one day interval`() {
        // Un primer AGAIN deja estabilidad 0.4872: redondeada y con mínimo 1, encaja con 1 día.
        val afterAgain = FsrsScheduler.history(ReviewGrade.AGAIN).last()
        assertEquals(afterAgain, FsrsScheduler.adopt(afterAgain))
    }

    @Test
    fun `FSRS drops its memory when the course was never practiced`() {
        val neverPracticed = MemoryState(fsrs = FsrsMemory(stability = 3.0, difficulty = 5.0))
        assertNull(FsrsScheduler.adopt(neverPracticed).fsrs)
    }

    @Test
    fun `every switch between algorithms gives a valid memory whose next practice makes sense`() {
        algorithms.forEach { (sourceName, source) ->
            val sources = listOf(MemoryState()) + source.realHistory()
            sources.forEachIndexed { step, memory ->
                algorithms.forEach { (targetName, target) ->
                    val case = "de $sourceName tras $step prácticas a $targetName"
                    val adopted = target.adopt(memory)
                    assertEquals(memory.intervalDays, adopted.intervalDays, "$case: días")
                    assertEquals(memory.lapses, adopted.lapses, "$case: fallos")
                    assertEquals(adopted, target.adopt(adopted), "$case: adoptar dos veces")
                    ReviewGrade.entries.forEach { grade ->
                        // El constructor de MemoryState y de FsrsMemory valida los rangos y rechaza NaN.
                        val next = target.review(adopted, grade, adopted.intervalDays.toDouble())
                        val step = "$case y después $grade"
                        if (grade == ReviewGrade.AGAIN) {
                            assertEquals(memory.lapses + 1, next.lapses, "$step: fallos")
                        } else {
                            minimumDaysAfterPass(targetName, grade, memory.intervalDays)?.let { minimum ->
                                assertTrue(next.intervalDays >= minimum, "$step: ${next.intervalDays} días y mínimo $minimum")
                            }
                        }
                    }
                }
            }
        }
    }

    // Días mínimos al aprobar justo después de adoptar; null si no hay mínimo. En Leitner HARD
    // mantiene la caja, cuyo intervalo puede ser menor, y ninguna caja pasa de 30 días.
    private fun minimumDaysAfterPass(target: ReminderAlgorithm, grade: ReviewGrade, days: Int): Int? = when {
        target != ReminderAlgorithm.LEITNER -> days
        grade == ReviewGrade.HARD -> null
        else -> minOf(days, LEITNER_MAX_DAYS)
    }

    private companion object {
        const val TOLERANCE = 1e-4
        const val LEITNER_MAX_DAYS = 30
    }
}
