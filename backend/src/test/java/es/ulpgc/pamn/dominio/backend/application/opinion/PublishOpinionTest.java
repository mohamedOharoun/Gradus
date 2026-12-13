package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.course.AdjustableClock;
import es.ulpgc.pamn.dominio.backend.application.course.InMemoryCourseRepository;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.Published;
import es.ulpgc.pamn.dominio.backend.application.progress.InMemoryEnrollmentRepository;
import es.ulpgc.pamn.dominio.backend.application.rating.InMemoryRatingRepository;
import es.ulpgc.pamn.dominio.backend.domain.opinion.OpinionComment;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.NAMES;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.OTHER_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_1;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.READER_2;
import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.START;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.draft;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** Publicar con éxito: qué se guarda, qué se devuelve y qué cambia al editar. */
class PublishOpinionTest {

    private static final Duration LATER = Duration.ofMinutes(5);

    private final InMemoryCourseRepository courses = new InMemoryCourseRepository();
    private final InMemoryOpinionRepository opinions =
            new InMemoryOpinionRepository(NAMES, new InMemoryRatingRepository());
    private final AdjustableClock clock = new AdjustableClock(START);
    private final InMemoryEnrollmentRepository enrollments = new InMemoryEnrollmentRepository();
    private final PublishOpinion publishOpinion = new PublishOpinion(courses, opinions, enrollments, clock);

    @BeforeEach
    void aCourseIsPublished() {
        courses.create(COURSE_ID, AUTHOR, draft());
        List.of(READER_1, READER_2).forEach(reader -> enrollments.enroll(reader, COURSE_ID));
    }

    private SavedOpinion publish(UUID user, UUID course, String text) {
        return assertInstanceOf(Published.class, publishOpinion.publish(user, course, text)).opinion();
    }

    private static SavedOpinion saved(String text, Duration created, Duration updated) {
        return new SavedOpinion(new OpinionComment(text), START.plus(created), START.plus(updated));
    }

    @Test
    void aNewOpinionIsCreatedAndUpdatedNow() {
        assertEquals(saved("Muy claro", Duration.ZERO, Duration.ZERO), publish(READER_1, COURSE_ID, "Muy claro"));
    }

    @Test
    void theOpinionIsStored() {
        SavedOpinion published = publish(READER_1, COURSE_ID, "Muy claro");

        assertEquals(Optional.of(published), opinions.find(COURSE_ID, READER_1));
    }

    @Test
    void theTextIsStoredWithoutSurroundingSpaces() {
        assertEquals("Muy claro", publish(READER_1, COURSE_ID, "  Muy claro\n").comment().value());
    }

    @Test
    void editingReplacesTheTextKeepsCreatedAtAndUpdatesUpdatedAt() {
        publish(READER_1, COURSE_ID, "Muy claro");
        clock.advance(LATER);

        SavedOpinion edited = publish(READER_1, COURSE_ID, "Mejorable");

        assertEquals(saved("Mejorable", Duration.ZERO, LATER), edited);
        assertEquals(Optional.of(edited), opinions.find(COURSE_ID, READER_1));
        assertEquals(1, opinions.opinionCount());
    }

    @Test
    void sendingTheSameTextAgainAlsoUpdatesUpdatedAt() {
        publish(READER_1, COURSE_ID, "Muy claro");
        clock.advance(LATER);

        assertEquals(saved("Muy claro", Duration.ZERO, LATER), publish(READER_1, COURSE_ID, "Muy claro"));
    }

    @Test
    void eachUserAndCourseHasItsOwnOpinion() {
        courses.create(OTHER_COURSE_ID, AUTHOR, draft());
        enrollments.enroll(READER_1, OTHER_COURSE_ID);
        publish(READER_1, COURSE_ID, "Uno");
        publish(READER_2, COURSE_ID, "Dos");
        publish(READER_1, OTHER_COURSE_ID, "Tres");

        assertEquals(3, opinions.opinionCount());
        assertEquals("Uno", opinions.find(COURSE_ID, READER_1).orElseThrow().comment().value());
    }
}
