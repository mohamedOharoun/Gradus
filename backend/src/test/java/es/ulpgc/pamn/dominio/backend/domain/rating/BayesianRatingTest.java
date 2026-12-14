package es.ulpgc.pamn.dominio.backend.domain.rating;

import org.junit.jupiter.api.Test;

import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BayesianRatingTest {

    @Test
    void thePriorIsFiveVotesOfThreeAndAHalfStars() {
        assertEquals(5, BayesianRating.PRIOR_COUNT);
        assertEquals(7, BayesianRating.PRIOR_HALF_STARS);
    }

    @Test
    void aCourseWithoutRatingsHasNoScore() {
        assertEquals(OptionalDouble.empty(), BayesianRating.score(RatingSummary.NONE));
    }

    @Test
    void oneFiveStarVoteIsPulledTowardsThePrior() {
        assertEquals(3.75, BayesianRating.score(new RatingSummary(1, 10)).getAsDouble(), 1e-9);
    }

    @Test
    void manyVotesOfFourPointSevenBeatOneFiveStarVote() {
        double single = BayesianRating.score(new RatingSummary(1, 10)).getAsDouble();
        double many = BayesianRating.score(new RatingSummary(20, 188)).getAsDouble();

        assertEquals(4.46, many, 1e-9);
        assertEquals(true, many > single);
    }
}
