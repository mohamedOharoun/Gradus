package es.ulpgc.pamn.dominio.backend.application.rating;

import es.ulpgc.pamn.dominio.backend.application.course.AdjustableClock;
import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.progress.InMemoryEnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingOutcome.CourseNotFound;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingOutcome.Found;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.READER_2;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.START;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.UNKNOWN_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.draft;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Consultar la nota propia: «sin valorar» no es un error, solo un curso que no existe es 404. */
class FindMyRatingTest {

    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryRatingRepository ratings = new InMemoryRatingRepository();
    private final InMemoryEnrollmentRepository enrollments = new InMemoryEnrollmentRepository();
    private final RateCourse rateCourse = new RateCourse(courses, ratings, enrollments, new AdjustableClock(START));
    private final FindMyRating findMyRating = new FindMyRating(courses, ratings);

    @BeforeEach
    void aCourseIsPublished() {
        courses.create(COURSE_ID, AUTHOR, draft());
        List.of(READER_1, READER_2).forEach(reader -> enrollments.enroll(reader, COURSE_ID));
    }

    @Test
    void withoutRatingTheCourseTheAnswerIsEmpty() {
        assertEquals(new Found(Optional.empty()), findMyRating.find(READER_1, COURSE_ID));
    }

    @Test
    void afterRatingTheAnswerIsTheScore() {
        rateCourse.rate(READER_1, COURSE_ID, 4.5);

        assertEquals(new Found(Optional.of(new RatingScore(9))), findMyRating.find(READER_1, COURSE_ID));
    }

    @Test
    void anUnknownCourseIsNotFound() {
        assertEquals(new CourseNotFound(UNKNOWN_COURSE_ID), findMyRating.find(READER_1, UNKNOWN_COURSE_ID));
    }

    @Test
    void theAuthorOfTheCourseGetsAnEmptyAnswer() {
        // El autor no puede valorar su curso, pero preguntar no es un error.
        assertEquals(new Found(Optional.empty()), findMyRating.find(AUTHOR.id(), COURSE_ID));
    }

    @Test
    void aUserDoesNotSeeTheScoreOfAnother() {
        rateCourse.rate(READER_1, COURSE_ID, 4.5);

        assertEquals(new Found(Optional.empty()), findMyRating.find(READER_2, COURSE_ID));
    }

    @Test
    void afterRatingAgainTheAnswerIsTheNewScore() {
        rateCourse.rate(READER_1, COURSE_ID, 4.5);
        rateCourse.rate(READER_1, COURSE_ID, 2.0);

        assertEquals(new Found(Optional.of(new RatingScore(4))), findMyRating.find(READER_1, COURSE_ID));
    }

    @Test
    void askingStoresNothingAndChangesNoSummary() {
        findMyRating.find(READER_1, COURSE_ID);

        assertEquals(0, ratings.ratingCount());
        assertEquals(RatingSummary.NONE, ratings.summaryOf(COURSE_ID));
    }
}
