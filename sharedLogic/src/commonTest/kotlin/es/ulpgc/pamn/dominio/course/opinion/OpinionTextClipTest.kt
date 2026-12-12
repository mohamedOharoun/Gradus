package es.ulpgc.pamn.dominio.course.opinion

import es.ulpgc.pamn.dominio.model.Validation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class OpinionTextClipTest {

    private val emoji = "😀"

    @Test
    fun emptyTextStaysEmpty() {
        assertEquals("", OpinionText.clip(""))
    }

    @Test
    fun shortTextStaysTheSame() {
        assertEquals("hola", OpinionText.clip("hola"))
    }

    @Test
    fun textOfExactlyTheLimitStaysTheSame() {
        val text = "a".repeat(500)
        assertEquals(text, OpinionText.clip(text))
    }

    @Test
    fun longerTextIsCutToTheLimit() {
        assertEquals("a".repeat(500), OpinionText.clip("a".repeat(501)))
    }

    @Test
    fun emojisAreCountedAsOneEach() {
        val text = emoji.repeat(500)
        assertEquals(text, OpinionText.clip(text + emoji))
    }

    @Test
    fun doesNotSplitAnEmojiAtTheLimit() {
        val clipped = OpinionText.clip("a".repeat(499) + emoji + emoji)
        assertEquals("a".repeat(499) + emoji, clipped)
        assertEquals(500, Validation.lengthOf(clipped))
        assertFalse(clipped.last().isHighSurrogate())
    }

    @Test
    fun anEmojiPastTheLimitIsDroppedWhole() {
        assertEquals("a".repeat(500), OpinionText.clip("a".repeat(500) + emoji))
    }

    // El recorte cuenta el texto en bruto, con los espacios de los extremos: la hoja decide
    // más adelante cómo se enseña el contador.
    @Test
    fun countsSpacesAtTheEnds() {
        assertEquals("  " + "a".repeat(498), OpinionText.clip("  " + "a".repeat(600)))
    }

    @Test
    fun doesNotTrimWhileTyping() {
        assertEquals("hola ", OpinionText.clip("hola "))
    }
}
