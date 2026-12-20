package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MemoryStateTest {

    @Test
    fun `a new memory starts empty`() {
        val memory = MemoryState()
        assertEquals(0, memory.repetitions)
        assertEquals(0, memory.lapses)
        assertEquals(1, memory.intervalDays)
        assertEquals(2.5, memory.easeFactor, TOLERANCE)
        assertEquals(0, memory.leitnerBox)
    }

    @Test
    fun `negative repetitions are rejected`() {
        assertFailsWith<IllegalArgumentException> { MemoryState(repetitions = -1) }
    }

    @Test
    fun `negative lapses are rejected`() {
        assertFailsWith<IllegalArgumentException> { MemoryState(lapses = -1) }
    }

    @Test
    fun `an interval out of range is rejected`() {
        assertFailsWith<IllegalArgumentException> { MemoryState(intervalDays = 0) }
        assertFailsWith<IllegalArgumentException> { MemoryState(intervalDays = MemoryState.MAX_INTERVAL_DAYS + 1) }
    }

    @Test
    fun `an ease factor under the minimum is rejected`() {
        assertFailsWith<IllegalArgumentException> { MemoryState(easeFactor = 1.29) }
    }

    @Test
    fun `a non finite ease factor is rejected`() {
        assertFailsWith<IllegalArgumentException> { MemoryState(easeFactor = Double.NaN) }
        assertFailsWith<IllegalArgumentException> { MemoryState(easeFactor = Double.POSITIVE_INFINITY) }
        assertFailsWith<IllegalArgumentException> { MemoryState(easeFactor = Double.NEGATIVE_INFINITY) }
    }

    @Test
    fun `a Leitner box out of range is rejected`() {
        assertFailsWith<IllegalArgumentException> { MemoryState(leitnerBox = -1) }
        assertFailsWith<IllegalArgumentException> { MemoryState(leitnerBox = 5) }
    }

    @Test
    fun `remembering adds a repetition and sets the interval`() {
        val memory = MemoryState(repetitions = 2, lapses = 1).remembered(10)
        assertEquals(3, memory.repetitions)
        assertEquals(1, memory.lapses)
        assertEquals(10, memory.intervalDays)
    }

    @Test
    fun `forgetting resets repetitions and adds a lapse`() {
        val memory = MemoryState(repetitions = 4, lapses = 1).forgotten(1)
        assertEquals(0, memory.repetitions)
        assertEquals(2, memory.lapses)
        assertEquals(1, memory.intervalDays)
    }

    @Test
    fun `the new interval never goes under one day`() {
        assertEquals(1, MemoryState().remembered(0).intervalDays)
        assertEquals(1, MemoryState().forgotten(-5).intervalDays)
    }

    @Test
    fun `the new interval never goes over the maximum`() {
        assertEquals(MemoryState.MAX_INTERVAL_DAYS, MemoryState().remembered(Int.MAX_VALUE).intervalDays)
        assertEquals(MemoryState.MAX_INTERVAL_DAYS, MemoryState().forgotten(Int.MAX_VALUE).intervalDays)
    }

    @Test
    fun `a new memory has no FSRS memory`() {
        assertNull(MemoryState().fsrs)
    }

    @Test
    fun `a new memory was never practiced`() {
        assertTrue(MemoryState().neverPracticed)
    }

    @Test
    fun `a repetition or a lapse counts as practice`() {
        assertFalse(MemoryState(repetitions = 1).neverPracticed)
        assertFalse(MemoryState(lapses = 1).neverPracticed)
    }

    private companion object {
        const val TOLERANCE = 1e-9
    }
}
