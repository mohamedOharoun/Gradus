package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.course.AdjustableClock;
import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.CourseNotFound;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.OwnCourse;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.Rejected;
import es.ulpgc.pamn.dominio.backend.application.rating.InMemoryRatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.NAMES;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.START;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.UNKNOWN_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.draft;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * Publicar rechazado: curso inexistente (404), curso propio (403) y texto inválido (400), siempre en ese
 * orden, y sin guardar nada.
 */
class PublishOpinionGuardsTest {

    private static final String TOO_LONG = "a".repeat(501);

    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryOpinionRepository opinions =
            new InMemoryOpinionRepository(NAMES, new InMemoryRatingRepository());
    private final PublishOpinion publishOpinion = new PublishOpinion(courses, opinions, new AdjustableClock(START));

    @BeforeEach
    void aCourseIsPublished() {
        courses.create(COURSE_ID, AUTHOR, draft());
    }

    @Test
    void anUnknownCourseIsNotFound() {
        assertEquals(new CourseNotFound(UNKNOWN_COURSE_ID),
                publishOpinion.publish(READER_1, UNKNOWN_COURSE_ID, "Bien"));
        assertEquals(0, opinions.opinionCount());
    }

    @Test
    void theAuthorCannotOpineOnTheirOwnCourse() {
        assertEquals(new OwnCourse(COURSE_ID), publishOpinion.publish(AUTHOR.id(), COURSE_ID, "Bien"));
        assertEquals(0, opinions.opinionCount());
    }

    @Test
    void anUnknownCourseWinsOverAnInvalidText() {
        assertEquals(new CourseNotFound(UNKNOWN_COURSE_ID),
                publishOpinion.publish(READER_1, UNKNOWN_COURSE_ID, TOO_LONG));
    }

    @Test
    void anOwnCourseWinsOverAnInvalidText() {
        assertEquals(new OwnCourse(COURSE_ID), publishOpinion.publish(AUTHOR.id(), COURSE_ID, TOO_LONG));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\n\t"})
    void aMissingOrBlankTextIsRejected(String text) {
        Rejected rejected = assertInstanceOf(Rejected.class, publishOpinion.publish(READER_1, COURSE_ID, text));

        assertEquals(List.of(ErrorCode.INVALID_OPINION),
                rejected.errors().stream().map(ValidationError::code).toList());
        assertEquals("comment", rejected.errors().getFirst().field());
        assertEquals(0, opinions.opinionCount());
    }

    @Test
    void aRejectedEditKeepsThePreviousOpinion() {
        publishOpinion.publish(READER_1, COURSE_ID, "Bien");
        Optional<SavedOpinion> before = opinions.find(COURSE_ID, READER_1);

        assertInstanceOf(Rejected.class, publishOpinion.publish(READER_1, COURSE_ID, TOO_LONG));

        assertEquals(before, opinions.find(COURSE_ID, READER_1));
    }
}
