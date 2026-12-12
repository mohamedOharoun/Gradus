package es.ulpgc.pamn.dominio.ui.screens.detail.review

import es.ulpgc.pamn.dominio.account.ServerFieldError
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.opinion.DeleteOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.RateOutcome
import es.ulpgc.pamn.dominio.course.opinion.ReviewDraft
import es.ulpgc.pamn.dominio.course.opinion.ReviewFailure
import es.ulpgc.pamn.dominio.course.opinion.SaveOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.SubmitCourseReview
import es.ulpgc.pamn.dominio.data.progress.ProgressSyncRequester
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.COURSE_ID
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CountingSessionStore
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.MainDispatcherRule
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.ownOpinion
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.sessionStoreWith
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.stars
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.testSession
import es.ulpgc.pamn.dominio.ui.screens.detail.review.CourseReviewSheetState.Closed
import es.ulpgc.pamn.dominio.ui.screens.detail.review.CourseReviewSheetState.Open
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

// El estado de la hoja «Valora el curso»: abrir, editar, publicar y cerrar. La gateway falsa responde cuando el
// test lo decide (CompletableDeferred), así se ven los envíos en vuelo. `runCurrent()` deja correr lo pendiente.
@OptIn(ExperimentalCoroutinesApi::class)
class CourseReviewSheetViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private class Harness(
        val gateway: PendingWritesGateway,
        val sessions: CountingSessionStore,
        val viewModel: CourseReviewSheetViewModel,
        private val sync: SyncCounter,
    ) {
        // Cuántas veces ha pedido la hoja sincronizar el progreso (ProgressSyncRequester.requestSync).
        val syncRequests get() = sync.requests

        // Cuántas veces se ha llamado a `onPublished` (en el destino: CourseOpinionsViewModel::refresh).
        var published = 0
            private set

        val state get() = viewModel.state
        val open get() = viewModel.state as Open

        fun publish() = viewModel.onPublish { published++ }
    }

    private suspend fun harness(session: Session? = testSession()): Harness {
        val gateway = PendingWritesGateway()
        val sessions = CountingSessionStore(sessionStoreWith(session))
        val sync = SyncCounter()
        val viewModel = CourseReviewSheetViewModel(COURSE_ID, SubmitCourseReview(gateway), sessions, sync)
        return Harness(gateway, sessions, viewModel, sync)
    }

    private class SyncCounter : ProgressSyncRequester {
        var requests = 0
            private set

        override fun requestSync() {
            requests++
        }
    }

    // Abre con 4 estrellas preseleccionadas, publica y deja el envío en vuelo (esperando la nota).
    private fun TestScope.sendRatingOnly(h: Harness) {
        h.viewModel.open(rating = null, opinion = null, preselected = 4)
        h.publish()
        runCurrent()
    }

    // Nota y texto nuevos: la nota se guarda y la opinión falla con `saveAnswer`.
    private fun TestScope.partiallyPublish(h: Harness, saveAnswer: SaveOpinionOutcome = SaveOpinionOutcome.ServerFailure) {
        h.viewModel.open(rating = null, opinion = null, preselected = 4)
        h.viewModel.onText("Muy bueno")
        h.publish()
        runCurrent()
        h.gateway.rates.single().answer.complete(RateOutcome.Rated)
        runCurrent()
        h.gateway.saves.single().answer.complete(saveAnswer)
        runCurrent()
    }

    private fun TestScope.failRating(h: Harness, answer: RateOutcome) {
        sendRatingOnly(h)
        h.gateway.rates.single().answer.complete(answer)
        runCurrent()
    }

    // --- Abrir ---

    @Test
    fun `starts closed`() = runTest {
        assertEquals(Closed, harness().state)
    }

    @Test
    fun `open starts a draft with the saved review and the preselected stars`() = runTest {
        val h = harness()
        val opinion = ownOpinion("Hola")

        h.viewModel.open(rating = stars(3), opinion = opinion, preselected = 5)

        assertEquals(Open(ReviewDraft.start(stars(3), opinion, preselected = 5)), h.state)
        assertEquals(5, h.open.draft.selected)
        assertEquals("Hola", h.open.draft.text)
        assertFalse(h.open.sending)
        assertNull(h.open.failure)
        assertFalse(h.open.partial)
    }

    @Test
    fun `open without a review starts an empty draft`() = runTest {
        val h = harness()

        h.viewModel.open(rating = null, opinion = null, preselected = null)

        assertNull(h.open.draft.selected)
        assertEquals("", h.open.draft.text)
    }

    @Test
    fun `open without preselection uses the saved rating`() = runTest {
        val h = harness()

        h.viewModel.open(rating = stars(4), opinion = null, preselected = null)

        assertEquals(4, h.open.draft.selected)
    }

    @Test
    fun `reopening discards the previous draft`() = runTest {
        val h = harness()
        h.viewModel.open(rating = null, opinion = null, preselected = 2)
        h.viewModel.onText("borrador")
        h.viewModel.onStars(5)

        h.viewModel.open(rating = null, opinion = null, preselected = 3)

        assertEquals(Open(ReviewDraft.start(null, null, preselected = 3)), h.state)
    }

    @Test
    fun `reopening discards a previous failure`() = runTest {
        val h = harness()
        failRating(h, RateOutcome.Unreachable)

        h.viewModel.open(rating = null, opinion = null, preselected = 2)

        assertEquals(Open(ReviewDraft.start(null, null, preselected = 2)), h.state)
    }

    @Test
    fun `reopening discards the notice of a partial publication`() = runTest {
        val h = harness()
        partiallyPublish(h)

        h.viewModel.open(rating = null, opinion = null, preselected = 1)

        assertFalse(h.open.partial)
        assertNull(h.open.failure)
    }

    @Test
    fun `open is ignored while a publication is in flight`() = runTest {
        val h = harness()
        sendRatingOnly(h)
        val inFlight = h.state

        h.viewModel.open(rating = null, opinion = null, preselected = 1)

        assertEquals(inFlight, h.state)
        assertTrue(h.open.sending)
    }

    // --- Cerrar ---

    @Test
    fun `close closes the sheet`() = runTest {
        val h = harness()
        h.viewModel.open(rating = null, opinion = null, preselected = 4)

        h.viewModel.close()

        assertEquals(Closed, h.state)
    }

    @Test
    fun `close is ignored while a publication is in flight`() = runTest {
        val h = harness()
        sendRatingOnly(h)
        val inFlight = h.state

        h.viewModel.close()

        assertEquals(inFlight, h.state)
    }

    @Test
    fun `close works again once the publication has failed`() = runTest {
        val h = harness()
        failRating(h, RateOutcome.Unreachable)

        h.viewModel.close()

        assertEquals(Closed, h.state)
    }

    // --- Editar ---

    @Test
    fun `onStars changes the selected stars`() = runTest {
        val h = harness()
        h.viewModel.open(rating = null, opinion = null, preselected = null)

        h.viewModel.onStars(2)

        assertEquals(2, h.open.draft.selected)
    }

    @Test
    fun `onText changes the text`() = runTest {
        val h = harness()
        h.viewModel.open(rating = null, opinion = null, preselected = 4)

        h.viewModel.onText("Muy claro")

        assertEquals("Muy claro", h.open.draft.text)
    }

    @Test
    fun `onText clips a long text to the limit`() = runTest {
        val h = harness()
        h.viewModel.open(rating = null, opinion = null, preselected = 4)

        h.viewModel.onText("a".repeat(OpinionText.MAX_LENGTH + 40))

        assertEquals(OpinionText.MAX_LENGTH, h.open.draft.textLength)
    }

    @Test
    fun `editing the stars clears the failure`() = runTest {
        val h = harness()
        failRating(h, RateOutcome.Unreachable)

        h.viewModel.onStars(3)

        assertNull(h.open.failure)
    }

    @Test
    fun `editing the text clears the failure`() = runTest {
        val h = harness()
        failRating(h, RateOutcome.ServerFailure)

        h.viewModel.onText("otra cosa")

        assertNull(h.open.failure)
    }

    @Test
    fun `editing clears the partial notice too`() = runTest {
        val h = harness()
        partiallyPublish(h)

        h.viewModel.onText("Muy bueno, de verdad")

        assertNull(h.open.failure)
        assertFalse(h.open.partial)
    }

    @Test
    fun `editing is ignored while a publication is in flight`() = runTest {
        val h = harness()
        sendRatingOnly(h)
        val inFlight = h.state

        h.viewModel.onStars(1)
        h.viewModel.onText("tarde")

        assertEquals(inFlight, h.state)
    }

    @Test
    fun `editing does nothing while closed`() = runTest {
        val h = harness()

        h.viewModel.onStars(3)
        h.viewModel.onText("nada")

        assertEquals(Closed, h.state)
    }

    // --- Publicar ---

    @Test
    fun `publish without a plan does nothing`() = runTest {
        val h = harness()
        h.viewModel.open(rating = null, opinion = null, preselected = null)

        h.publish()
        runCurrent()

        assertFalse(h.open.sending)
        assertTrue(h.gateway.rates.isEmpty() && h.gateway.saves.isEmpty() && h.gateway.deletes.isEmpty())
        assertEquals(0, h.published)
    }

    @Test
    fun `publish does nothing while closed`() = runTest {
        val h = harness()

        h.publish()
        runCurrent()

        assertEquals(Closed, h.state)
        assertTrue(h.gateway.rates.isEmpty())
        assertEquals(0, h.published)
    }

    @Test
    fun `publish marks the sheet as sending at once`() = runTest {
        val h = harness()
        h.viewModel.open(rating = null, opinion = null, preselected = 4)

        h.publish()

        assertTrue(h.open.sending)
    }

    @Test
    fun `a second publish while sending does not send again`() = runTest {
        val h = harness()
        h.viewModel.open(rating = null, opinion = null, preselected = 4)

        h.publish()
        h.publish()
        runCurrent()
        h.publish()
        runCurrent()
        h.gateway.rates.single().answer.complete(RateOutcome.Rated)
        runCurrent()

        assertEquals(1, h.gateway.rates.size)
        assertEquals(1, h.published)
    }

    @Test
    fun `publish sends the rating only when the text did not change`() = runTest {
        val h = harness()
        sendRatingOnly(h)

        assertEquals(stars(4), h.gateway.rates.single().arg)
        assertTrue(h.gateway.saves.isEmpty() && h.gateway.deletes.isEmpty())
    }

    @Test
    fun `publish sends the opinion only when the rating did not change`() = runTest {
        val h = harness()
        h.viewModel.open(rating = stars(4), opinion = null, preselected = null)
        h.viewModel.onText("Muy claro")
        h.publish()
        runCurrent()

        assertTrue(h.gateway.rates.isEmpty())
        assertEquals("Muy claro", h.gateway.saves.single().arg.value)
    }

    @Test
    fun `publish deletes the opinion when the text is cleared`() = runTest {
        val h = harness()
        h.viewModel.open(rating = stars(4), opinion = ownOpinion("Hola"), preselected = null)
        h.viewModel.onText("")
        h.publish()
        runCurrent()

        assertEquals(1, h.gateway.deletes.size)
    }

    @Test
    fun `publish uses the session in the store`() = runTest {
        val h = harness(testSession(token = "token-9"))
        sendRatingOnly(h)

        assertEquals("token-9", h.gateway.sessionsSeen.single().token)
    }

    @Test
    fun `published closes the sheet and notifies once`() = runTest {
        val h = harness()
        sendRatingOnly(h)

        h.gateway.rates.single().answer.complete(RateOutcome.Rated)
        runCurrent()

        assertEquals(Closed, h.state)
        assertEquals(1, h.published)
    }

    // --- Publicación parcial ---

    @Test
    fun `partially published stays open with the saved rating and the failure`() = runTest {
        val h = harness()

        partiallyPublish(h)

        assertEquals(ReviewFailure.SERVER_FAILURE, h.open.failure)
        assertTrue(h.open.partial)
        assertFalse(h.open.sending)
        assertEquals(stars(4), h.open.draft.initialRating)
        assertEquals("Muy bueno", h.open.draft.text)
    }

    @Test
    fun `partially published notifies once`() = runTest {
        val h = harness()

        partiallyPublish(h)

        assertEquals(1, h.published)
    }

    @Test
    fun `retry after a partial publication sends only the opinion`() = runTest {
        val h = harness()
        partiallyPublish(h)

        h.publish()
        runCurrent()
        h.gateway.saves.last().answer.complete(SaveOpinionOutcome.Saved)
        runCurrent()

        assertEquals(1, h.gateway.rates.size)
        assertEquals(2, h.gateway.saves.size)
        assertEquals(Closed, h.state)
    }

    @Test
    fun `each submission notifies once, also the retry after a partial one`() = runTest {
        val h = harness()
        partiallyPublish(h)

        h.publish()
        runCurrent()
        h.gateway.saves.last().answer.complete(SaveOpinionOutcome.Saved)
        runCurrent()

        assertEquals(2, h.published)
    }

    @Test
    fun `a retry that fails keeps the partial notice with the new failure`() = runTest {
        val h = harness()
        partiallyPublish(h)

        h.publish()
        runCurrent()
        h.gateway.saves.last().answer.complete(SaveOpinionOutcome.Unreachable)
        runCurrent()

        assertEquals(ReviewFailure.UNREACHABLE, h.open.failure)
        assertTrue(h.open.partial)
        assertEquals(1, h.published)
    }

    @Test
    fun `while retrying a partial publication the failure is hidden`() = runTest {
        val h = harness()
        partiallyPublish(h)

        h.publish()

        assertNull(h.open.failure)
        assertTrue(h.open.sending)
    }

    @Test
    fun `a partial publication with a rejected opinion keeps the rejection`() = runTest {
        val h = harness()

        partiallyPublish(
            h,
            SaveOpinionOutcome.Rejected(listOf(ServerFieldError("comment", "INVALID_OPINION"))),
        )

        assertEquals(ReviewFailure.OPINION_REJECTED, h.open.failure)
        assertTrue(h.open.partial)
    }

    @Test
    fun `a partial publication whose opinion deletion fails is partial too`() = runTest {
        val h = harness()
        h.viewModel.open(rating = stars(2), opinion = ownOpinion("Hola"), preselected = 5)
        h.viewModel.onText("")
        h.publish()
        runCurrent()
        h.gateway.rates.single().answer.complete(RateOutcome.Rated)
        runCurrent()
        h.gateway.deletes.single().answer.complete(DeleteOpinionOutcome.Unreachable)
        runCurrent()

        assertEquals(ReviewFailure.UNREACHABLE, h.open.failure)
        assertTrue(h.open.partial)
    }

    // --- Fallos ---

    @Test
    fun `a failed publication stays open with the failure and the draft`() = runTest {
        val h = harness()
        h.viewModel.open(rating = null, opinion = null, preselected = 4)
        val draft = h.open.draft

        h.publish()
        runCurrent()
        h.gateway.rates.single().answer.complete(RateOutcome.Unreachable)
        runCurrent()

        assertEquals(Open(draft, sending = false, failure = ReviewFailure.UNREACHABLE, partial = false), h.state)
    }

    @Test
    fun `a failed publication does not notify`() = runTest {
        val h = harness()

        failRating(h, RateOutcome.ServerFailure)

        assertEquals(0, h.published)
    }

    @Test
    fun `own course is shown as a failure`() = runTest {
        val h = harness()
        failRating(h, RateOutcome.OwnCourse)
        assertEquals(ReviewFailure.OWN_COURSE, h.open.failure)
    }

    // --- Inscripción aún sin sincronizar (403 NOT_ENROLLED) ---

    @Test
    fun `not enrolled is shown as a failure and the sheet stays open with the draft`() = runTest {
        val h = harness()
        h.viewModel.open(rating = null, opinion = null, preselected = 4)
        val draft = h.open.draft

        h.publish()
        runCurrent()
        h.gateway.rates.single().answer.complete(RateOutcome.NotEnrolled)
        runCurrent()

        assertEquals(Open(draft, sending = false, failure = ReviewFailure.NOT_ENROLLED, partial = false), h.state)
        assertEquals(0, h.published)
    }

    @Test
    fun `not enrolled asks for one sync`() = runTest {
        val h = harness()

        failRating(h, RateOutcome.NotEnrolled)

        assertEquals(1, h.syncRequests)
    }

    @Test
    fun `a not enrolled opinion asks for one sync`() = runTest {
        val h = harness()
        h.viewModel.open(rating = stars(4), opinion = null, preselected = null)
        h.viewModel.onText("texto")
        h.publish()
        runCurrent()

        h.gateway.saves.single().answer.complete(SaveOpinionOutcome.NotEnrolled)
        runCurrent()

        assertEquals(ReviewFailure.NOT_ENROLLED, h.open.failure)
        assertEquals(1, h.syncRequests)
    }

    // Un parcial con ese motivo también pide la sincronización, una sola vez.
    @Test
    fun `a partial publication with not enrolled asks for one sync`() = runTest {
        val h = harness()

        partiallyPublish(h, SaveOpinionOutcome.NotEnrolled)

        assertEquals(ReviewFailure.NOT_ENROLLED, h.open.failure)
        assertTrue(h.open.partial)
        assertEquals(1, h.syncRequests)
    }

    // Una petición por envío fallido: reintentar y fallar otra vez la pide de nuevo.
    @Test
    fun `each failed submission with not enrolled asks for a sync`() = runTest {
        val h = harness()
        failRating(h, RateOutcome.NotEnrolled)

        h.publish()
        runCurrent()
        h.gateway.rates.last().answer.complete(RateOutcome.NotEnrolled)
        runCurrent()

        assertEquals(2, h.gateway.rates.size)
        assertEquals(2, h.syncRequests)
    }

    @Test
    fun `after not enrolled the user can publish again`() = runTest {
        val h = harness()
        failRating(h, RateOutcome.NotEnrolled)

        h.publish()
        runCurrent()
        h.gateway.rates.last().answer.complete(RateOutcome.Rated)
        runCurrent()

        assertEquals(Closed, h.state)
        assertEquals(1, h.published)
        assertEquals(1, h.syncRequests)
    }

    @Test
    fun `no sync is asked when opening or editing`() = runTest {
        val h = harness()

        h.viewModel.open(rating = null, opinion = null, preselected = 4)
        h.viewModel.onStars(5)
        h.viewModel.onText("texto")
        h.viewModel.close()

        assertEquals(0, h.syncRequests)
    }

    @Test
    fun `no sync is asked while the not enrolled answer is pending`() = runTest {
        val h = harness()

        sendRatingOnly(h)

        assertEquals(0, h.syncRequests)
    }

    @Test
    fun `other failures do not ask for a sync`() = runTest {
        listOf(
            RateOutcome.OwnCourse,
            RateOutcome.NotFound,
            RateOutcome.ServerFailure,
            RateOutcome.Unreachable,
            RateOutcome.SessionExpired,
        ).forEach { answer ->
            val h = harness()
            failRating(h, answer)
            assertEquals("con $answer", 0, h.syncRequests)
        }
    }

    @Test
    fun `a published review does not ask for a sync`() = runTest {
        val h = harness()
        sendRatingOnly(h)

        h.gateway.rates.single().answer.complete(RateOutcome.Rated)
        runCurrent()

        assertEquals(0, h.syncRequests)
    }

    @Test
    fun `missing course is shown as a failure`() = runTest {
        val h = harness()
        failRating(h, RateOutcome.NotFound)
        assertEquals(ReviewFailure.COURSE_NOT_FOUND, h.open.failure)
    }

    @Test
    fun `server failure is shown as a failure`() = runTest {
        val h = harness()
        failRating(h, RateOutcome.ServerFailure)
        assertEquals(ReviewFailure.SERVER_FAILURE, h.open.failure)
    }

    @Test
    fun `a rejected rating is shown as a failure`() = runTest {
        val h = harness()
        failRating(h, RateOutcome.Rejected(listOf(ServerFieldError("stars", "INVALID_RATING"))))
        assertEquals(ReviewFailure.RATING_REJECTED, h.open.failure)
    }

    @Test
    fun `a rejected opinion is a failure of the field`() = runTest {
        val h = harness()
        h.viewModel.open(rating = stars(4), opinion = null, preselected = null)
        h.viewModel.onText("texto")
        h.publish()
        runCurrent()

        h.gateway.saves.single().answer.complete(
            SaveOpinionOutcome.Rejected(listOf(ServerFieldError("comment", "INVALID_OPINION"))),
        )
        runCurrent()

        assertEquals(ReviewFailure.OPINION_REJECTED, h.open.failure)
        assertFalse(h.open.partial)
        assertEquals("texto", h.open.draft.text)
    }

    @Test
    fun `after a failure the user can publish again`() = runTest {
        val h = harness()
        failRating(h, RateOutcome.Unreachable)

        h.publish()
        runCurrent()
        h.gateway.rates.last().answer.complete(RateOutcome.Rated)
        runCurrent()

        assertEquals(2, h.gateway.rates.size)
        assertEquals(Closed, h.state)
        assertEquals(1, h.published)
    }

    // --- Sesión ---

    @Test
    fun `an expired session clears the session and closes without error`() = runTest {
        val h = harness()

        failRating(h, RateOutcome.SessionExpired)

        assertEquals(Closed, h.state)
        assertEquals(1, h.sessions.clears)
        assertNull(h.sessions.current())
    }

    @Test
    fun `an expired session does not notify`() = runTest {
        val h = harness()

        failRating(h, RateOutcome.SessionExpired)

        assertEquals(0, h.published)
    }

    @Test
    fun `an expired session after the rating was saved closes without error too`() = runTest {
        val h = harness()

        partiallyPublish(h, SaveOpinionOutcome.SessionExpired)

        assertEquals(Closed, h.state)
        assertEquals(1, h.sessions.clears)
        assertEquals(0, h.published)
    }

    @Test
    fun `an expired session does not clear a newer session`() = runTest {
        val h = harness()
        sendRatingOnly(h)
        h.sessions.save(testSession(token = "token-2"))

        h.gateway.rates.single().answer.complete(RateOutcome.SessionExpired)
        runCurrent()

        assertEquals(Closed, h.state)
        assertEquals(0, h.sessions.clears)
        assertEquals("token-2", h.sessions.current()?.token)
    }

    @Test
    fun `without a session the sheet closes and nothing is sent`() = runTest {
        val h = harness(session = null)
        h.viewModel.open(rating = null, opinion = null, preselected = 4)

        h.publish()
        runCurrent()

        assertEquals(Closed, h.state)
        assertTrue(h.gateway.rates.isEmpty())
        assertEquals(0, h.published)
    }
}
