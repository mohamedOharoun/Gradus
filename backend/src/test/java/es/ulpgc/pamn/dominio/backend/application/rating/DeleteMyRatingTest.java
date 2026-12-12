package es.ulpgc.pamn.dominio.backend.application.rating;

import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.opinion.InMemoryOpinionRepository;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingOutcome.CourseNotFound;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingOutcome.Deleted;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingDistribution;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.OTHER_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.READER_2;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.START;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.UNKNOWN_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.draft;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Borrar la nota propia: idempotente, solo la de ese usuario y curso, y sin tocar la opinión. */
class DeleteMyRatingTest {

    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryRatingRepository ratings = new InMemoryRatingRepository();
    private final DeleteMyRating deleteMyRating = new DeleteMyRating(courses, ratings);

    @BeforeEach
    void aCourseIsPublished() {
        courses.create(COURSE_ID, AUTHOR, draft());
    }

    @Test
    void theRatingIsDeleted() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(9), START);

        assertEquals(new Deleted(), deleteMyRating.delete(READER_1, COURSE_ID));
        assertEquals(Optional.empty(), ratings.find(COURSE_ID, READER_1));
    }

    @Test
    void deletingWithoutARatingAlsoSucceeds() {
        assertEquals(new Deleted(), deleteMyRating.delete(READER_1, COURSE_ID));
        assertEquals(new Deleted(), deleteMyRating.delete(AUTHOR.id(), COURSE_ID));
    }

    @Test
    void deletingTwiceKeepsTheSameState() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(9), START);

        deleteMyRating.delete(READER_1, COURSE_ID);

        assertEquals(new Deleted(), deleteMyRating.delete(READER_1, COURSE_ID));
        assertEquals(0, ratings.ratingCount());
    }

    @Test
    void anUnknownCourseIsNotFound() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(9), START);

        assertEquals(new CourseNotFound(UNKNOWN_COURSE_ID), deleteMyRating.delete(READER_1, UNKNOWN_COURSE_ID));
        assertEquals(1, ratings.ratingCount());
    }

    @Test
    void onlyTheRatingOfThatUserAndCourseIsDeleted() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(9), START);
        ratings.save(COURSE_ID, READER_2, new RatingScore(7), START);
        ratings.save(OTHER_COURSE_ID, READER_1, new RatingScore(5), START);

        deleteMyRating.delete(READER_1, COURSE_ID);

        assertEquals(2, ratings.ratingCount());
        assertEquals(Optional.of(new RatingScore(7)), ratings.find(COURSE_ID, READER_2));
        assertEquals(Optional.of(new RatingScore(5)), ratings.find(OTHER_COURSE_ID, READER_1));
    }

    @Test
    void theOpinionOfTheUserStays() {
        InMemoryOpinionRepository opinions = new InMemoryOpinionRepository(Map.of(), ratings);
        ratings.save(COURSE_ID, READER_1, new RatingScore(9), START);
        opinions.save(COURSE_ID, READER_1, new OpinionComment("Bien"), START);

        deleteMyRating.delete(READER_1, COURSE_ID);

        assertTrue(opinions.find(COURSE_ID, READER_1).isPresent());
    }

    @Test
    void theSummaryAndTheDistributionAreRecalculated() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(10), START);
        ratings.save(COURSE_ID, READER_2, new RatingScore(6), START);

        deleteMyRating.delete(READER_1, COURSE_ID);

        assertEquals(new RatingSummary(1, 6), ratings.summaryOf(COURSE_ID));
        assertEquals(new RatingDistribution(0, 0, 1, 0, 0), ratings.distributionOf(COURSE_ID));
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> new DeleteMyRating(null, ratings));
        assertThrows(NullPointerException.class, () -> new DeleteMyRating(courses, null));
        assertThrows(NullPointerException.class, () -> deleteMyRating.delete(null, COURSE_ID));
        assertThrows(NullPointerException.class, () -> deleteMyRating.delete(READER_1, null));
    }
}
