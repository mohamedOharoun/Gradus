package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

// El borrador de la hoja «Valora el curso»: valores iniciales, estrellas, texto, contador y canPublish.
// Los planes que produce están en ReviewDraftPlanTest.
class ReviewDraftTest {

    // ── start ──

    @Test
    fun `start without rating nor opinion has no stars and empty text`() {
        val draft = ReviewDraft.start(initialRating = null, initialOpinion = null)

        assertNull(draft.initialRating)
        assertNull(draft.initialOpinion)
        assertNull(draft.selected)
        assertEquals("", draft.text)
    }

    @Test
    fun `start with a whole rating selects those stars`() {
        assertEquals(4, ReviewDraft.start(rating(4.0), null).selected)
    }

    @Test
    fun `start with a half star rating selects the whole star above`() {
        val draft = ReviewDraft.start(rating(3.5), null)

        assertEquals(4, draft.selected)
        assertEquals(rating(3.5), draft.initialRating)
    }

    @Test
    fun `start with half a star selects one star`() {
        assertEquals(1, ReviewDraft.start(rating(0.5), null).selected)
    }

    @Test
    fun `start with preselected stars wins over the initial rating`() {
        assertEquals(2, ReviewDraft.start(rating(4.0), null, preselected = 2).selected)
    }

    @Test
    fun `start with preselected stars and no rating selects them`() {
        assertEquals(5, ReviewDraft.start(null, null, preselected = 5).selected)
    }

    @Test
    fun `start with preselected 0 falls back to the whole star above the initial rating`() {
        assertEquals(4, ReviewDraft.start(rating(3.5), null, preselected = 0).selected)
    }

    @Test
    fun `start with preselected 6 falls back to the whole star above the initial rating`() {
        assertEquals(4, ReviewDraft.start(rating(3.5), null, preselected = 6).selected)
    }

    @Test
    fun `start with preselected out of range and no rating has no stars`() {
        assertNull(ReviewDraft.start(null, null, preselected = 6).selected)
    }

    @Test
    fun `start with an opinion fills the text with it`() {
        val opinion = ownOpinion("Muy claro")
        val draft = ReviewDraft.start(rating(4.0), opinion)

        assertEquals("Muy claro", draft.text)
        assertEquals(opinion, draft.initialOpinion)
    }

    // ── withStars ──

    @Test
    fun `withStars selects the stars`() {
        assertEquals(3, ReviewDraft.start(null, null).withStars(3).selected)
    }

    @Test
    fun `withStars keeps the initial values and the text`() {
        val opinion = ownOpinion("Bien")
        val draft = ReviewDraft.start(rating(4.0), opinion).withStars(2)

        assertEquals(rating(4.0), draft.initialRating)
        assertEquals(opinion, draft.initialOpinion)
        assertEquals("Bien", draft.text)
    }

    @Test
    fun `withStars 0 leaves the draft unchanged`() {
        val draft = ReviewDraft.start(rating(4.0), null)

        assertSame(draft, draft.withStars(0))
    }

    @Test
    fun `withStars 6 leaves the draft unchanged`() {
        val draft = ReviewDraft.start(rating(4.0), null)

        assertSame(draft, draft.withStars(6))
    }

    // ── withText y contador ──

    @Test
    fun `withText keeps the raw text with its spaces`() {
        assertEquals("  Bien \n", ReviewDraft.start(null, null).withText("  Bien \n").text)
    }

    @Test
    fun `withText keeps the stars`() {
        assertEquals(3, ReviewDraft.start(null, null).withStars(3).withText("Bien").selected)
    }

    @Test
    fun `withText clips to 500 code points`() {
        val draft = ReviewDraft.start(null, null).withText("a".repeat(501))

        assertEquals("a".repeat(500), draft.text)
    }

    @Test
    fun `withText does not split an emoji at the limit`() {
        val draft = ReviewDraft.start(null, null).withText("a".repeat(499) + EMOJI + EMOJI)

        assertEquals("a".repeat(499) + EMOJI, draft.text)
        assertEquals(500, draft.textLength)
    }

