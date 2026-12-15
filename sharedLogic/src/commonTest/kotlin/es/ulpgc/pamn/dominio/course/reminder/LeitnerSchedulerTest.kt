package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertEquals

class LeitnerSchedulerTest {

    // Leitner no usa el tiempo transcurrido: se pasa 0.0.
    private fun MemoryState.review(grade: ReviewGrade) = LeitnerScheduler.review(this, grade, 0.0)

    private fun MemoryState.reviewTimes(grade: ReviewGrade, times: Int): List<MemoryState> {
        var memory = this
        return List(times) { memory.review(grade).also { memory = it } }
    }

    @Test
    fun `good answers climb the boxes and stay in the last one`() {
        val steps = MemoryState().reviewTimes(ReviewGrade.GOOD, 5)
        assertEquals(listOf(3, 7, 14, 30, 30), steps.map { it.intervalDays })
        assertEquals(listOf(1, 2, 3, 4, 4), steps.map { it.leitnerBox })
        assertEquals(listOf(1, 2, 3, 4, 5), steps.map { it.repetitions })
    }

    @Test
    fun `an easy answer climbs like a good one`() {
        val good = MemoryState().reviewTimes(ReviewGrade.GOOD, 5)
        val easy = MemoryState().reviewTimes(ReviewGrade.EASY, 5)
        assertEquals(good, easy)
    }

    @Test
    fun `a hard answer keeps the box and the interval and counts as a repetition`() {
        val memory = MemoryState(repetitions = 2, leitnerBox = 2, intervalDays = 7)
        val after = memory.review(ReviewGrade.HARD)
        assertEquals(2, after.leitnerBox)
        assertEquals(7, after.intervalDays)
        assertEquals(3, after.repetitions)
    }

    @Test
    fun `the elapsed days do not change the result`() {
        val advanced = MemoryState(repetitions = 3, lapses = 1, intervalDays = 14, leitnerBox = 3)
        ReviewGrade.entries.forEach { grade ->
            val expected = LeitnerScheduler.review(advanced, grade, 0.0)
            assertEquals(expected, LeitnerScheduler.review(advanced, grade, 0.5), "$grade con 0.5 días")
            assertEquals(expected, LeitnerScheduler.review(advanced, grade, 15.0), "$grade con 15 días")
        }
    }

    @Test
    fun `the ease factor is left untouched`() {
        val easeOneNine = MemoryState(repetitions = 3, intervalDays = 14, easeFactor = 1.9, leitnerBox = 3)
        ReviewGrade.entries.forEach { grade ->
            assertEquals(1.9, easeOneNine.review(grade).easeFactor, 1e-9, "$grade")
        }
    }

    @Test
    fun `forgetting from the last box goes back to the first one`() {
        val memory = MemoryState(repetitions = 4, lapses = 1, leitnerBox = 4, intervalDays = 30)
        val after = memory.review(ReviewGrade.AGAIN)
        assertEquals(0, after.leitnerBox)
        assertEquals(1, after.intervalDays)
        assertEquals(0, after.repetitions)
        assertEquals(2, after.lapses)
    }
}
