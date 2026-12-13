package es.ulpgc.pamn.dominio.backend.domain.rating;

import org.junit.jupiter.api.Test;

import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RatingSummaryTest {

    @Test
    void noneHasNoRatingsAndNoAverage() {
        assertEquals(0, RatingSummary.NONE.count());
        assertEquals(0, RatingSummary.NONE.halfStarSum());
        // Sin valoraciones no hay media: nunca 0, que sería una nota.
        assertEquals(OptionalDouble.empty(), RatingSummary.NONE.average());
    }

    @Test
    void averageIsNotRounded() {
        // 26 medias estrellas en 3 valoraciones = 13 estrellas / 3.
        assertEquals(OptionalDouble.of(4.333333333333333), new RatingSummary(3, 26).average());
    }

    @Test
    void averageOfASingleRatingIsThatRating() {
        assertEquals(OptionalDouble.of(4.5), new RatingSummary(1, 9).average());
    }

    @Test
    void acceptsRatingsThatAreAllTheLowest() {
        assertEquals(OptionalDouble.of(0.5), new RatingSummary(2, 2).average());
    }

    @Test
    void acceptsRatingsThatAreAllTheHighest() {
        assertEquals(OptionalDouble.of(5.0), new RatingSummary(2, 20).average());
    }

    @Test
    void countCannotBeNegative() {
        assertThrows(IllegalArgumentException.class, () -> new RatingSummary(-1, 0));
    }

    @Test
    void sumCannotBeBelowOneHalfStarPerRating() {
        assertThrows(IllegalArgumentException.class, () -> new RatingSummary(2, 1));
    }

    @Test
    void sumCannotBeAboveTenHalfStarsPerRating() {
        assertThrows(IllegalArgumentException.class, () -> new RatingSummary(2, 21));
    }

    @Test
    void noRatingsCannotHaveASum() {
        assertThrows(IllegalArgumentException.class, () -> new RatingSummary(0, 1));
    }
}