    @Test
    fun `textLength counts code points of the raw text`() {
        assertEquals(6, ReviewDraft.start(null, null).withText(" ab$EMOJI  ").textLength)
    }

    @Test
    fun `textLength of the empty text is 0`() {
        assertEquals(0, ReviewDraft.start(null, null).textLength)
    }

    @Test
    fun `withText counts the spaces at the ends against the limit`() {
        val draft = ReviewDraft.start(null, null).withText("  " + "a".repeat(500))

        assertEquals(500, draft.textLength)
        assertEquals("  " + "a".repeat(498), draft.text)
    }

    // ── textError ──

    @Test
    fun `textError is null for a valid text`() {
        assertNull(ReviewDraft.start(null, null).withText("Bien").textError)
    }

    @Test
    fun `textError is null for an empty text`() {
        assertNull(ReviewDraft.start(null, null).textError)
    }

    @Test
    fun `textError is null for a text of only spaces`() {
        assertNull(ReviewDraft.start(null, null).withText("   ").textError)
    }

    @Test
    fun `textError is forbidden character for a text with U+0000`() {
        val draft = ReviewDraft.start(null, null).withText("Bi\u0000en")

        assertEquals(OpinionTextError.FORBIDDEN_CHARACTER, draft.textError)
    }

    // Recorte y validación no se contradicen: el texto recortado a 500 nunca es TOO_LONG.
    @Test
    fun `textError is null for a text clipped at the limit`() {
        assertNull(ReviewDraft.start(null, null).withText("a".repeat(501)).textError)
    }

    // ── canPublish ──

    @Test
    fun `canPublish is true with a text clipped at the limit`() {
        assertTrue(ReviewDraft.start(null, null).withStars(4).withText("a".repeat(501)).canPublish)
    }

    @Test
    fun `canPublish is false without stars`() {
        assertFalse(ReviewDraft.start(null, null).withText("Bien").canPublish)
    }

    @Test
    fun `canPublish is false with U+0000 in the text`() {
        assertFalse(ReviewDraft.start(null, null).withStars(4).withText("Bi\u0000en").canPublish)
    }

    @Test
    fun `canPublish is false without changes`() {
        assertFalse(ReviewDraft.start(rating(4.0), ownOpinion("Bien")).canPublish)
    }

    @Test
    fun `canPublish is true with new stars`() {
        assertTrue(ReviewDraft.start(null, null).withStars(4).canPublish)
    }

    @Test
    fun `canPublish is true with only a new text`() {
        assertTrue(ReviewDraft.start(rating(4.0), null).withText("Bien").canPublish)
    }

    // ── withSavedRating ──

    @Test
    fun `withSavedRating takes the selected stars as the initial rating`() {
        val draft = ReviewDraft.start(rating(3.5), null).withStars(2).withText("Bien").withSavedRating()

        assertEquals(rating(2.0), draft.initialRating)
        assertEquals(2, draft.selected)
        assertEquals("Bien", draft.text)
    }

    @Test
    fun `withSavedRating without stars leaves the draft unchanged`() {
        val draft = ReviewDraft.start(null, null).withText("Bien")

        assertSame(draft, draft.withSavedRating())
    }

    // ── Igualdad ──

    @Test
    fun `two drafts with the same values are equal`() {
        val first = ReviewDraft.start(rating(3.5), ownOpinion("Bien")).withStars(2).withText("Mejor")
        val second = ReviewDraft.start(rating(3.5), ownOpinion("Bien")).withStars(2).withText("Mejor")

        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
        assertEquals(first.toString(), second.toString())
    }

    @Test
    fun `drafts differing in one value are not equal`() {
        val base = ReviewDraft.start(rating(3.5), ownOpinion("Bien"))

        assertNotEquals(base, base.withStars(2))
        assertNotEquals(base, base.withText("Otra"))
        assertNotEquals(base, ReviewDraft.start(rating(4.0), ownOpinion("Bien")))
        assertNotEquals(base, ReviewDraft.start(rating(3.5), null).withText("Bien"))
    }
}
