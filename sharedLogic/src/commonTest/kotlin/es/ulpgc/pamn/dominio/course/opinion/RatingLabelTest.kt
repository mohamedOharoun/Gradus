package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class RatingLabelTest {

    private fun labelOf(value: Double) = RatingLabel.from(assertNotNull(StarRating.of(value)))

    @Test
    fun oneStarIsVeryBad() = assertEquals(RatingLabel.VERY_BAD, labelOf(1.0))

    @Test
    fun twoStarsIsBad() = assertEquals(RatingLabel.BAD, labelOf(2.0))

    @Test
    fun threeStarsIsOkay() = assertEquals(RatingLabel.OKAY, labelOf(3.0))

    @Test
    fun fourStarsIsGood() = assertEquals(RatingLabel.GOOD, labelOf(4.0))

    @Test
    fun fiveStarsIsExcellent() = assertEquals(RatingLabel.EXCELLENT, labelOf(5.0))

    @Test
    fun halfStarRoundsUpToVeryBad() = assertEquals(RatingLabel.VERY_BAD, labelOf(0.5))

    @Test
    fun oneAndAHalfRoundsUpToBad() = assertEquals(RatingLabel.BAD, labelOf(1.5))

    @Test
    fun twoAndAHalfRoundsUpToOkay() = assertEquals(RatingLabel.OKAY, labelOf(2.5))

    @Test
    fun threeAndAHalfRoundsUpToGood() = assertEquals(RatingLabel.GOOD, labelOf(3.5))

    @Test
    fun fourAndAHalfRoundsUpToExcellent() = assertEquals(RatingLabel.EXCELLENT, labelOf(4.5))

    @Test
    fun wholeSheetStarsMapOneToOne() {
        val labels = (1..5).map { RatingLabel.from(assertNotNull(StarRating.fromWhole(it))) }
        assertEquals(RatingLabel.entries, labels)
    }
}
