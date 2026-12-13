package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// withDeletedOpinion: tras un borrado parcial (opinión borrada, nota no) el borrador ya no tiene opinión.
class ReviewDraftRemovalTest {

    @Test
    fun `withDeletedOpinion clears the initial opinion and the text`() {
        val draft = ReviewDraft.start(rating(4.0), ownOpinion("Bien")).withDeletedOpinion()

        assertNull(draft.initialOpinion)
        assertEquals("", draft.text)
    }

    @Test
    fun `withDeletedOpinion keeps the initial rating and the selected stars`() {
        val draft = ReviewDraft.start(rating(3.5), ownOpinion("Bien")).withStars(2).withDeletedOpinion()

        assertEquals(rating(3.5), draft.initialRating)
        assertEquals(2, draft.selected)
    }

    @Test
    fun `withDeletedOpinion on a draft without opinion changes nothing`() {
        val draft = ReviewDraft.start(rating(4.0), null)

        assertEquals(draft, draft.withDeletedOpinion())
    }

    @Test
    fun `after withDeletedOpinion the next plan does not save the deleted opinion again`() {
        val draft = ReviewDraft.start(rating(4.0), ownOpinion("Bien")).withDeletedOpinion()

        assertNull(draft.plan())
    }

    @Test
    fun `after withDeletedOpinion with the stars unchanged there is nothing left to publish`() {
        val draft = ReviewDraft.start(rating(4.0), ownOpinion("Bien")).withStars(4).withDeletedOpinion()

        assertNull(draft.plan())
    }

    // Sin opinión inicial, un texto nuevo es guardar, no editar ni borrar.
    @Test
    fun `after withDeletedOpinion a new text is a save and not an edit`() {
        val draft = ReviewDraft.start(rating(4.0), ownOpinion("Bien")).withDeletedOpinion().withText("Otra")

        assertEquals(ReviewPlan(rate = null, opinion = OpinionAction.Save(opinionText("Otra"))), draft.plan())
    }

    @Test
    fun `withDeletedOpinion does not change the original draft`() {
        val original = ReviewDraft.start(rating(4.0), ownOpinion("Bien"))

        original.withDeletedOpinion()

        assertEquals(ownOpinion("Bien"), original.initialOpinion)
        assertEquals("Bien", original.text)
    }
}
