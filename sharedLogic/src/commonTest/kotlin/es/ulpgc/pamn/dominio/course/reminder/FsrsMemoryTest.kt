package es.ulpgc.pamn.dominio.course.reminder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FsrsMemoryTest {

    @Test
    fun `the limits of both ranges are accepted`() {
        val lowest = FsrsMemory(stability = 0.01, difficulty = 1.0)
        val highest = FsrsMemory(stability = MemoryState.MAX_INTERVAL_DAYS.toDouble(), difficulty = 10.0)
        assertEquals(0.01, lowest.stability)
        assertEquals(10.0, highest.difficulty)
    }

    @Test
    fun `a stability under the minimum is rejected`() {
        assertFailsWith<IllegalArgumentException> { FsrsMemory(stability = 0.009, difficulty = 5.0) }
        assertFailsWith<IllegalArgumentException> { FsrsMemory(stability = 0.0, difficulty = 5.0) }
    }

    @Test
    fun `a stability over the maximum interval is rejected`() {
        assertFailsWith<IllegalArgumentException> {
            FsrsMemory(stability = MemoryState.MAX_INTERVAL_DAYS + 0.5, difficulty = 5.0)
        }
    }

    @Test
    fun `a difficulty out of range is rejected`() {
        assertFailsWith<IllegalArgumentException> { FsrsMemory(stability = 3.0, difficulty = 0.99) }
        assertFailsWith<IllegalArgumentException> { FsrsMemory(stability = 3.0, difficulty = 10.01) }
    }

    @Test
    fun `a stability that is not a number is rejected`() {
        assertFailsWith<IllegalArgumentException> { FsrsMemory(stability = Double.NaN, difficulty = 5.0) }
    }

    @Test
    fun `a difficulty that is not a number is rejected`() {
        assertFailsWith<IllegalArgumentException> { FsrsMemory(stability = 3.0, difficulty = Double.NaN) }
    }
}
