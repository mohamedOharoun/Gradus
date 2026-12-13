package es.ulpgc.pamn.dominio.ui.screens.detail.review

import es.ulpgc.pamn.dominio.R
import es.ulpgc.pamn.dominio.course.opinion.DeleteOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.DeleteRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.RateOutcome
import es.ulpgc.pamn.dominio.course.opinion.ReviewDraft
import es.ulpgc.pamn.dominio.course.opinion.ReviewFailure
import es.ulpgc.pamn.dominio.course.opinion.SaveOpinionOutcome
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.MainDispatcherRule
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.ownOpinion
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.stars
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.testSession
import es.ulpgc.pamn.dominio.ui.screens.detail.review.CourseReviewSheetState.Closed
import es.ulpgc.pamn.dominio.ui.screens.detail.review.CourseReviewSheetState.Open
import es.ulpgc.pamn.dominio.ui.text.UiText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// «Eliminar valoración» en la hoja «Valora el curso»: pedir, confirmar o cancelar, y cada desenlace de
// RemoveCourseReview. La gateway falsa responde cuando el test lo decide, así se ven las llamadas en vuelo.
@OptIn(ExperimentalCoroutinesApi::class)
class CourseReviewSheetViewModelRemovalTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    // Abre con la nota (4) y, si se pide, la opinión guardadas.
    private fun Harness.openSaved(withOpinion: Boolean = true) =
        viewModel.open(rating = stars(4), opinion = if (withOpinion) ownOpinion("Mi opinión") else null, preselected = null)

    // Abre con lo guardado y pide la confirmación (el diálogo ya está abierto).
    private fun Harness.requestRemoval(withOpinion: Boolean = true) {
        openSaved(withOpinion)
        viewModel.onRemoveRequest()
    }

    // Confirma y deja la eliminación en vuelo (esperando la primera llamada).
    private fun TestScope.startRemoval(h: Harness, withOpinion: Boolean = true) {
        h.requestRemoval(withOpinion)
        h.confirmRemoval()
        runCurrent()
    }

    // Con opinión: la opinión se borra bien y la nota falla con `ratingAnswer` (parcial salvo 401, que cierra).
    private fun TestScope.partiallyRemove(
        h: Harness,
        ratingAnswer: DeleteRatingOutcome = DeleteRatingOutcome.ServerFailure,
    ) {
        startRemoval(h)
        h.gateway.deletes.single().answer.complete(DeleteOpinionOutcome.Deleted)
        runCurrent()
        h.gateway.ratingDeletes.single().answer.complete(ratingAnswer)
        runCurrent()
    }

    // Reintenta tras un parcial: pide, confirma y deja la llamada de la nota en vuelo.
    private fun TestScope.retryRemoval(h: Harness) {
        h.viewModel.onRemoveRequest()
        h.confirmRemoval()
        runCurrent()
    }

    // --- Pedir y cancelar ---

    @Test
    fun `request opens the confirmation when there is a saved rating`() = runTest {
        val h = harness()
        h.openSaved()

        h.viewModel.onRemoveRequest()

        assertTrue(h.open.confirmingRemoval)
        assertFalse(h.open.sending)
        assertTrue(h.gateway.deletes.isEmpty())
        assertTrue(h.gateway.ratingDeletes.isEmpty())
    }

    @Test
    fun `request does nothing without a saved rating`() = runTest {
        val h = harness()
        h.viewModel.open(rating = null, opinion = null, preselected = 4)

        h.viewModel.onRemoveRequest()

        assertFalse(h.open.confirmingRemoval)
    }

    @Test
    fun `request does nothing while closed`() = runTest {
        val h = harness()

        h.viewModel.onRemoveRequest()

        assertEquals(Closed, h.state)
    }

    @Test
    fun `request is ignored while a removal is in flight`() = runTest {
        val h = harness()
        startRemoval(h)

        h.viewModel.onRemoveRequest()

        assertFalse(h.open.confirmingRemoval)
        assertTrue(h.open.sending)
    }

    @Test
    fun `request is ignored while a publication is in flight`() = runTest {
        val h = harness()
        h.viewModel.open(rating = stars(3), opinion = null, preselected = 5)
        h.publish()
        runCurrent()

        h.viewModel.onRemoveRequest()

        assertFalse(h.open.confirmingRemoval)
        assertTrue(h.open.sending)
    }

    @Test
    fun `dismiss closes the confirmation and calls nothing`() = runTest {
        val h = harness()
        h.requestRemoval()
        val draft = h.open.draft

        h.viewModel.onRemoveDismiss()
        runCurrent()

        assertEquals(Open(draft), h.state)
        assertTrue(h.gateway.deletes.isEmpty())
        assertTrue(h.gateway.ratingDeletes.isEmpty())
        assertEquals(0, h.removed)
    }

    @Test
    fun `dismiss is ignored while a removal is in flight`() = runTest {
        val h = harness()
        startRemoval(h)

        h.viewModel.onRemoveDismiss()

        assertTrue(h.open.sending)
        assertTrue(h.open.removing)
    }

    // --- Qué indicador se pinta (`publishing` decide el de Publicar; `removing`, el de Eliminar) ---

    @Test
    fun `while removing Publish shows no indicator`() = runTest {
        val h = harness()
        startRemoval(h)

        assertTrue(h.open.sending)
        assertTrue(h.open.removing)
        assertFalse(h.open.publishing)
    }

    @Test
    fun `while publishing only Publish shows its indicator`() = runTest {
        val h = harness()
        h.viewModel.open(rating = stars(3), opinion = null, preselected = 5)
        h.publish()
        runCurrent()

        assertTrue(h.open.sending)
        assertTrue(h.open.publishing)
        assertFalse(h.open.removing)
    }

    @Test
    fun `no indicator is shown when nothing is in flight`() = runTest {
        val h = harness()
        h.openSaved()

        assertFalse(h.open.publishing)
        assertFalse(h.open.removing)
    }

    @Test
    fun `a failed removal leaves neither indicator`() = runTest {
        val h = harness()
        startRemoval(h, withOpinion = false)
        h.gateway.ratingDeletes.single().answer.complete(DeleteRatingOutcome.ServerFailure)
        runCurrent()

        assertFalse(h.open.publishing)
        assertFalse(h.open.removing)
    }

    // --- Confirmar ---

    @Test
    fun `confirm without a request does nothing`() = runTest {
        val h = harness()
        h.openSaved()

        h.confirmRemoval()
        runCurrent()

        assertFalse(h.open.sending)
        assertTrue(h.gateway.deletes.isEmpty())
        assertTrue(h.gateway.ratingDeletes.isEmpty())
        assertEquals(0, h.removed)
    }

    @Test
    fun `confirm after dismissing the confirmation does nothing`() = runTest {
        val h = harness()
        h.requestRemoval()
        h.viewModel.onRemoveDismiss()

        h.confirmRemoval()
        runCurrent()

        assertFalse(h.open.sending)
        assertTrue(h.gateway.deletes.isEmpty())
    }

    @Test
    fun `confirm marks the sheet as sending and removing at once and closes the confirmation`() = runTest {
        val h = harness()
        h.requestRemoval()

        h.confirmRemoval()

        assertTrue(h.open.sending)
        assertTrue(h.open.removing)
        assertFalse(h.open.confirmingRemoval)
        assertNull(h.open.failure)
    }

    @Test
    fun `a second confirm while removing does not send again`() = runTest {
        val h = harness()
        startRemoval(h)

        h.confirmRemoval()
        runCurrent()

        assertEquals(1, h.gateway.deletes.size)
        assertTrue(h.gateway.ratingDeletes.isEmpty())
    }

    @Test
    fun `close, open, edit and publish are ignored while removing`() = runTest {
        val h = harness()
        startRemoval(h)
        val before = h.state

        h.viewModel.close()
        h.viewModel.open(rating = null, opinion = null, preselected = 2)
        h.viewModel.onStars(1)
        h.viewModel.onText("otro")
        h.publish()
        runCurrent()

        assertEquals(before, h.state)
        assertTrue(h.gateway.rates.isEmpty())
        assertTrue(h.gateway.saves.isEmpty())
    }

    // --- Qué se llama ---

    @Test
    fun `confirm with a saved opinion deletes the opinion and then the rating`() = runTest {
        val h = harness()
        startRemoval(h)

        assertEquals(1, h.gateway.deletes.size)
        assertTrue(h.gateway.ratingDeletes.isEmpty())

        h.gateway.deletes.single().answer.complete(DeleteOpinionOutcome.Deleted)
        runCurrent()

        assertEquals(1, h.gateway.ratingDeletes.size)
    }

    @Test
    fun `confirm without a saved opinion deletes only the rating`() = runTest {
        val h = harness()
        startRemoval(h, withOpinion = false)

        assertTrue(h.gateway.deletes.isEmpty())
        assertEquals(1, h.gateway.ratingDeletes.size)
    }

    @Test
    fun `typed text without a saved opinion does not delete an opinion`() = runTest {
        val h = harness()
        h.openSaved(withOpinion = false)
        h.viewModel.onText("Algo que no se ha publicado")
        h.viewModel.onRemoveRequest()

        h.confirmRemoval()
        runCurrent()

        assertTrue(h.gateway.deletes.isEmpty())
        assertEquals(1, h.gateway.ratingDeletes.size)
    }

    @Test
    fun `a cleared text with a saved opinion still deletes the opinion`() = runTest {
        val h = harness()
        h.openSaved()
        h.viewModel.onText("")
        h.viewModel.onRemoveRequest()

        h.confirmRemoval()
        runCurrent()

        assertEquals(1, h.gateway.deletes.size)
    }

    @Test
    fun `confirm uses the session in the store`() = runTest {
        val h = harness(session = testSession(token = "token-9"))

        startRemoval(h, withOpinion = false)

        assertEquals("token-9", h.gateway.sessionsSeen.single().token)
    }

    // --- Desenlaces ---

    @Test
    fun `removed closes the sheet and notifies once`() = runTest {
        val h = harness()
        startRemoval(h)

        h.gateway.deletes.single().answer.complete(DeleteOpinionOutcome.Deleted)
        runCurrent()
        h.gateway.ratingDeletes.single().answer.complete(DeleteRatingOutcome.Deleted)
        runCurrent()

        assertEquals(Closed, h.state)
        assertEquals(1, h.removed)
    }

    @Test
    fun `removing a rating without opinion closes the sheet and notifies once`() = runTest {
        val h = harness()
        startRemoval(h, withOpinion = false)

        h.gateway.ratingDeletes.single().answer.complete(DeleteRatingOutcome.Deleted)
        runCurrent()

        assertEquals(Closed, h.state)
        assertEquals(1, h.removed)
    }

    @Test
    fun `partially removed stays open with the draft without opinion and the same stars`() = runTest {
        val h = harness()

        partiallyRemove(h)

        val open = h.open
        assertEquals(ReviewFailure.SERVER_FAILURE, open.failure)
        assertEquals(PartialKind.OPINION_DELETED, open.partial)
        assertFalse(open.sending)
        assertFalse(open.removing)
        assertFalse(open.confirmingRemoval)
        assertNull(open.draft.initialOpinion)
        assertEquals("", open.draft.text)
        assertEquals(stars(4), open.draft.initialRating)
        assertEquals(4, open.draft.selected)
    }

    @Test
    fun `partially removed notifies once`() = runTest {
        val h = harness()

        partiallyRemove(h)

        assertEquals(1, h.removed)
    }

    @Test
    fun `retry after a partial removal deletes only the rating and notifies once more`() = runTest {
        val h = harness()
        partiallyRemove(h)

        retryRemoval(h)

        assertEquals(1, h.gateway.deletes.size)
        assertEquals(2, h.gateway.ratingDeletes.size)

        h.gateway.ratingDeletes.last().answer.complete(DeleteRatingOutcome.Deleted)
        runCurrent()

        assertEquals(Closed, h.state)
        assertEquals(2, h.removed)
    }

    @Test
    fun `while retrying a partial removal the failure is hidden`() = runTest {
        val h = harness()
        partiallyRemove(h)

        retryRemoval(h)

        assertNull(h.open.failure)
        assertTrue(h.open.sending)
    }

    @Test
    fun `a retry that fails keeps the removal notice with the new failure and does not notify`() = runTest {
        val h = harness()
        partiallyRemove(h)
        retryRemoval(h)

        h.gateway.ratingDeletes.last().answer.complete(DeleteRatingOutcome.Unreachable)
        runCurrent()

        assertEquals(ReviewFailure.UNREACHABLE, h.open.failure)
        assertEquals(PartialKind.OPINION_DELETED, h.open.partial)
        assertFalse(h.open.sending)
        assertEquals(1, h.removed)
    }

    @Test
    fun `failed removal stays open with the failure and the draft and does not notify`() = runTest {
        val h = harness()
        startRemoval(h)
        val draft = h.open.draft

        h.gateway.deletes.single().answer.complete(DeleteOpinionOutcome.Unreachable)
        runCurrent()

        assertEquals(Open(draft, failure = ReviewFailure.UNREACHABLE), h.state)
        assertTrue(h.gateway.ratingDeletes.isEmpty())
        assertEquals(0, h.removed)
    }

    @Test
    fun `failed removal of a rating without opinion stays open and does not notify`() = runTest {
        val h = harness()
        startRemoval(h, withOpinion = false)

        h.gateway.ratingDeletes.single().answer.complete(DeleteRatingOutcome.ServerFailure)
        runCurrent()

        assertEquals(ReviewFailure.SERVER_FAILURE, h.open.failure)
        assertNull(h.open.partial)
        assertFalse(h.open.sending)
        assertFalse(h.open.removing)
        assertEquals(0, h.removed)
    }

    @Test
    fun `after a failed removal the user can request it again`() = runTest {
        val h = harness()
        startRemoval(h)
        h.gateway.deletes.single().answer.complete(DeleteOpinionOutcome.ServerFailure)
        runCurrent()

        h.viewModel.onRemoveRequest()

        assertTrue(h.open.confirmingRemoval)
    }

    // --- Sesión ---

    @Test
    fun `an expired session on a failed removal clears the session and closes without notifying`() = runTest {
        val h = harness()
        startRemoval(h)

        h.gateway.deletes.single().answer.complete(DeleteOpinionOutcome.SessionExpired)
        runCurrent()

        assertEquals(Closed, h.state)
        assertEquals(1, h.sessions.clears)
        assertEquals(0, h.removed)
        assertTrue(h.gateway.ratingDeletes.isEmpty())
    }

    @Test
    fun `an expired session on the rating of a rating only removal closes without notifying`() = runTest {
        val h = harness()
        startRemoval(h, withOpinion = false)

        h.gateway.ratingDeletes.single().answer.complete(DeleteRatingOutcome.SessionExpired)
        runCurrent()

        assertEquals(Closed, h.state)
        assertEquals(1, h.sessions.clears)
        assertEquals(0, h.removed)
    }

    // Decisión del orquestador: la opinión sí se borró y la lista es pública, así que se refresca una vez.
    @Test
    fun `an expired session on a partial removal clears the session, closes and notifies once`() = runTest {
        val h = harness()

        partiallyRemove(h, DeleteRatingOutcome.SessionExpired)

        assertEquals(Closed, h.state)
        assertEquals(1, h.sessions.clears)
        assertEquals(1, h.removed)
    }

    @Test
    fun `an expired session on a removal does not clear a newer session`() = runTest {
        val h = harness()
        startRemoval(h)
        h.sessions.save(testSession(token = "token-2"))

        h.gateway.deletes.single().answer.complete(DeleteOpinionOutcome.SessionExpired)
        runCurrent()

        assertEquals(Closed, h.state)
        assertEquals(0, h.sessions.clears)
        assertEquals("token-2", h.sessions.current()?.token)
    }

    @Test
    fun `without a session the sheet closes and nothing is removed`() = runTest {
        val h = harness(session = null)
        h.requestRemoval()

        h.confirmRemoval()
        runCurrent()

        assertEquals(Closed, h.state)
        assertTrue(h.gateway.deletes.isEmpty())
        assertTrue(h.gateway.ratingDeletes.isEmpty())
        assertEquals(0, h.removed)
    }

    // --- Otros ---

    @Test
    fun `removing never asks for a progress sync`() = runTest {
        val removedAll = harness()
        startRemoval(removedAll, withOpinion = false)
        removedAll.gateway.ratingDeletes.single().answer.complete(DeleteRatingOutcome.Deleted)
        runCurrent()
        val partial = harness()
        partiallyRemove(partial)
        val failed = harness()
        startRemoval(failed)
        failed.gateway.deletes.single().answer.complete(DeleteOpinionOutcome.NotFound)
        runCurrent()

        assertEquals(0, removedAll.syncRequests)
        assertEquals(0, partial.syncRequests)
        assertEquals(0, failed.syncRequests)
    }

    @Test
    fun `editing clears the failure and the removal notice`() = runTest {
        val h = harness()
        partiallyRemove(h)

        h.viewModel.onStars(2)

        assertNull(h.open.failure)
        assertNull(h.open.partial)
        assertEquals(2, h.open.draft.selected)
    }

    @Test
    fun `reopening discards the removal notice`() = runTest {
        val h = harness()
        partiallyRemove(h)

        h.viewModel.open(rating = stars(4), opinion = null, preselected = null)

        assertEquals(Open(ReviewDraft.start(stars(4), null, preselected = null)), h.state)
    }

    @Test
    fun `reopening discards an open confirmation`() = runTest {
        val h = harness()
        h.requestRemoval()

        h.openSaved()

        assertFalse(h.open.confirmingRemoval)
    }

    @Test
    fun `closing the sheet discards an open confirmation`() = runTest {
        val h = harness()
        h.requestRemoval()

        h.viewModel.close()

        assertEquals(Closed, h.state)
        h.openSaved()
        assertFalse(h.open.confirmingRemoval)
    }

    @Test
    fun `the last partial replaces the previous one`() = runTest {
        val h = harness()
        h.openSaved()
        h.viewModel.onStars(2)
        h.viewModel.onText("Otro texto")
        h.publish()
        runCurrent()
        h.gateway.rates.single().answer.complete(RateOutcome.Rated)
        runCurrent()
        h.gateway.saves.single().answer.complete(SaveOpinionOutcome.ServerFailure)
        runCurrent()
        assertEquals(PartialKind.RATING_SAVED, h.open.partial)

        retryRemoval(h)
        h.gateway.deletes.single().answer.complete(DeleteOpinionOutcome.Deleted)
        runCurrent()
        h.gateway.ratingDeletes.single().answer.complete(DeleteRatingOutcome.ServerFailure)
        runCurrent()

        assertEquals(PartialKind.OPINION_DELETED, h.open.partial)
    }

    @Test
    fun `publishing after a partial removal does not save the deleted opinion again`() = runTest {
        val h = harness()
        partiallyRemove(h)

        h.viewModel.onStars(2)
        h.publish()
        runCurrent()
        h.gateway.rates.single().answer.complete(RateOutcome.Rated)
        runCurrent()

        assertEquals(stars(2), h.gateway.rates.single().arg)
        assertTrue(h.gateway.saves.isEmpty())
        assertEquals(1, h.gateway.deletes.size)
        assertEquals(Closed, h.state)
        assertEquals(1, h.published)
    }

    // --- Qué dice el diálogo (`hasSavedOpinion` decide el mensaje) ---

    @Test
    fun `the dialog names the rating and the opinion when an opinion is saved`() = runTest {
        val h = harness()
        h.requestRemoval(withOpinion = true)

        assertTrue(h.open.hasSavedOpinion)
        assertEquals(UiText.of(R.string.review_remove_message), reviewRemoveMessage(h.open.hasSavedOpinion))
    }

    @Test
    fun `the dialog names only the rating when no opinion is saved`() = runTest {
        val h = harness()
        h.requestRemoval(withOpinion = false)

        assertFalse(h.open.hasSavedOpinion)
        assertEquals(
            UiText.of(R.string.review_remove_message_rating_only),
            reviewRemoveMessage(h.open.hasSavedOpinion),
        )
    }

    @Test
    fun `typing a text without a saved opinion does not change the dialog message`() = runTest {
        val h = harness()
        h.openSaved(withOpinion = false)

        h.viewModel.onText("Algo escrito")

        assertFalse(h.open.hasSavedOpinion)
    }

    @Test
    fun `clearing the text with a saved opinion does not change the dialog message`() = runTest {
        val h = harness()
        h.openSaved()

        h.viewModel.onText("")

        assertTrue(h.open.hasSavedOpinion)
    }

    @Test
    fun `the dialog of the retry after a partial removal names only the rating`() = runTest {
        val h = harness()
        partiallyRemove(h)

        h.viewModel.onRemoveRequest()

        assertTrue(h.open.confirmingRemoval)
        assertFalse(h.open.hasSavedOpinion)
        assertEquals(
            UiText.of(R.string.review_remove_message_rating_only),
            reviewRemoveMessage(h.open.hasSavedOpinion),
        )
    }
}
