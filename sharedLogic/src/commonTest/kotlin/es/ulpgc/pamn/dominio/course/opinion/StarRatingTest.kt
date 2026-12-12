package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class StarRatingTest {

    @Test
    fun acceptsEveryHalfStepFromHalfToFive() {
        val values = (1..10).map { it / 2.0 }
        values.forEach { assertNotNull(StarRating.of(it), "debería aceptar $it") }
    }

    @Test
    fun rejectsZeroAndNegatives() {
        listOf(0.0, -0.5, -1.0, -5.0).forEach { assertNull(StarRating.of(it), "debería rechazar $it") }
    }

    @Test
    fun rejectsValuesAboveFive() {
        listOf(5.5, 6.0, 10.0).forEach { assertNull(StarRating.of(it), "debería rechazar $it") }
    }

    @Test
    fun rejectsValuesOffTheHalfStepScale() {
        listOf(0.25, 4.3, 4.75, 2.9).forEach { assertNull(StarRating.of(it), "debería rechazar $it") }
    }

    @Test
    fun rejectsNotANumberAndInfinity() {
        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)
            .forEach { assertNull(StarRating.of(it)) }
    }

    @Test
    fun valueReturnsTheOriginalDouble() {
        assertEquals(4.5, StarRating.of(4.5)?.value)
        assertEquals(0.5, StarRating.of(0.5)?.value)
        assertEquals(5.0, StarRating.of(5.0)?.value)
    }

    @Test
    fun halvesCountsHalfStars() {
        assertEquals(1, StarRating.of(0.5)?.halves)
        assertEquals(7, StarRating.of(3.5)?.halves)
        assertEquals(10, StarRating.of(5.0)?.halves)
    }

    @Test
    fun fromWholeAcceptsOneToFive() {
        (1..5).forEach { assertEquals(it.toDouble(), StarRating.fromWhole(it)?.value) }
    }

    @Test
    fun fromWholeRejectsOutOfRange() {
        listOf(-1, 0, 6, 10).forEach { assertNull(StarRating.fromWhole(it), "debería rechazar $it") }
    }

    @Test
    fun equalRatingsAreEqual() {
        assertEquals(StarRating.of(3.0), StarRating.fromWhole(3))
    }

    @Test
    fun differentRatingsAreNotEqual() {
        assertNotEquals(StarRating.of(3.0), StarRating.of(3.5))
    }

    @Test
    fun toStringShowsTheValue() {
        assertEquals("StarRating(3.5)", StarRating.of(3.5).toString())
    }

    @Test
    fun hashCodeIsConsistentWithEquals() {
        assertEquals(StarRating.of(4.0).hashCode(), StarRating.fromWhole(4).hashCode())
    }
}
