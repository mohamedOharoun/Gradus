package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FsrsSchedulerTest {

    // Valor esperado de una práctica: estabilidad, dificultad e intervalo en días.
    private data class Expected(val grade: ReviewGrade, val stability: Double, val difficulty: Double, val days: Int)

    private fun MemoryState.review(grade: ReviewGrade, elapsedDays: Double = 0.0): MemoryState =
        FsrsScheduler.review(this, grade, elapsedDays)

    // Practica `times` veces con la misma nota, siempre el día en que vence.
    private fun MemoryState.reviewOnTime(grade: ReviewGrade, times: Int): List<MemoryState> {
        var memory = this
        return List(times) { memory.review(grade, memory.intervalDays.toDouble()).also { memory = it } }
    }

    private fun assertMatches(expected: Expected, actual: MemoryState, case: String) {
        val fsrs = assertNotNull(actual.fsrs, case)
        assertEquals(expected.stability, fsrs.stability, TOLERANCE, "$case: estabilidad")
        assertEquals(expected.difficulty, fsrs.difficulty, TOLERANCE, "$case: dificultad")
        assertEquals(expected.days, actual.intervalDays, "$case: días")
    }

    private val afterFirstGood = MemoryState().review(ReviewGrade.GOOD)

    @Test
    fun `the first practice of each grade gives the reference values`() {
        listOf(
            Expected(ReviewGrade.AGAIN, 0.4872, 7.6214, 1),
            Expected(ReviewGrade.HARD, 1.4003, 6.3916, 1),
            Expected(ReviewGrade.GOOD, 3.7145, 5.1618, 4),
            Expected(ReviewGrade.EASY, 13.8206, 3.9320, 14),
        ).forEach { expected ->
            assertMatches(expected, MemoryState().review(expected.grade), "primera ${expected.grade}")
        }
    }

    @Test
    fun `each grade four days after a first good gives the reference values`() {
        listOf(
            Expected(ReviewGrade.AGAIN, 1.4332, 6.9012, 1),
            Expected(ReviewGrade.HARD, 6.2350, 6.0315, 6),
            Expected(ReviewGrade.GOOD, 14.8081, 5.1618, 15),
            Expected(ReviewGrade.EASY, 35.6141, 4.2921, 36),
        ).forEach { expected ->
            assertMatches(expected, afterFirstGood.review(expected.grade, 4.0), "GOOD y 4 días después ${expected.grade}")
        }
    }

    @Test
    fun `good answers on the due day give four then fifteen then forty nine then one hundred forty six then three hundred ninety three days`() {
        val first = MemoryState().review(ReviewGrade.GOOD)
        val steps = listOf(first) + first.reviewOnTime(ReviewGrade.GOOD, 4)
        assertEquals(listOf(4, 15, 49, 146, 393), steps.map { it.intervalDays })
    }

    @Test
    fun `more elapsed days give more stability after a good answer`() {
        val stabilities = listOf(1.0, 4.0, 10.0, 30.0).map { days ->
            assertNotNull(afterFirstGood.review(ReviewGrade.GOOD, days).fsrs).stability
        }
        stabilities.zipWithNext().forEach { (before, after) ->
            assertTrue(after > before, "$after debería superar a $before")
        }
    }

    @Test
    fun `a good answer with zero elapsed days keeps the stability`() {
        val after = afterFirstGood.review(ReviewGrade.GOOD, 0.0)
        assertEquals(3.7145, assertNotNull(after.fsrs).stability, TOLERANCE)
        assertEquals(4, after.intervalDays)
    }

    @Test
    fun `forgetting a stable memory after fifty days gives six days`() {
        val stable = MemoryState(repetitions = 5, intervalDays = 50, fsrs = FsrsMemory(50.0, 5.1618))
        val after = stable.review(ReviewGrade.AGAIN, 50.0)
        assertEquals(5.6011, assertNotNull(after.fsrs).stability, TOLERANCE)
        assertEquals(6, after.intervalDays)
    }

    @Test
    fun `forgetting never raises the stability`() {
        val fragile = MemoryState(repetitions = 1, intervalDays = 1, fsrs = FsrsMemory(0.1, 1.0))
        val after = fragile.review(ReviewGrade.AGAIN, 30.0)
        assertEquals(0.1, assertNotNull(after.fsrs).stability, TOLERANCE)
        assertEquals(1, after.intervalDays)
    }

    @Test
    fun `many forgotten answers stay at one day and end at the maximum difficulty`() {
        val steps = MemoryState().reviewOnTime(ReviewGrade.AGAIN, 30)
        steps.forEachIndexed { index, memory ->
            assertEquals(1, memory.intervalDays, "AGAIN número ${index + 1}")
        }
        assertEquals(10.0, assertNotNull(steps.last().fsrs).difficulty, TOLERANCE)
    }

    @Test
    fun `many forgotten answers on the same day end at the minimum stability and one day`() {
        // Repetir y suspender la prueba el mismo día: siempre con 0 días transcurridos.
        var memory = MemoryState()
        repeat(20) { memory = memory.review(ReviewGrade.AGAIN, 0.0) }
        assertEquals(FsrsMemory.MIN_STABILITY, assertNotNull(memory.fsrs).stability, TOLERANCE)
        assertEquals(1, memory.intervalDays)
    }

    @Test
    fun `many easy answers end at the minimum difficulty and the maximum interval`() {
        val last = MemoryState().reviewOnTime(ReviewGrade.EASY, 30).last()
        assertEquals(1.0, assertNotNull(last.fsrs).difficulty, TOLERANCE)
        assertEquals(MemoryState.MAX_INTERVAL_DAYS.toDouble(), assertNotNull(last.fsrs).stability, TOLERANCE)
        assertEquals(MemoryState.MAX_INTERVAL_DAYS, last.intervalDays)
    }

    @Test
    fun `a pass adds a repetition`() {
        val after = afterFirstGood.review(ReviewGrade.HARD, 4.0)
        assertEquals(2, after.repetitions)
        assertEquals(0, after.lapses)
    }

    @Test
    fun `forgetting resets the repetitions and adds a lapse`() {
        val advanced = MemoryState().reviewOnTime(ReviewGrade.GOOD, 3).last()
        val after = advanced.review(ReviewGrade.AGAIN, advanced.intervalDays.toDouble())
        assertEquals(0, after.repetitions)
        assertEquals(1, after.lapses)
    }

    @Test
    fun `forgetting on the first practice also adds a lapse`() {
        val after = MemoryState().review(ReviewGrade.AGAIN)
        assertEquals(0, after.repetitions)
        assertEquals(1, after.lapses)
    }

    @Test
    fun `the ease factor and the Leitner box are left untouched`() {
        val memory = MemoryState(repetitions = 3, intervalDays = 15, easeFactor = 2.1, leitnerBox = 3)
        ReviewGrade.entries.forEach { grade ->
            val after = memory.review(grade, 15.0)
            assertEquals(2.1, after.easeFactor, TOLERANCE, "$grade: factor de facilidad")
            assertEquals(3, after.leitnerBox, "$grade: caja de Leitner")
        }
    }

    @Test
    fun `SM-2 and Leitner leave the FSRS memory untouched`() {
        val fsrs = FsrsMemory(stability = 14.8081, difficulty = 5.1618)
        val memory = MemoryState(repetitions = 2, intervalDays = 15, fsrs = fsrs)
        listOf(Sm2Scheduler, LeitnerScheduler).forEach { scheduler ->
            ReviewGrade.entries.forEach { grade ->
                assertEquals(fsrs, scheduler.review(memory, grade, 15.0).fsrs, "$scheduler con $grade")
            }
        }
    }

    private companion object {
        const val TOLERANCE = 1e-4
    }
}
