package es.ulpgc.pamn.dominio.backend.application.course;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.AUTHOR;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.draft;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@link CourseRepository#findAuthorId} en el repositorio falso; el de JDBC se prueba a mano (paso 3). */
class FindAuthorIdTest {

    private final InMemoryCourseRepository repository = new InMemoryCourseRepository();

    @Test
    void anExistingCourseGivesItsAuthorId() {
        repository.create(COURSE_ID, AUTHOR, draft());

        assertEquals(Optional.of(AUTHOR.id()), repository.findAuthorId(COURSE_ID));
    }

    @Test
    void anUnknownCourseGivesAnEmptyAnswer() {
        assertEquals(Optional.empty(), repository.findAuthorId(UUID.fromString("00000000-0000-0000-0000-0000000000ff")));
    }

    @Test
    void theAuthorDoesNotChangeWhenAVersionIsAppended() {
        // Es la premisa de la decisión D: los cursos no cambian de autor, así que comprobar y guardar es seguro.
        repository.create(COURSE_ID, AUTHOR, draft());
        repository.appendVersion(COURSE_ID, AUTHOR.id(), FindCourseTest.draft("v2"));

        assertEquals(Optional.of(AUTHOR.id()), repository.findAuthorId(COURSE_ID));
    }
}
