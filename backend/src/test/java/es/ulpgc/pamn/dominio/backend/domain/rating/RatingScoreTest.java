package es.ulpgc.pamn.dominio.backend.domain.rating;

import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertFailure;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertSuccess;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.codesFor;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RatingScoreTest {

    @Test
    void acceptsTheLowestRating() {
        RatingScore score = assertSuccess(RatingScore.of(0.5));

        assertEquals(1, score.halfStars());
        assertEquals(0.5, score.value());
    }

    @Test
    void acceptsTheHighestRating() {
        RatingScore score = assertSuccess(RatingScore.of(5.0));

        assertEquals(10, score.halfStars());
        assertEquals(5.0, score.value());
    }

    @Test
    void storesStarsAsHalfStars() {
        RatingScore score = assertSuccess(RatingScore.of(4.5));

        assertEquals(9, score.halfStars());
        assertEquals(4.5, score.value());
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 3.5, 4.0, 4.5, 5.0})
    void everyHalfStepRoundTrips(double stars) {
        RatingScore score = assertSuccess(RatingScore.of(stars));

        assertEquals(stars, score.value());
        assertEquals((int) (stars * 2), score.halfStars());
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, -1, -0.5, 5.5, 4.3, 0.25})
    void rejectsValuesOutsideTheScale(double stars) {
        // 0 no existe en la escala: no se confunde con «sin valorar». 4.3 y 0.25 no son pasos de 0,5.
        assertOnlyInvalidRating(assertFailure(RatingScore.of(stars)));
    }

    @ParameterizedTest
    @NullSource
    void rejectsAMissingRating(Double stars) {
        // null es el campo ausente en el JSON.
        assertOnlyInvalidRating(assertFailure(RatingScore.of(stars)));
    }

    @ParameterizedTest
    @ValueSource(doubles = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void rejectsValuesThatAreNotFiniteNumbers(double stars) {
        assertOnlyInvalidRating(assertFailure(RatingScore.of(stars)));
    }

    @Test
    void acceptsADecimalThatIsExactlyHalfAStepInDouble() {
        // Decisión J: este literal es 4,5 en double, así que se acepta (es inofensivo).
        assertEquals(9, assertSuccess(RatingScore.of(4.50000000000000001)).halfStars());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 11})
    void cannotBeBuiltOutsideTheScale(int halfStars) {
        assertThrows(IllegalArgumentException.class, () -> new RatingScore(halfStars));
    }

    private static void assertOnlyInvalidRating(List<ValidationError> errors) {
        assertEquals(1, errors.size());
        assertEquals(List.of(ErrorCode.INVALID_RATING), codesFor("stars", errors));
    }
}
