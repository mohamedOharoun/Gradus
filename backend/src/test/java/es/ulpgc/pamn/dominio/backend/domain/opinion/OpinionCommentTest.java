package es.ulpgc.pamn.dominio.backend.domain.opinion;

import es.ulpgc.pamn.dominio.backend.domain.validation.ErrorCode;
import es.ulpgc.pamn.dominio.backend.domain.validation.ValidationError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertFailure;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.assertSuccess;
import static es.ulpgc.pamn.dominio.backend.domain.validation.ResultAssertions.codesFor;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OpinionCommentTest {

    @Test
    void theMaximumLengthIsTheOneOfTheDesign() {
        assertEquals(500, OpinionComment.MAX_LENGTH);
    }

    @Test
    void acceptsASingleCharacter() {
        assertEquals("a", assertSuccess(OpinionComment.of("a")).value());
    }

    @Test
    void acceptsExactlyTheMaximumLength() {
        String text = "a".repeat(500);

        assertEquals(text, assertSuccess(OpinionComment.of(text)).value());
    }

    @Test
    void rejectsOneCharacterOverTheMaximum() {
        assertOnlyInvalidOpinion(assertFailure(OpinionComment.of("a".repeat(501))));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "     ", "\n", "\r\n", "\t", " \n\t \n ", " "})
    void rejectsAMissingOrBlankComment(String raw) {
        assertOnlyInvalidOpinion(assertFailure(OpinionComment.of(raw)));
    }

    @Test
    void stripsTheEnds() {
        assertEquals("Muy bueno", assertSuccess(OpinionComment.of(" \n\tMuy bueno  \r\n")).value());
    }

    @Test
    void keepsTheInnerSpacesAndLineBreaks() {
        assertEquals("Muy  bueno.\n\nLo repetiría.",
                assertSuccess(OpinionComment.of("Muy  bueno.\n\nLo repetiría.")).value());
    }

    @Test
    void theLengthIsMeasuredAfterStripping() {
        String raw = " " + "a".repeat(500) + "\n";
        assertEquals(502, raw.length());

        assertEquals("a".repeat(500), assertSuccess(OpinionComment.of(raw)).value());
    }

    @Test
    void theLengthCountsCodePointsAsPostgresDoes() {
        // Cada emoji ocupa dos char en Java, pero es un solo carácter para char_length.
        String emojis = "😀".repeat(500);

        assertEquals(emojis, assertSuccess(OpinionComment.of(emojis)).value());
        assertOnlyInvalidOpinion(assertFailure(OpinionComment.of(emojis + "😀")));
    }

    @Test
    void theConstructorAlsoStrips() {
        assertEquals("Bien", new OpinionComment("  Bien\n").value());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "\n\t"})
    void cannotBeBuiltBlank(String value) {
        assertThrows(IllegalArgumentException.class, () -> new OpinionComment(value));
    }

    @Test
    void cannotBeBuiltTooLong() {
        assertThrows(IllegalArgumentException.class, () -> new OpinionComment("a".repeat(501)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\0", "Muy\0bueno", "Muy bueno\0", "\0 \n"})
    void rejectsTheNullCharacterBecausePostgresCannotStoreIt(String raw) {
        List<ValidationError> errors = assertFailure(OpinionComment.of(raw));

        assertOnlyInvalidOpinion(errors);
        assertEquals("La opinión no puede contener el carácter nulo (U+0000).", errors.getFirst().message());
    }

    @Test
    void cannotBeBuiltWithTheNullCharacter() {
        assertThrows(IllegalArgumentException.class, () -> new OpinionComment("Muy\0bueno"));
    }

    private static void assertOnlyInvalidOpinion(List<ValidationError> errors) {
        assertEquals(1, errors.size());
        assertEquals(List.of(ErrorCode.INVALID_OPINION), codesFor("comment", errors));
    }
}
