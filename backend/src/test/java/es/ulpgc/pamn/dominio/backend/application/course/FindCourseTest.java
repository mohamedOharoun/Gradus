package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.application.rating.InMemoryRatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseContent;
import es.ulpgc.pamn.dominio.backend.domain.course.CourseVersionDraft;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.application.course.PublishCourseTest.CLOCK;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.TestCourses.course;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FindCourseTest {

    static final UUID READER_1 = UUID.fromString("00000000-0000-0000-0000-000000000011");
    static final UUID READER_2 = UUID.fromString("00000000-0000-0000-0000-000000000012");
    static final UUID UNKNOWN_COURSE = UUID.fromString("00000000-0000-0000-0000-0000000000ff");

    private final InMemoryCourseRepository repository = new InMemoryCourseRepository();
    private final InMemoryRatingRepository ratings = new InMemoryRatingRepository();
    private final FindCourse findCourse = new FindCourse(repository, ratings);

    static CourseVersionDraft draft(String text) {
        return CourseVersionDraft.of(course().build(), new CourseContent(text), CLOCK.instant());
    }

    @BeforeEach
    void twoVersionsArePublished() {
        repository.create(COURSE_ID, AUTHOR, draft("v1"));
        repository.appendVersion(COURSE_ID, AUTHOR.id(), draft("v2"));
    }

    @Test
    void requiresARepositoryAndRatings() {
        assertThrows(NullPointerException.class, () -> new FindCourse(null, ratings));
        assertThrows(NullPointerException.class, () -> new FindCourse(repository, null));
    }

    @Test
    void theLatestVersionComesWithItsContent() {
        RatedCourseVersion found = findCourse.latest(COURSE_ID).orElseThrow();

        assertEquals("v2", found.version().content().text());
        assertEquals(2, found.version().summary().version());
        assertEquals(RatingSummary.NONE, found.rating());
    }

    @Test
    void anyPublishedVersionCanBeRead() {
        RatedCourseVersion found = findCourse.version(COURSE_ID, 1).orElseThrow();

        assertEquals("v1", found.version().content().text());
        assertEquals(RatingSummary.NONE, found.rating());
    }

    @Test
    void latestAndOlderVersionsCarryTheCourseRating() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(9), CLOCK.instant());
        ratings.save(COURSE_ID, READER_2, new RatingScore(8), CLOCK.instant());
        RatingSummary expected = new RatingSummary(2, 17);

        assertEquals(expected, findCourse.latest(COURSE_ID).orElseThrow().rating());
        assertEquals(expected, findCourse.version(COURSE_ID, 1).orElseThrow().rating());
    }

    @Test
    void anUnknownCourseOrVersionIsNotFound() {
        assertEquals(Optional.empty(), findCourse.latest(UNKNOWN_COURSE));
        assertEquals(Optional.empty(), findCourse.version(COURSE_ID, 3));
    }

    @Test
    void aVersionBelowOneDoesNotExist() {
        // §4.3: una versión que no es un entero positivo se responde como 404.
        assertEquals(Optional.empty(), findCourse.version(COURSE_ID, 0));
        assertEquals(Optional.empty(), findCourse.version(COURSE_ID, -1));
    }

    @Test
    void missingCourseOrVersionDoesNotQueryRatings() {
        FindCourse withoutRatingQueries = new FindCourse(repository, new NoRatingQueries());

        assertEquals(Optional.empty(), withoutRatingQueries.latest(UNKNOWN_COURSE));
        assertEquals(Optional.empty(), withoutRatingQueries.version(COURSE_ID, 3));
        assertEquals(Optional.empty(), withoutRatingQueries.version(COURSE_ID, 0));
        assertEquals(Optional.empty(), withoutRatingQueries.version(COURSE_ID, -1));
    }
}
