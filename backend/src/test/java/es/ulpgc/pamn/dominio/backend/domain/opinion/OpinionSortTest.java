package es.ulpgc.pamn.dominio.backend.domain.opinion;

import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertFailure;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertSuccess;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.codesFor;
import static org.junit.jupiter.api.Assertions.assertEquals;

class OpinionSortTest {

    @ParameterizedTest
    @CsvSource({"recent, RECENT", "highest, HIGHEST", "lowest, LOWEST"})
    void parsesEveryValue(String raw, OpinionSort expected) {
        assertEquals(expected, assertSuccess(OpinionSort.parse(raw)));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "   ", "\t\n"})
    void aMissingOrBlankValueMeansRecent(String raw) {
        assertEquals(OpinionSort.RECENT, assertSuccess(OpinionSort.parse(raw)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Recent", "RECENT", "Highest", "LOWEST", " recent", "lowest ", "oldest", "recent,lowest"})
    void rejectsAnythingThatIsNotExactlyOneOfTheValues(String raw) {
        List<ValidationError> errors = assertFailure(OpinionSort.parse(raw));

        assertEquals(1, errors.size());
        assertEquals(List.of(ErrorCode.INVALID_PARAMETER), codesFor("sort", errors));
    }
}
