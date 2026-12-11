package es.ulpgc.pamn.dominio.backend.domain.rating;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RatingDistributionTest {

    @ParameterizedTest
    @CsvSource({"1, 1", "2, 1", "3, 2", "4, 2", "5, 3", "6, 3", "7, 4", "8, 4", "9, 5", "10, 5"})
    void everyHalfStarFallsInItsUpperWholeStar(int halfStars, int bucket) {
        assertEquals(bucket, RatingDistribution.bucketFor(new RatingScore(halfStars)));
    }

    @Test
    void emptyHasNoRatingsInAnyBucket() {
        assertEquals(0, RatingDistribution.EMPTY.total());
        for (int star = 1; star <= 5; star++) {
            assertEquals(0, RatingDistribution.EMPTY.countOf(star));
        }
    }

    @Test
    void countOfReturnsTheBucketOfThatStar() {
        RatingDistribution distribution = new RatingDistribution(1, 2, 3, 4, 5);

        for (int star = 1; star <= 5; star++) {
            assertEquals(star, distribution.countOf(star));
        }
    }

    @Test
    void totalAddsTheFiveBuckets() {
        assertEquals(15, new RatingDistribution(1, 2, 3, 4, 5).total());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 6})
    void thereIsNoBucketOutsideOneToFive(int star) {
        assertThrows(IllegalArgumentException.class, () -> RatingDistribution.EMPTY.countOf(star));
    }

    @ParameterizedTest
    @CsvSource({"-1, 0, 0, 0, 0", "0, -1, 0, 0, 0", "0, 0, -1, 0, 0", "0, 0, 0, -1, 0", "0, 0, 0, 0, -1"})
    void noBucketCanBeNegative(long stars1, long stars2, long stars3, long stars4, long stars5) {
        assertThrows(IllegalArgumentException.class,
                () -> new RatingDistribution(stars1, stars2, stars3, stars4, stars5));
    }

    @Test
    void ofPutsEveryCountInItsBucket() {
        assertEquals(new RatingDistribution(1, 2, 3, 4, 5),
                RatingDistribution.of(Map.of(1, 1L, 2, 2L, 3, 3L, 4, 4L, 5, 5L)));
    }

    @Test
    void ofFillsTheMissingBucketsWithZero() {
        // Así lo devuelve un GROUP BY: las bandas sin votos no tienen fila.
        assertEquals(new RatingDistribution(0, 7, 0, 0, 2), RatingDistribution.of(Map.of(2, 7L, 5, 2L)));
    }

    @Test
    void ofNothingIsEmpty() {
        assertEquals(RatingDistribution.EMPTY, RatingDistribution.of(Map.of()));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6, 10})
    void ofRejectsAStarOutsideOneToFive(int star) {
        // No se ignora: perdería votos y la suma dejaría de cuadrar con el número de valoraciones.
        assertThrows(IllegalArgumentException.class, () -> RatingDistribution.of(Map.of(star, 1L)));
    }

    @Test
    void ofRejectsANegativeCount() {
        assertThrows(IllegalArgumentException.class, () -> RatingDistribution.of(Map.of(3, -1L)));
    }
}
