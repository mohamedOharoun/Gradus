package es.ulpgc.pamn.dominio.backend.application.rating;

import es.ulpgc.pamn.dominio.backend.application.course.AdjustableClock;
import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.progress.InMemoryEnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.application.rating.RatingOutcome.Rated;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.OTHER_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.READER_2;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.READER_3;
import static es.ulpgc.pamn.dominio.backend.application.rating.RatingFixtures.START;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.draft;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** Valorar con éxito: qué se guarda, qué se devuelve y cómo cambia al valorar otra vez. */
class RateCourseTest {

    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryRatingRepository ratings = new InMemoryRatingRepository();
    private final AdjustableClock clock = new AdjustableClock(START);
    private final InMemoryEnrollmentRepository enrollments = new InMemoryEnrollmentRepository();
    private final RateCourse rateCourse = new RateCourse(courses, ratings, enrollments, clock);

    @BeforeEach
    void aCourseIsPublished() {
        courses.create(COURSE_ID, AUTHOR, draft());
        List.of(READER_1, READER_2, READER_3).forEach(reader -> enrollments.enroll(reader, COURSE_ID));
    }

    private Rated rate(UUID user, UUID course, double stars) {
        return assertInstanceOf(Rated.class, rateCourse.rate(user, course, stars));
    }

    private Rated rate(UUID user, double stars) {
        return rate(user, COURSE_ID, stars);
    }

    @Test
    void ratingReturnsTheScoreAndASummaryThatIncludesIt() {
        Rated rated = rate(READER_1, 4.5);

        assertEquals(new RatingScore(9), rated.score());
        assertEquals(new RatingSummary(1, 9), rated.summary());
    }

    @Test
    void theScoreIsReturnedInStars() {
        assertEquals(4.5, rate(READER_1, 4.5).score().value());
    }

    @Test
    void withASingleRatingTheAverageIsThatScore() {
        assertEquals(4.5, rate(READER_1, 4.5).summary().average().orElseThrow());
    }

    @Test
    void theScoreIsStored() {
        rate(READER_1, 4.5);

        assertEquals(Optional.of(new RatingScore(9)), ratings.find(COURSE_ID, READER_1));
    }

    @Test
    void ratingAgainReplacesThePreviousScoreWithoutRaisingTheCount() {
        rate(READER_1, 5);

        Rated second = rate(READER_1, 3);

        assertEquals(1, second.summary().count());
        assertEquals(Optional.of(new RatingScore(6)), ratings.find(COURSE_ID, READER_1));
        assertEquals(1, ratings.ratingCount());
    }

    @Test
    void ratingAgainChangesTheAverage() {
        assertEquals(5.0, rate(READER_1, 5).summary().average().orElseThrow());

        assertEquals(3.0, rate(READER_1, 3).summary().average().orElseThrow());
    }

    @Test
    void sendingTheSameScoreTwiceLeavesTheSameState() {
        // Por eso la API usa PUT: repetir la petición no cambia nada.
        Rated first = rate(READER_1, 4.5);
        Rated second = rate(READER_1, 4.5);

        assertEquals(first, second);
        assertEquals(1, ratings.ratingCount());
    }

    @Test
    void ratedAtIsTheMomentOfTheRating() {
        rate(READER_1, 4);

        assertEquals(Optional.of(START), ratings.ratedAt(COURSE_ID, READER_1));
    }

    @Test
    void ratingAgainUpdatesRatedAt() {
        // El reloj se lee en cada valoración, no una sola vez al construir el caso de uso.
        rate(READER_1, 4);
        clock.advance(Duration.ofMinutes(5));

        rate(READER_1, 2);

        assertEquals(Optional.of(START.plus(Duration.ofMinutes(5))), ratings.ratedAt(COURSE_ID, READER_1));
    }

    @Test
    void scoresFromDifferentUsersAreAdded() {
        rate(READER_1, 4.5);
        rate(READER_2, 4);

        Rated third = rate(READER_3, 4.5);

        assertEquals(new RatingSummary(3, 26), third.summary());
        assertEquals(26 / 6.0, third.summary().average().orElseThrow());
    }

    @Test
    void theRatingsOfOneCourseDoNotAffectAnother() {
        courses.create(OTHER_COURSE_ID, AUTHOR, draft());
        enrollments.enroll(READER_1, OTHER_COURSE_ID);
        rate(READER_1, COURSE_ID, 5);

        Rated other = rate(READER_1, OTHER_COURSE_ID, 2);

        assertEquals(new RatingSummary(1, 4), other.summary());
        assertEquals(new RatingSummary(1, 10), ratings.summaryOf(COURSE_ID));
    }

    @Test
    void theEdgesOfTheScaleAreAccepted() {
        assertEquals(new RatingScore(1), rate(READER_1, 0.5).score());
        assertEquals(new RatingScore(10), rate(READER_2, 5).score());
    }
}
