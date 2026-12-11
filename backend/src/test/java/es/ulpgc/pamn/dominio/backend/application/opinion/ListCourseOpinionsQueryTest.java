package es.ulpgc.pamn.dominio.backend.application.opinion;

import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.CourseNotFound;
import es.ulpgc.pamn.dominio.backend.application.opinion.OpinionOutcome.InvalidQuery;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.UUID;

import static es.ulpgc.pamn.dominio.backend.application.opinion.OpinionFixtures.UNKNOWN_COURSE_ID;
import static es.ulpgc.pamn.dominio.backend.domain.course.PublishedCourses.COURSE_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Parámetros inválidos (400) antes que el curso inexistente (404). */
class ListCourseOpinionsQueryTest extends ListCourseOpinionsScenario {

    private List<String> invalidFields(UUID course, String sort, String page, String size) {
        InvalidQuery invalid = assertInstanceOf(InvalidQuery.class,
                listCourseOpinions.list(course, new ListOpinionsQuery(sort, page, size)));
        invalid.errors().forEach(error -> assertEquals(ErrorCode.INVALID_PARAMETER, error.code()));
        return invalid.errors().stream().map(ValidationError::field).toList();
    }

    @ParameterizedTest
    @CsvSource({"Recent, 0, 20, sort", "recent, -1, 20, page", "recent, 0, 0, size", "recent, 0, 101, size"})
    void eachInvalidParameterIsReported(String sort, String page, String size, String field) {
        assertEquals(List.of(field), invalidFields(COURSE_ID, sort, page, size));
    }

    @Test
    void allTheErrorsAreReportedInOrder() {
        assertEquals(List.of("sort", "page", "size"), invalidFields(COURSE_ID, "best", "x", "0"));
    }

    @Test
    void theParametersAreCheckedBeforeTheCourse() {
        assertEquals(List.of("sort"), invalidFields(UNKNOWN_COURSE_ID, "best", null, null));
    }

    @Test
    void anUnknownCourseIsNotFound() {
        assertEquals(new CourseNotFound(UNKNOWN_COURSE_ID),
                listCourseOpinions.list(UNKNOWN_COURSE_ID, new ListOpinionsQuery(null, null, null)));
    }

    @Test
    void theDependenciesTheCourseAndTheQueryAreRequired() {
        ListOpinionsQuery query = new ListOpinionsQuery(null, null, null);

        assertThrows(NullPointerException.class, () -> new ListCourseOpinions(null, ratings, opinions));
        assertThrows(NullPointerException.class, () -> new ListCourseOpinions(courses, null, opinions));
        assertThrows(NullPointerException.class, () -> new ListCourseOpinions(courses, ratings, null));
        assertThrows(NullPointerException.class, () -> listCourseOpinions.list(null, query));
        assertThrows(NullPointerException.class, () -> listCourseOpinions.list(COURSE_ID, null));
    }
}
