package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class RatingSummaryTest {

    private val allKeys = listOf(1, 2, 3, 4, 5)

    @Test
    fun ofFillsMissingKeysWithZero() {
        val summary = RatingSummary.of(average = 4.5, count = 3, distribution = mapOf(5 to 2, 4 to 1))
        assertEquals(mapOf(1 to 0, 2 to 0, 3 to 0, 4 to 1, 5 to 2), summary.distribution)
    }

    @Test
    fun ofWithAnEmptyMapHasTheFiveKeys() {
        val summary = RatingSummary.of(average = null, count = 0, distribution = emptyMap())
        assertEquals(allKeys, summary.distribution.keys.sorted())
        assertEquals(0, summary.distribution.values.sum())
    }

    @Test
    fun ofIgnoresKeysOutOfRange() {
        val summary = RatingSummary.of(average = 3.0, count = 1, distribution = mapOf(0 to 9, 3 to 1, 6 to 9, -1 to 9))
        assertEquals(allKeys, summary.distribution.keys.sorted())
        assertEquals(mapOf(1 to 0, 2 to 0, 3 to 1, 4 to 0, 5 to 0), summary.distribution)
    }

    @Test
    fun averageCanBeNull() {
        assertNull(RatingSummary.of(average = null, count = 0, distribution = emptyMap()).average)
    }

    @Test
    fun keepsAverageAndCount() {
        val summary = RatingSummary.of(average = 4.333, count = 12, distribution = mapOf(4 to 12))
        assertEquals(4.333, summary.average)
        assertEquals(12, summary.count)
    }

    @Test
    fun emptyHasNoAverageNoCountAndZeroBars() {
        assertNull(RatingSummary.EMPTY.average)
        assertEquals(0, RatingSummary.EMPTY.count)
        assertEquals(mapOf(1 to 0, 2 to 0, 3 to 0, 4 to 0, 5 to 0), RatingSummary.EMPTY.distribution)
    }

    @Test
    fun constructorRejectsMissingKeys() {
        assertFailsWith<IllegalArgumentException> {
            RatingSummary(average = null, count = 0, distribution = mapOf(1 to 0))
        }
    }

    @Test
    fun constructorRejectsExtraKeys() {
        assertFailsWith<IllegalArgumentException> {
            RatingSummary(average = null, count = 0, distribution = allKeys.associateWith { 0 } + (6 to 0))
        }
    }

    @Test
    fun ofRejectsNegativeCountInTheDistribution() {
        assertFailsWith<IllegalArgumentException> {
            RatingSummary.of(average = 4.0, count = 1, distribution = mapOf(4 to -1))
        }
    }

    @Test
    fun ofRejectsNegativeCount() {
        assertFailsWith<IllegalArgumentException> {
            RatingSummary.of(average = 4.0, count = -1, distribution = mapOf(4 to 1))
        }
    }

    @Test
    fun zeroCountIsValid() {
        assertEquals(0, RatingSummary.of(average = null, count = 0, distribution = emptyMap()).count)
    }
}
