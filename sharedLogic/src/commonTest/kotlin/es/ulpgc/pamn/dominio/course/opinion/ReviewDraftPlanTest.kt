package es.ulpgc.pamn.dominio.course.opinion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Qué publica el borrador (D3): la nota solo si ha cambiado y la opinión guardada, borrada o sin tocar.
class ReviewDraftPlanTest {

    // ── Sin nada que publicar ──

    @Test
    fun `without changes there is no plan`() {
        assertNull(ReviewDraft.start(rating(4.0), ownOpinion("Bien")).plan())
    }

    @Test
    fun `without stars there is no plan`() {
        assertNull(ReviewDraft.start(null, null).withText("Bien").plan())
    }

    @Test
    fun `with U+0000 in the text there is no plan`() {
        assertNull(ReviewDraft.start(null, null).withStars(4).withText("Bi\u0000en").plan())
    }

    @Test
    fun `a half star rating left untouched without other changes has no plan`() {
        assertNull(ReviewDraft.start(rating(3.5), null).plan())
    }

    @Test
    fun `spaces at the ends of the same text are not a change`() {
        val draft = ReviewDraft.start(rating(4.0), ownOpinion("Bien")).withText("  Bien\n")

        assertNull(draft.plan())
    }

    @Test
    fun `an empty text without a previous opinion is not a change`() {
        assertNull(ReviewDraft.start(rating(4.0), null).withText("").plan())
    }

    @Test
    fun `choosing the stars back to the initial ones is not a change`() {
        assertNull(ReviewDraft.start(rating(4.0), null).withStars(2).withStars(4).plan())
    }

    // ── La media estrella de D2 ──

    @Test
    fun `a half star rating left untouched is not rated again`() {
        val plan = ReviewDraft.start(rating(3.5), null).withText("Bien").plan()

        assertEquals(ReviewPlan(rate = null, opinion = OpinionAction.Save(opinionText("Bien"))), plan)
    }

    @Test
    fun `choosing by hand the whole star above a half star rating is not a change`() {
        assertNull(ReviewDraft.start(rating(3.5), null).withStars(3).withStars(4).plan())
    }

    @Test
    fun `preselected stars different from the initial rating are a change`() {
        val plan = ReviewDraft.start(rating(4.0), null, preselected = 2).plan()

        assertEquals(ReviewPlan(rate = rating(2.0), opinion = OpinionAction.Keep), plan)
    }

    // ── Cada combinación ──

    @Test
    fun `only new stars rate without touching the opinion`() {
        val plan = ReviewDraft.start(null, null).withStars(4).plan()

        assertEquals(ReviewPlan(rate = rating(4.0), opinion = OpinionAction.Keep), plan)
    }

    @Test
    fun `changed stars with the same opinion rate and keep it`() {
        val plan = ReviewDraft.start(rating(4.0), ownOpinion("Bien")).withStars(5).plan()

        assertEquals(ReviewPlan(rate = rating(5.0), opinion = OpinionAction.Keep), plan)
    }

    @Test
    fun `new stars and a text rate and save the trimmed text`() {
        val plan = ReviewDraft.start(null, null).withStars(5).withText("  Muy claro \n").plan()

        assertEquals(ReviewPlan(rate = rating(5.0), opinion = OpinionAction.Save(opinionText("Muy claro"))), plan)
    }

    @Test
    fun `new stars and an emptied opinion rate and delete it`() {
        val plan = ReviewDraft.start(rating(4.0), ownOpinion("Bien")).withStars(2).withText("").plan()

        assertEquals(ReviewPlan(rate = rating(2.0), opinion = OpinionAction.Delete), plan)
    }

    @Test
    fun `only an edited text saves it without rating`() {
        val plan = ReviewDraft.start(rating(4.0), ownOpinion("Bien")).withText("Mejor").plan()

        assertEquals(ReviewPlan(rate = null, opinion = OpinionAction.Save(opinionText("Mejor"))), plan)
    }

    @Test
    fun `only an emptied opinion deletes it without rating`() {
        val plan = ReviewDraft.start(rating(4.0), ownOpinion("Bien")).withText("").plan()

        assertEquals(ReviewPlan(rate = null, opinion = OpinionAction.Delete), plan)
    }

    @Test
    fun `a text of only spaces with a previous opinion deletes it`() {
        val plan = ReviewDraft.start(rating(4.0), ownOpinion("Bien")).withText("  \n\t ").plan()

        assertEquals(ReviewPlan(rate = null, opinion = OpinionAction.Delete), plan)
    }

    // ── Reintento tras un fallo parcial ──

    @Test
    fun `after withSavedRating the next plan only brings the opinion`() {
        val draft = ReviewDraft.start(null, null).withStars(4).withText("Bien")

        val retry = draft.withSavedRating().plan()

        assertEquals(ReviewPlan(rate = null, opinion = OpinionAction.Save(opinionText("Bien"))), retry)
    }

    @Test
    fun `after withSavedRating an emptied opinion is still deleted`() {
        val draft = ReviewDraft.start(rating(3.5), ownOpinion("Bien")).withStars(2).withText("")

        val retry = draft.withSavedRating().plan()

        assertEquals(ReviewPlan(rate = null, opinion = OpinionAction.Delete), retry)
    }

    @Test
    fun `after withSavedRating with only stars there is nothing left to publish`() {
        assertNull(ReviewDraft.start(null, null).withStars(4).withSavedRating().plan())
    }
}
