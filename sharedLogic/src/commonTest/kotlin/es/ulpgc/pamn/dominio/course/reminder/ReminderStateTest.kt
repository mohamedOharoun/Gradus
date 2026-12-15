package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class ReminderStateTest {

    // Anota los días transcurridos que recibe y delega en SM-2.
    private class RecordingScheduler : ReminderScheduler by Sm2Scheduler {
        val elapsed = mutableListOf<Double>()

        override fun review(memory: MemoryState, grade: ReviewGrade, elapsedDays: Double): MemoryState {
            elapsed += elapsedDays
            return Sm2Scheduler.review(memory, grade, elapsedDays)
        }
    }

    private val start = Instant.parse("2026-12-15T19:00:00Z")

    // «Dentro de N días» sin horario local: basta para comprobar las reglas.
    private fun dueFrom(now: Instant): (Int) -> Instant = { days -> now + days.days }

    private fun ReminderState.practice(grade: ReviewGrade, now: Instant, scheduler: ReminderScheduler = Sm2Scheduler): ReminderState =
        practiced(grade, now, scheduler, dueFrom(now))

    // Practicado una vez en `start`, con 15 días de intervalo en SM-2.
    private val reviewed = ReminderState(
        nextDueAt = start + 15.days,
        lastReviewedAt = start,
        memory = MemoryState(repetitions = 3, intervalDays = 15),
    )

    @Test
    fun `it is due exactly at the due date`() {
        assertTrue(reviewed.isDue(start + 15.days))
    }

    @Test
    fun `it is not due an instant before the due date`() {
        assertFalse(reviewed.isDue(start + 15.days - 1.milliseconds))
    }

    @Test
    fun `the first practice applies even before the due date`() {
        val fresh = ReminderState(nextDueAt = start + 1.days)
        val now = start + 2.hours
        val after = fresh.practice(ReviewGrade.GOOD, now)
        assertEquals(1, after.memory.repetitions)
        assertEquals(now, after.lastReviewedAt)
        assertEquals(now + 1.days, after.nextDueAt)
    }

    @Test
    fun `every pass before the due date returns the same state without calling the algorithm`() {
        val scheduler = RecordingScheduler()
        listOf(ReviewGrade.HARD, ReviewGrade.GOOD, ReviewGrade.EASY).forEach { grade ->
            assertSame(reviewed, reviewed.practice(grade, start + 3.days, scheduler), "$grade")
        }
        assertEquals(emptyList(), scheduler.elapsed)
    }

    @Test
    fun `a pass exactly at the due date applies the algorithm`() {
        val now = start + 15.days
        val after = reviewed.practice(ReviewGrade.GOOD, now)
        assertEquals(4, after.memory.repetitions)
        assertEquals(now, after.lastReviewedAt)
        assertEquals(now + 38.days, after.nextDueAt)
    }

    @Test
    fun `a pass after the due date applies the algorithm`() {
        val now = start + 20.days
        val after = reviewed.practice(ReviewGrade.GOOD, now)
        assertEquals(4, after.memory.repetitions)
        assertEquals(now, after.lastReviewedAt)
        assertEquals(now + 38.days, after.nextDueAt)
    }

    @Test
    fun `forgetting before the due date applies and brings the date forward`() {
        val now = start + 2.days
        val after = reviewed.practice(ReviewGrade.AGAIN, now)
        assertEquals(1, after.memory.lapses)
        assertEquals(now, after.lastReviewedAt)
        assertEquals(now + 1.days, after.nextDueAt)
    }

    @Test
    fun `forgetting a few hours before the due date does not delay it`() {
        val now = reviewed.nextDueAt - 3.hours
        val after = reviewed.practice(ReviewGrade.AGAIN, now)
        assertEquals(1, after.memory.lapses)
        assertEquals(now, after.lastReviewedAt)
        assertEquals(reviewed.nextDueAt, after.nextDueAt)
    }

    @Test
    fun `forgetting on the first practice a few hours before the due date keeps it`() {
        val fresh = ReminderState(nextDueAt = start + 1.days)
        val now = fresh.nextDueAt - 3.hours
        val after = fresh.practice(ReviewGrade.AGAIN, now)
        assertEquals(1, after.memory.lapses)
        assertEquals(now, after.lastReviewedAt)
        assertEquals(fresh.nextDueAt, after.nextDueAt)
    }

    @Test
    fun `forgetting after the due date uses the new date`() {
        val now = reviewed.nextDueAt + 2.days
        val after = reviewed.practice(ReviewGrade.AGAIN, now)
        assertEquals(now + 1.days, after.nextDueAt)
    }

    @Test
    fun `failing and then passing the same day keeps the date of the failure`() {
        val failedAt = start + 2.days
        val failed = reviewed.practice(ReviewGrade.AGAIN, failedAt)
        val passed = failed.practice(ReviewGrade.GOOD, failedAt + 1.hours)
        assertEquals(failedAt + 1.days, passed.nextDueAt)
    }

    @Test
    fun `the elapsed days arrive with decimals`() {
        val scheduler = RecordingScheduler()
        reviewed.practice(ReviewGrade.GOOD, start + 36.hours + 15.days, scheduler)
        assertEquals(16.5, scheduler.elapsed.single(), TOLERANCE)
    }

    @Test
    fun `the elapsed days are zero on the first practice`() {
        val scheduler = RecordingScheduler()
        ReminderState(nextDueAt = start + 1.days).practice(ReviewGrade.GOOD, start + 5.days, scheduler)
        assertEquals(0.0, scheduler.elapsed.single(), TOLERANCE)
    }

    @Test
    fun `the elapsed days are never negative when the clock goes back`() {
        val scheduler = RecordingScheduler()
        reviewed.practice(ReviewGrade.AGAIN, start - 2.hours, scheduler)
        assertEquals(0.0, scheduler.elapsed.single(), TOLERANCE)
    }

    @Test
    fun `adapting changes the memory and keeps both dates`() {
        val adapted = reviewed.adaptTo(ReminderAlgorithm.FSRS)
        assertEquals(15.0, assertNotNull(adapted.memory.fsrs).stability, TOLERANCE)
        assertEquals(reviewed.nextDueAt, adapted.nextDueAt)
        assertEquals(reviewed.lastReviewedAt, adapted.lastReviewedAt)
    }

    private companion object {
        const val TOLERANCE = 1e-9
    }
}
