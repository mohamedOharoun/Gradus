package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertEquals

class Sm2SchedulerTest {

    // SM-2 no usa el tiempo transcurrido: se pasa 0.0.
    private fun MemoryState.review(grade: ReviewGrade) = Sm2Scheduler.review(this, grade, 0.0)

    private fun MemoryState.reviewTimes(grade: ReviewGrade, times: Int): List<MemoryState> {
        var memory = this
        return List(times) { memory.review(grade).also { memory = it } }
    }

    @Test
    fun `good answers give one then six then fifteen then thirty eight days`() {
        val steps = MemoryState().reviewTimes(ReviewGrade.GOOD, 4)
        assertEquals(listOf(1, 6, 15, 38), steps.map { it.intervalDays })
    }

    @Test
    fun `good answers keep the ease factor`() {
        val steps = MemoryState().reviewTimes(ReviewGrade.GOOD, 4)
        steps.forEach { assertEquals(2.5, it.easeFactor, TOLERANCE) }
    }

    @Test
    fun `an easy answer raises the ease factor`() {
        assertEquals(2.6, MemoryState().review(ReviewGrade.EASY).easeFactor, TOLERANCE)
    }

    @Test
    fun `a hard answer lowers the ease factor`() {
        assertEquals(2.36, MemoryState().review(ReviewGrade.HARD).easeFactor, TOLERANCE)
    }

    @Test
    fun `three hard answers use the ease factor from before each review`() {
        val steps = MemoryState().reviewTimes(ReviewGrade.HARD, 3)
        assertEquals(listOf(1, 6, 13), steps.map { it.intervalDays })
        assertEquals(2.22, steps[1].easeFactor, TOLERANCE)
    }

    @Test
    fun `the ease factor never goes under the minimum`() {
        val last = MemoryState().reviewTimes(ReviewGrade.HARD, 30).last()
        assertEquals(1.3, last.easeFactor, TOLERANCE)
    }

    @Test
    fun `an interval ending in a half is rounded up`() {
        val memory = MemoryState(repetitions = 2, intervalDays = 5, easeFactor = 2.5)
        assertEquals(13, memory.review(ReviewGrade.GOOD).intervalDays)
    }

    @Test
    fun `forgetting resets the repetitions and the interval and adds a lapse`() {
        val memory = MemoryState(repetitions = 5, lapses = 1, intervalDays = 40, easeFactor = 2.1)
        val after = memory.review(ReviewGrade.AGAIN)
        assertEquals(0, after.repetitions)
        assertEquals(1, after.intervalDays)
        assertEquals(2, after.lapses)
    }

    @Test
    fun `forgetting keeps the ease factor`() {
        val after = MemoryState(repetitions = 5, easeFactor = 2.1).review(ReviewGrade.AGAIN)
        assertEquals(2.1, after.easeFactor, TOLERANCE)
    }

    @Test
    fun `after forgetting the good answers give one and six days again`() {
        val forgotten = MemoryState(repetitions = 5, intervalDays = 40).review(ReviewGrade.AGAIN)
        val steps = forgotten.reviewTimes(ReviewGrade.GOOD, 2)
        assertEquals(listOf(1, 6), steps.map { it.intervalDays })
    }

    @Test
    fun `an enormous interval does not pass the maximum`() {
        val memory = MemoryState(repetitions = 3, intervalDays = MemoryState.MAX_INTERVAL_DAYS, easeFactor = 2.5)
        assertEquals(MemoryState.MAX_INTERVAL_DAYS, memory.review(ReviewGrade.EASY).intervalDays)
    }

    @Test
    fun `the elapsed days do not change the result`() {
        val advanced = MemoryState(repetitions = 3, lapses = 1, intervalDays = 15, easeFactor = 2.2)
        ReviewGrade.entries.forEach { grade ->
            val expected = Sm2Scheduler.review(advanced, grade, 0.0)
            assertEquals(expected, Sm2Scheduler.review(advanced, grade, 0.5), "$grade con 0.5 días")
            assertEquals(expected, Sm2Scheduler.review(advanced, grade, 15.0), "$grade con 15 días")
        }
    }

    @Test
    fun `the Leitner box is left untouched`() {
        val inBoxThree = MemoryState(repetitions = 3, intervalDays = 15, leitnerBox = 3)
        ReviewGrade.entries.forEach { grade ->
            assertEquals(3, inBoxThree.review(grade).leitnerBox, "$grade")
        }
    }

    private companion object {
        const val TOLERANCE = 1e-9
    }
}
