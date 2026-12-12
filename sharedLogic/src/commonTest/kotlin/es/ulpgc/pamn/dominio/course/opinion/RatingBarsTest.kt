package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RatingBarsTest {

    private val tolerance = 1e-6f

    private fun summary(count: Int, one: Int = 0, two: Int = 0, three: Int = 0, four: Int = 0, five: Int = 0) =
        RatingSummary.of(
            average = null,
            count = count,
            distribution = mapOf(1 to one, 2 to two, 3 to three, 4 to four, 5 to five),
        )

    private fun assertBars(expected: List<Float>, actual: List<Float>) {
        assertEquals(expected.size, actual.size)
        expected.indices.forEach { assertEquals(expected[it], actual[it], tolerance, "barra $it") }
    }

    @Test
    fun barsAreFractionsOfTheSumOfTheFiveBars() =
        assertBars(listOf(0.5f, 0.25f, 0.125f, 0.125f, 0f), RatingBars.fractions(summary(8, one = 0, two = 1, three = 1, four = 2, five = 4)))

    @Test
    fun barsGoFromFiveStarsToOneStar() =
        assertBars(listOf(0.4f, 0.3f, 0.2f, 0.1f, 0f), RatingBars.fractions(summary(10, one = 0, two = 1, three = 2, four = 3, five = 4)))

    @Test
    fun zeroSumGivesAllZeroBars() =
        assertBars(listOf(0f, 0f, 0f, 0f, 0f), RatingBars.fractions(summary(0)))

    @Test
    fun zeroSumWithCountOutOfSyncGivesAllZeroBars() =
        assertBars(listOf(0f, 0f, 0f, 0f, 0f), RatingBars.fractions(summary(3)))

    @Test
    fun countGreaterThanTheSumDoesNotAffectTheBars() =
        assertBars(listOf(0.5f, 0.5f, 0f, 0f, 0f), RatingBars.fractions(summary(99, four = 1, five = 1)))

    @Test
    fun countLessThanTheSumDoesNotAffectTheBars() =
        assertBars(listOf(0.5f, 0.5f, 0f, 0f, 0f), RatingBars.fractions(summary(1, four = 1, five = 1)))

    @Test
    fun singleBarWithAllTheVotesIsOne() =
        assertBars(listOf(0f, 0f, 1f, 0f, 0f), RatingBars.fractions(summary(7, three = 7)))

    @Test
    fun barsAreAlwaysBetweenZeroAndOne() {
        val bars = RatingBars.fractions(summary(0, one = 3, two = 0, three = 9, four = 1, five = 100))
        assertTrue(bars.all { it in 0f..1f })
    }

    @Test
    fun barsOfANormalSplitAddUpToOneWithTolerance() {
        val bars = RatingBars.fractions(summary(7, one = 1, two = 1, three = 1, four = 2, five = 2))
        assertEquals(1f, bars.sum(), tolerance)
    }

    @Test
    fun emptySummaryGivesAllZeroBars() =
        assertBars(listOf(0f, 0f, 0f, 0f, 0f), RatingBars.fractions(RatingSummary.EMPTY))
}
