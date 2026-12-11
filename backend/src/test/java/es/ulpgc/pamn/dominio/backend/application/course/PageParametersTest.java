package es.ulpgc.pamn.dominio.backend.application.course;

import es.ulpgc.pamn.dominio.backend.domain.course.PageRequest;
import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.Result;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** La paginación que comparten la búsqueda de cursos y el listado de opiniones. */
class PageParametersTest {

    private static List<String> invalidFields(String page, String size) {
        Result.Failure<?> failure = assertInstanceOf(Result.Failure.class, PageParameters.parse(page, size));
        failure.errors().forEach(error -> assertEquals(ErrorCode.INVALID_PARAMETER, error.code()));
        return failure.errors().stream().map(ValidationError::field).toList();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void missingParametersUseTheDefaults(String raw) {
        assertEquals(Result.success(PageRequest.first()), PageParameters.parse(raw, raw));
    }

    @Test
    void theNumbersAreReadWithoutSurroundingSpaces() {
        assertEquals(Result.success(new PageRequest(2, 5)), PageParameters.parse(" 2 ", "5 "));
    }

    @Test
    void theEdgesOfTheSizeAreAccepted() {
        assertEquals(Result.success(new PageRequest(0, 1)), PageParameters.parse("0", "1"));
        assertEquals(Result.success(new PageRequest(0, 100)), PageParameters.parse("0", "100"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "+1", "2.5", "a", "9999999999"})
    void aPageThatIsNotAWholeNumberIsInvalid(String page) {
        assertEquals(List.of("page"), invalidFields(page, "10"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "101", "-1", "diez"})
    void aSizeOutsideTheRangeIsInvalid(String size) {
        assertEquals(List.of("size"), invalidFields("0", size));
    }

    @Test
    void bothErrorsAreReportedPageFirst() {
        assertEquals(List.of("page", "size"), invalidFields("x", "0"));
    }
}
