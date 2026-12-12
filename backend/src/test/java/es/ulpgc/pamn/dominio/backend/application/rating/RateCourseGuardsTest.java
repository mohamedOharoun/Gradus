package es.ulpgc.pamn.dominio.backend.application.rating;

import es.ulpgc.pamn.dominio.backend.application.course.AdjustableClock;
import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.progress.InMemoryEnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingOutcome.CourseNotFound;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingOutcome.NotEnrolled;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingOutcome.OwnCourse;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingOutcome.Rejected;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * Valorar rechazado: curso inexistente (404), curso propio (403), sin inscripción (403) y nota inválida (400),
 * siempre en ese orden (decisión N y D1), y sin guardar nada.
 */
class RateCourseGuardsTest {

    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryRatingRepository ratings = new InMemoryRatingRepository();
    private final InMemoryEnrollmentRepository enrollments = new InMemoryEnrollmentRepository();
    private final RateCourse rateCourse =
            new RateCourse(courses, ratings, enrollments, new AdjustableClock(START));

    @BeforeEach
    void aCourseIsPublished() {
        courses.create(COURSE_ID, AUTHOR, draft());
        enrollments.enroll(READER_1, COURSE_ID);
    }

    @Test
    void anUnknownCourseIsNotFound() {
        assertEquals(new CourseNotFound(UNKNOWN_COURSE_ID), rateCourse.rate(READER_1, UNKNOWN_COURSE_ID, 4.5));
    }

    @Test
    void theAuthorCannotRateTheirOwnCourse() {
        assertEquals(new OwnCourse(COURSE_ID), rateCourse.rate(AUTHOR.id(), COURSE_ID, 4.5));
    }

    @Test
    void anInvalidScoreIsRejectedWithInvalidRatingOnStars() {
        Rejected rejected = assertInstanceOf(Rejected.class, rateCourse.rate(READER_1, COURSE_ID, 4.3));

        assertEquals(1, rejected.errors().size());
        ValidationError error = rejected.errors().getFirst();
        assertEquals("stars", error.field());
        assertEquals(ErrorCode.INVALID_RATING, error.code());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(doubles = {0, -1, 5.5, 4.3, Double.NaN, Double.POSITIVE_INFINITY})
    void everyValueOutsideTheScaleIsRejected(Double stars) {
        assertInstanceOf(Rejected.class, rateCourse.rate(READER_1, COURSE_ID, stars));
    }

    @Test
    void nothingIsStoredWhenTheCourseDoesNotExist() {
        rateCourse.rate(READER_1, UNKNOWN_COURSE_ID, 4.5);

        assertEquals(0, ratings.ratingCount());
    }

    @Test
    void nothingIsStoredWhenTheAuthorRatesTheirOwnCourse() {
        rateCourse.rate(AUTHOR.id(), COURSE_ID, 4.5);

        assertEquals(0, ratings.ratingCount());
    }

    @Test
    void nothingIsStoredWhenTheScoreIsInvalid() {
        rateCourse.rate(READER_1, COURSE_ID, 4.3);

        assertEquals(0, ratings.ratingCount());
    }

    @Test
    void aRejectedScoreDoesNotOverwriteThePreviousOne() {
        rateCourse.rate(READER_1, COURSE_ID, 5.0);

        rateCourse.rate(READER_1, COURSE_ID, 4.3);

        assertEquals(Optional.of(new RatingScore(10)), ratings.find(COURSE_ID, READER_1));
    }

    @Test
    void anUnknownCourseWinsOverAnInvalidScore() {
        assertEquals(new CourseNotFound(UNKNOWN_COURSE_ID), rateCourse.rate(READER_1, UNKNOWN_COURSE_ID, 4.3));
    }

    @Test
    void anOwnCourseWinsOverAnInvalidScore() {
        assertEquals(new OwnCourse(COURSE_ID), rateCourse.rate(AUTHOR.id(), COURSE_ID, 4.3));
    }

    @Test
    void anUnknownCourseIsNotFoundEvenForTheAuthorOfAnotherCourse() {
        // Un curso que no existe no tiene autor: no hay nada que comparar con el solicitante.
        assertEquals(new CourseNotFound(UNKNOWN_COURSE_ID), rateCourse.rate(AUTHOR.id(), UNKNOWN_COURSE_ID, 4.5));
    }

    @Test
    void theErrorListHasNoOtherEntries() {
        Rejected rejected = assertInstanceOf(Rejected.class, rateCourse.rate(READER_1, COURSE_ID, null));

        assertEquals(List.of(ErrorCode.INVALID_RATING), rejected.errors().stream().map(ValidationError::code).toList());
    }

    @Test
    void aReaderNotEnrolledCannotRate() {
        assertEquals(new NotEnrolled(COURSE_ID), rateCourse.rate(READER_2, COURSE_ID, 4.5));
    }

    @Test
    void nothingIsStoredWhenTheReaderIsNotEnrolled() {
        rateCourse.rate(READER_2, COURSE_ID, 4.5);

        assertEquals(0, ratings.ratingCount());
    }

    @Test
    void beingEnrolledInAnotherCourseIsNotEnough() {
        enrollments.enroll(READER_2, OTHER_COURSE_ID);

        assertEquals(new NotEnrolled(COURSE_ID), rateCourse.rate(READER_2, COURSE_ID, 4.5));
    }

    @Test
    void anAuthorNotEnrolledGetsTheOwnCourseOutcome() {
        assertEquals(new OwnCourse(COURSE_ID), rateCourse.rate(AUTHOR.id(), COURSE_ID, 4.5));
    }

    @Test
    void anUnknownCourseWinsOverMissingEnrollment() {
        assertEquals(new CourseNotFound(UNKNOWN_COURSE_ID), rateCourse.rate(READER_2, UNKNOWN_COURSE_ID, 4.5));
    }

    @Test
    void missingEnrollmentWinsOverAnInvalidScore() {
        assertEquals(new NotEnrolled(COURSE_ID), rateCourse.rate(READER_2, COURSE_ID, 4.3));
    }

    @Test
    void anEnrolledReaderWithAnInvalidScoreIsRejected() {
        assertInstanceOf(Rejected.class, rateCourse.rate(READER_1, COURSE_ID, 4.3));
    }

    @Test
    void unenrollingKeepsTheRatingAlreadyMade() {
        rateCourse.rate(READER_1, COURSE_ID, 5.0);
        enrollments.delete(READER_1, COURSE_ID);

        assertEquals(Optional.of(new RatingScore(10)), ratings.find(COURSE_ID, READER_1));
    }
}
