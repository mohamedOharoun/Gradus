package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.CourseNotFound;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.Found;
import es.ulpgc.pamn.dominio.backend.application.rating.InMemoryRatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.NAMES;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_2;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.START;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.UNKNOWN_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.draft;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Consultar la opinión propia: «sin opinar» no es un error, solo un curso que no existe es 404. */
class FindMyOpinionTest {

    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryOpinionRepository opinions =
            new InMemoryOpinionRepository(NAMES, new InMemoryRatingRepository());
    private final FindMyOpinion findMyOpinion = new FindMyOpinion(courses, opinions);

    @BeforeEach
    void aCourseIsPublished() {
        courses.create(COURSE_ID, AUTHOR, draft());
    }

    @Test
    void withoutAnOpinionTheAnswerIsEmpty() {
        assertEquals(new Found(Optional.empty()), findMyOpinion.find(READER_1, COURSE_ID));
    }

    @Test
    void afterOpiningTheAnswerIsTheOpinion() {
        SavedOpinion saved = opinions.save(COURSE_ID, READER_1, new OpinionComment("Bien"), START);

        assertEquals(new Found(Optional.of(saved)), findMyOpinion.find(READER_1, COURSE_ID));
    }

    @Test
    void theAuthorOfTheCourseGetsAnEmptyAnswer() {
        assertEquals(new Found(Optional.empty()), findMyOpinion.find(AUTHOR.id(), COURSE_ID));
    }

    @Test
    void aUserDoesNotSeeTheOpinionOfAnother() {
        opinions.save(COURSE_ID, READER_1, new OpinionComment("Bien"), START);

        assertEquals(new Found(Optional.empty()), findMyOpinion.find(READER_2, COURSE_ID));
    }

    @Test
    void anUnknownCourseIsNotFound() {
        assertEquals(new CourseNotFound(UNKNOWN_COURSE_ID), findMyOpinion.find(READER_1, UNKNOWN_COURSE_ID));
    }
}
