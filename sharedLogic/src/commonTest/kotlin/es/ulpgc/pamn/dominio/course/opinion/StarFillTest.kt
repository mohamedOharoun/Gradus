package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class StarFillTest {

    private val full = StarFill.FULL
    private val half = StarFill.HALF
    private val empty = StarFill.EMPTY

    @Test
    fun halves0PaintsFiveEmptyStars() =
        assertEquals(listOf(empty, empty, empty, empty, empty), StarFill.row(0))

    @Test
    fun halves1PaintsHalfThenFourEmpty() =
        assertEquals(listOf(half, empty, empty, empty, empty), StarFill.row(1))

    @Test
    fun halves2PaintsOneFullThenFourEmpty() =
        assertEquals(listOf(full, empty, empty, empty, empty), StarFill.row(2))

    @Test
    fun halves7PaintsThreeFullThenHalfThenEmpty() =
        assertEquals(listOf(full, full, full, half, empty), StarFill.row(7))

    @Test
    fun halves9PaintsFourFullAndOneHalf() =
        assertEquals(listOf(full, full, full, full, half), StarFill.row(9))

    @Test
    fun halves10PaintsFiveFullStars() =
        assertEquals(listOf(full, full, full, full, full), StarFill.row(10))

    @Test
    fun negativeHalvesAreClampedToFiveEmptyStars() =
        assertEquals(listOf(empty, empty, empty, empty, empty), StarFill.row(-1))

    @Test
    fun halvesAboveTenAreClampedToFiveFullStars() =
        assertEquals(listOf(full, full, full, full, full), StarFill.row(11))

    @Test
    fun rowAlwaysHasFiveStars() {
        for (halves in -2..12) assertEquals(5, StarFill.row(halves).size)
    }

    @Test
    fun starRatingPaintsFromItsHalves() {
        val rating = assertNotNull(StarRating.of(3.5))
        assertEquals(listOf(full, full, full, half, empty), StarFill.row(rating))
    }

    @Test
    fun lowestStarRatingPaintsOneHalf() =
        assertEquals(listOf(half, empty, empty, empty, empty), StarFill.row(assertNotNull(StarRating.of(0.5))))

    @Test
    fun highestStarRatingPaintsFiveFull() =
        assertEquals(listOf(full, full, full, full, full), StarFill.row(assertNotNull(StarRating.of(5.0))))

    @Test
    fun visibleAveragePaintsFromItsHalves() {
        val average = assertNotNull(VisibleAverage.of(4.3))
        assertEquals(listOf(full, full, full, full, half), average.starFill)
    }
}
