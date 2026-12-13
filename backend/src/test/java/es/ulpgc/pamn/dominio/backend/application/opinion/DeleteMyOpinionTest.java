package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.CourseNotFound;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.Deleted;
import es.ulpgc.pamn.dominio.backend.application.rating.InMemoryRatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import es.ulpgc.pamn.dominio.backend.domain.rating.RatingScore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.NAMES;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.OTHER_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_2;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.START;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.UNKNOWN_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.draft;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Borrar la opinión propia: idempotente y sin tocar nada más. */
class DeleteMyOpinionTest {

    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryRatingRepository ratings = new InMemoryRatingRepository();
    private final InMemoryOpinionRepository opinions = new InMemoryOpinionRepository(NAMES, ratings);
    private final DeleteMyOpinion deleteMyOpinion = new DeleteMyOpinion(courses, opinions);

    @BeforeEach
    void aCourseIsPublished() {
        courses.create(COURSE_ID, AUTHOR, draft());
    }

    private void opine(UUID course, UUID user) {
        opinions.save(course, user, new OpinionComment("Bien"), START);
    }

    @Test
    void theOpinionIsDeleted() {
        opine(COURSE_ID, READER_1);

        assertEquals(new Deleted(), deleteMyOpinion.delete(READER_1, COURSE_ID));
        assertEquals(Optional.empty(), opinions.find(COURSE_ID, READER_1));
    }

    @Test
    void deletingWithoutAnOpinionAlsoSucceeds() {
        assertEquals(new Deleted(), deleteMyOpinion.delete(READER_1, COURSE_ID));
        assertEquals(new Deleted(), deleteMyOpinion.delete(AUTHOR.id(), COURSE_ID));
    }

    @Test
    void anUnknownCourseIsNotFound() {
        opine(COURSE_ID, READER_1);

        assertEquals(new CourseNotFound(UNKNOWN_COURSE_ID), deleteMyOpinion.delete(READER_1, UNKNOWN_COURSE_ID));
        assertEquals(1, opinions.opinionCount());
    }

    @Test
    void theRatingOfTheUserStays() {
        ratings.save(COURSE_ID, READER_1, new RatingScore(9), START);
        opine(COURSE_ID, READER_1);

        deleteMyOpinion.delete(READER_1, COURSE_ID);

        assertEquals(Optional.of(new RatingScore(9)), ratings.find(COURSE_ID, READER_1));
    }

    @Test
    void otherUsersAndCoursesKeepTheirOpinions() {
        opine(COURSE_ID, READER_1);
        opine(COURSE_ID, READER_2);
        opine(OTHER_COURSE_ID, READER_1);

        deleteMyOpinion.delete(READER_1, COURSE_ID);

        assertEquals(2, opinions.opinionCount());
        assertEquals(Optional.empty(), opinions.find(COURSE_ID, READER_1));
    }
}
