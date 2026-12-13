package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals

class OpinionTextTest {

    private val emoji = "😀"

    private fun valid(raw: String): OpinionText =
        assertIs<OpinionTextParse.Valid>(OpinionText.parse(raw)).text

    private fun errorOf(raw: String): OpinionTextError =
        assertIs<OpinionTextParse.Invalid>(OpinionText.parse(raw)).error

    @Test
    fun trimsSpacesAtBothEnds() {
        assertEquals("hola", valid("   hola  ").value)
    }

    @Test
    fun trimsLineBreaksAndTabsAtTheEnds() {
        assertEquals("hola", valid("\n\t hola \r\n").value)
    }

    @Test
    fun trimsNonBreakingSpaceAtTheEnds() {
        assertEquals("hola", valid(" hola ").value)
    }

    @Test
    fun keepsLineBreaksInTheMiddle() {
        assertEquals("uno\ndos", valid("  uno\ndos ").value)
    }

    @Test
    fun emptyTextIsEmpty() {
        assertEquals(OpinionTextError.EMPTY, errorOf(""))
    }

    @Test
    fun onlyWhitespaceIsEmpty() {
        assertEquals(OpinionTextError.EMPTY, errorOf(" \n\t  "))
    }

    @Test
    fun anEmojiCountsAsOneCodePoint() {
        assertEquals(1, valid(emoji).codePointLength)
    }

    @Test
    fun codePointLengthMixesEmojisAndLetters() {
        assertEquals(4, valid("a${emoji}b$emoji").codePointLength)
    }

    @Test
    fun fiveHundredCodePointsIsValid() {
        assertEquals(500, valid("a".repeat(500)).codePointLength)
    }

    @Test
    fun fiveHundredAndOneCodePointsIsTooLong() {
        assertEquals(OpinionTextError.TOO_LONG, errorOf("a".repeat(501)))
    }

    @Test
    fun fiveHundredEmojisAreValid() {
        assertEquals(500, valid(emoji.repeat(500)).codePointLength)
    }

    @Test
    fun fiveHundredAndOneEmojisAreTooLong() {
        assertEquals(OpinionTextError.TOO_LONG, errorOf(emoji.repeat(501)))
    }

    @Test
    fun spacesAroundDoNotCountTowardsTheLimit() {
        assertEquals(500, valid("  " + "a".repeat(500) + "  ").codePointLength)
    }

    @Test
    fun nullCharacterAtTheStartIsForbidden() {
        assertEquals(OpinionTextError.FORBIDDEN_CHARACTER, errorOf("\u0000hola"))
    }

    @Test
    fun nullCharacterInTheMiddleIsForbidden() {
        assertEquals(OpinionTextError.FORBIDDEN_CHARACTER, errorOf("ho\u0000la"))
    }

    // El servidor recorta espacios, no el carácter nulo: no puede desaparecer al recortar.
    @Test
    fun nullCharacterAtTheEndIsForbidden() {
        assertEquals(OpinionTextError.FORBIDDEN_CHARACTER, errorOf("hola\u0000"))
    }

    @Test
    fun onlyANullCharacterIsForbiddenNotEmpty() {
        assertEquals(OpinionTextError.FORBIDDEN_CHARACTER, errorOf("\u0000"))
    }

    // Mismo orden que el backend (OpinionComment.java): primero la longitud y después U+0000.
    @Test
    fun tooLongWinsOverNullCharacter() {
        assertEquals(OpinionTextError.TOO_LONG, errorOf("a".repeat(600) + "\u0000"))
    }

    @Test
    fun differentTextsAreNotEqual() {
        assertNotEquals(valid("hola"), valid("adiós"))
    }

    @Test
    fun toStringShowsTheText() {
        assertEquals("OpinionText(hola)", valid(" hola ").toString())
    }

    @Test
    fun equalTextsAreEqual() {
        assertEquals(valid(" hola "), valid("hola"))
        assertEquals(valid(" hola ").hashCode(), valid("hola").hashCode())
    }
}
