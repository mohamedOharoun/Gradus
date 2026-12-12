package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class VisibleAverageTest {

    private fun tenthsOf(average: Double): Int? = VisibleAverage.of(average)?.tenths

    private fun halvesOf(average: Double): Int? = VisibleAverage.of(average)?.halves

    // --- Redondeo a décimas (mitad hacia arriba, con tolerancia contra la precisión de Double) ---

    @Test
    fun average4point35RoundsUpToFortyFourTenths() = assertEquals(44, tenthsOf(4.35))

    @Test
    fun average4point25RoundsUpToFortyThreeTenths() = assertEquals(43, tenthsOf(4.25))

    @Test
    fun average4point95RoundsUpToFiftyTenths() = assertEquals(50, tenthsOf(4.95))

    @Test
    fun average4point333RoundsDownToFortyThreeTenths() = assertEquals(43, tenthsOf(4.333))

    @Test
    fun averageWithExactlyOneDecimalIsKept() = assertEquals(42, tenthsOf(4.2))

    @Test
    fun lowestAverageHalfStarIsFiveTenths() = assertEquals(5, tenthsOf(0.5))

    @Test
    fun highestAverageFiveIsFiftyTenths() = assertEquals(50, tenthsOf(5.0))

    @Test
    fun nullAverageHasNoVisibleNumber() = assertNull(VisibleAverage.of(null))

    // --- Valores raros: NaN e infinitos no tienen número; el resto se limita a 0..50 décimas ---

    @Test
    fun nanHasNoVisibleNumber() = assertNull(VisibleAverage.of(Double.NaN))

    @Test
    fun positiveInfinityHasNoVisibleNumber() = assertNull(VisibleAverage.of(Double.POSITIVE_INFINITY))

    @Test
    fun negativeInfinityHasNoVisibleNumber() = assertNull(VisibleAverage.of(Double.NEGATIVE_INFINITY))

    @Test
    fun averageAboveFiveIsClampedToFiftyTenths() = assertEquals(50, tenthsOf(7.3))

    @Test
    fun averageJustAboveFiveIsClampedToFiftyTenths() = assertEquals(50, tenthsOf(5.04))

    @Test
    fun hugeAverageIsClampedToFiftyTenths() = assertEquals(50, tenthsOf(1e300))

    @Test
    fun hugeNegativeAverageIsClampedToZeroTenths() = assertEquals(0, tenthsOf(-1e300))

    @Test
    fun negativeAverageIsClampedToZeroTenths() = assertEquals(0, tenthsOf(-1.0))

    @Test
    fun zeroAverageIsZeroTenths() = assertEquals(0, tenthsOf(0.0))

    // --- Medias estrellas desde la media visible: (tenths + 2) / 5 ---

    @Test
    fun visibleAverage4point2PaintsFourStars() = assertEquals(8, halvesOf(4.2))

    @Test
    fun visibleAverage4point3PaintsFourAndAHalfStars() = assertEquals(9, halvesOf(4.3))

    @Test
    fun visibleAverage4point7PaintsFourAndAHalfStars() = assertEquals(9, halvesOf(4.7))

    @Test
    fun visibleAverage4point8PaintsFiveStars() = assertEquals(10, halvesOf(4.8))

    @Test
    fun visibleAverageHalfStarPaintsOneHalf() = assertEquals(1, halvesOf(0.5))

    @Test
    fun visibleAverageFivePaintsTenHalves() = assertEquals(10, halvesOf(5.0))

    @Test
    fun visibleAverage0point25PaintsOneHalf() = assertEquals(1, halvesOf(0.25))

    @Test
    fun starsFollowTheVisibleNumberAndNotTheRawAverage() {
        // 4,249 se ve como 4,2 (4 estrellas) y 4,251 como 4,3 (4,5 estrellas): las estrellas
        // salen del número que ve el usuario, no de la media sin redondear.
        assertEquals(8, halvesOf(4.249))
        assertEquals(9, halvesOf(4.251))
    }

    // --- Igualdad por valor (como StarRating) ---

    @Test
    fun sameTenthsAreEqual() = assertEquals(VisibleAverage.of(4.3), VisibleAverage.of(4.31))

    @Test
    fun sameTenthsHaveSameHashCode() =
        assertEquals(VisibleAverage.of(4.3)!!.hashCode(), VisibleAverage.of(4.31)!!.hashCode())

    @Test
    fun differentTenthsAreNotEqual() = assertNotEquals(VisibleAverage.of(4.3), VisibleAverage.of(4.4))

    @Test
    fun visibleAverageIsNotEqualToOtherTypes() = assertNotEquals<Any?>(VisibleAverage.of(4.3), 43)

    @Test
    fun toStringShowsTheTenths() = assertEquals("VisibleAverage(tenths=43)", VisibleAverage.of(4.3)!!.toString())

    // --- Límites de la tolerancia: no debe redondear de más ni de menos ---

    @Test
    fun average4point349RoundsDownToFortyThreeTenths() = assertEquals(43, tenthsOf(4.349))

    @Test
    fun average4point34999999RoundsToFortyThreeTenths() = assertEquals(43, tenthsOf(4.34999999))

    @Test
    fun nullAverageHasNoHalves() = assertNull(VisibleAverage.of(null)?.halves)
}
