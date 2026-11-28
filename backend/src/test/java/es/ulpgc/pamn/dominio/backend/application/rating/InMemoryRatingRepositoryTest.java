package es.ulpgc.pamn.dominio.backend.application.rating;

import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.OTHER_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.READER_2;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.START;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.UNKNOWN_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Contrato de {@link RatingRepository#summariesOf}: varios cursos en una sola consulta. */
class InMemoryRatingRepositoryTest {

    private final InMemoryRatingRepository ratings = new InMemoryRatingRepository();

    @Test
    void emptyCollectionReturnsEmptyMap() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(8), START);

        assertEquals(Map.of(), ratings.summariesOf(List.of()));
    }

    @Test
    void unratedCoursesAreIncludedWithNone() {
        Map<UUID, RatingSummary> summaries = ratings.summariesOf(List.of(COURSE_ID, OTHER_COURSE_ID));

        assertEquals(
                Map.of(COURSE_ID, RatingSummary.NONE, OTHER_COURSE_ID, RatingSummary.NONE),
                summaries);
    }

    @Test
    void mixesRatedAndUnratedCoursesInOneCall() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(9), START);
        ratings.save(COURSE_ID, READER_2, new RatingScore(8), START);
        ratings.save(OTHER_COURSE_ID, READER_1, new RatingScore(6), START);

        Map<UUID, RatingSummary> summaries =
                ratings.summariesOf(List.of(COURSE_ID, OTHER_COURSE_ID, UNKNOWN_COURSE_ID));

        assertEquals(
                Map.of(
                        COURSE_ID, new RatingSummary(2, 17),
                        OTHER_COURSE_ID, new RatingSummary(1, 6),
                        UNKNOWN_COURSE_ID, RatingSummary.NONE),
                summaries);
    }

    @Test
    void excludesRatedCoursesThatWereNotRequested() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(10), START);
        ratings.save(OTHER_COURSE_ID, READER_1, new RatingScore(4), START);

        Map<UUID, RatingSummary> summaries = ratings.summariesOf(Set.of(COURSE_ID));

        assertEquals(Map.of(COURSE_ID, new RatingSummary(1, 10)), summaries);
        assertFalse(summaries.containsKey(OTHER_COURSE_ID));
    }

    @Test
    void duplicateCourseIdsProduceOneEntryWithoutFailing() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(7), START);

        Map<UUID, RatingSummary> summaries = ratings.summariesOf(List.of(COURSE_ID, COURSE_ID));

        assertEquals(Map.of(COURSE_ID, new RatingSummary(1, 7)), summaries);
    }

    @Test
    void reflectsReplacedRatingAfterUpsert() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(9), START);
        ratings.save(COURSE_ID, READER_1, new RatingScore(5), START.plusSeconds(60));

        assertEquals(Map.of(COURSE_ID, new RatingSummary(1, 5)), ratings.summariesOf(List.of(COURSE_ID)));
    }
}
