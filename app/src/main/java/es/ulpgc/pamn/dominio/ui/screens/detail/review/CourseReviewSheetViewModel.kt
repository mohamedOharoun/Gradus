package es.ulpgc.pamn.dominio.ui.screens.detail.review

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.account.clearIfCurrent
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.OwnOpinion
import es.ulpgc.pamn.dominio.course.opinion.RemoveCourseReview
import es.ulpgc.pamn.dominio.course.opinion.ReviewRemoval
import es.ulpgc.pamn.dominio.course.opinion.ReviewDraft
import es.ulpgc.pamn.dominio.course.opinion.ReviewFailure
import es.ulpgc.pamn.dominio.course.opinion.ReviewSubmission
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.course.opinion.SubmitCourseReview
import es.ulpgc.pamn.dominio.data.progress.ProgressSyncRequester
import kotlinx.coroutines.launch

// El estado de la hoja «Valora el curso»: abierta o cerrada, el borrador, si se está enviando y el último fallo.
// Qué se publica (ReviewDraft.plan) y en qué orden (SubmitCourseReview) es de `sharedLogic`: aquí solo se
// traduce cada desenlace a un estado. No atrapa excepciones: la cancelación debe propagarse.
//
// Mientras se envía, la hoja no se cierra (`open` y `close` no hacen nada) y no se edita: así el resultado
// siempre llega a una hoja abierta y el borrador no cambia bajo el envío. Eliminar la valoración usa el mismo
// `sending` (con `removing` para saber qué botón muestra el indicador): bloquea igual.
class CourseReviewSheetViewModel(
    private val courseId: String,
    private val submit: SubmitCourseReview,
    private val remove: RemoveCourseReview,
    private val sessions: SessionStore,
    private val progressSync: ProgressSyncRequester,
) : ViewModel() {

    companion object {
        // Factory Method, como el de CourseOpinionsViewModel: el caso de uso se crea aquí, con el gateway.
        // `progressSync` entra por aquí (no se busca en AppContainer dentro del ViewModel).
        fun factory(
            courseId: String,
            gateway: CourseOpinionGateway,
            sessions: SessionStore,
            progressSync: ProgressSyncRequester,
        ) = viewModelFactory {
            initializer {
                CourseReviewSheetViewModel(
                    courseId,
                    SubmitCourseReview(gateway),
                    RemoveCourseReview(gateway),
                    sessions,
                    progressSync,
                )
            }
        }
    }

    var state by mutableStateOf<CourseReviewSheetState>(CourseReviewSheetState.Closed)
        private set

    // Abre con un borrador nuevo siempre: no se arrastra el de otra apertura. `rating` y `opinion` son lo que
    // ya tiene guardado el usuario (nulos si no hay); `preselected`, la estrella tocada en la tarjeta.
    fun open(rating: StarRating?, opinion: OwnOpinion?, preselected: Int?) {
        if (isSending()) return
        state = CourseReviewSheetState.Open(ReviewDraft.start(rating, opinion, preselected))
    }

    fun onStars(stars: Int) = edit { it.withStars(stars) }

    fun onText(raw: String) = edit { it.withText(raw) }

    fun close() {
        if (isSending()) return
        state = CourseReviewSheetState.Closed
    }

    // `onPublished` (en el destino, `CourseOpinionsViewModel::refresh`) se llama una vez por envío en el que la
    // nota quedó guardada: al publicar todo y al publicar solo la nota. Con un fallo o con 401, nunca.
    fun onPublish(onPublished: () -> Unit) {
        val open = state as? CourseReviewSheetState.Open ?: return
        if (open.sending) return
        val plan = open.draft.plan() ?: return
        // `sending` se marca antes de lanzar la corrutina: un segundo toque ya lo encuentra puesto.
        state = open.copy(sending = true, failure = null)
        viewModelScope.launch {
            val session = sessions.current()
            if (session == null) {
                state = CourseReviewSheetState.Closed
                return@launch
            }
            val result = submit(session, courseId, plan)
            // Una petición de sincronización por envío que acaba en NOT_ENROLLED (también en un parcial).
            if (result.failureOrNull() == ReviewFailure.NOT_ENROLLED) progressSync.requestSync()
            when (result) {
                ReviewSubmission.Published -> {
                    state = CourseReviewSheetState.Closed
                    onPublished()
                }
                is ReviewSubmission.PartiallyPublished ->
                    if (result.failure == ReviewFailure.SESSION_EXPIRED) {
                        expire(session)
                    } else {
                        state = CourseReviewSheetState.Open(
                            draft = open.draft.withSavedRating(),
                            failure = result.failure,
                            partial = PartialKind.RATING_SAVED,
                        )
                        onPublished()
                    }
                is ReviewSubmission.Failed ->
                    if (result.failure == ReviewFailure.SESSION_EXPIRED) {
                        expire(session)
                    } else {
                        // `partial` se conserva: si antes hubo un parcial, la nota sigue guardada.
                        state = open.copy(sending = false, failure = result.failure)
                    }
            }
        }
    }

    // Pide confirmar la eliminación. Sin nota guardada (primera valoración) no hay nada que eliminar.
    fun onRemoveRequest() {
        val open = state as? CourseReviewSheetState.Open ?: return
        if (open.sending || open.draft.initialRating == null) return
        state = open.copy(confirmingRemoval = true)
    }

    // Cerrar el diálogo no llama a nada.
    fun onRemoveDismiss() {
        val open = state as? CourseReviewSheetState.Open ?: return
        if (open.sending) return
        state = open.copy(confirmingRemoval = false)
    }

    // Solo tras `onRemoveRequest`. `onRemoved` (en el destino, `CourseOpinionsViewModel::refresh`) se llama una vez
    // por eliminación que cambió algo público: al quitarlo todo y al quitar solo la opinión (aunque la sesión
    // caduque justo después: la opinión ya no está en la lista). Con un fallo total o con 401 sin parcial, nunca.
    // `hasOpinion` sale de lo guardado (`initialOpinion`), no del texto escrito.
    fun onRemoveConfirm(onRemoved: () -> Unit) {
        val open = state as? CourseReviewSheetState.Open ?: return
        if (open.sending || !open.confirmingRemoval) return
        state = open.copy(sending = true, removing = true, confirmingRemoval = false, failure = null)
        viewModelScope.launch {
            val session = sessions.current()
            if (session == null) {
                state = CourseReviewSheetState.Closed
                return@launch
            }
            when (val result = remove(session, courseId, hasOpinion = open.hasSavedOpinion)) {
                ReviewRemoval.Removed -> {
                    state = CourseReviewSheetState.Closed
                    onRemoved()
                }
                is ReviewRemoval.PartiallyRemoved -> {
                    if (result.failure == ReviewFailure.SESSION_EXPIRED) {
                        expire(session)
                    } else {
                        state = CourseReviewSheetState.Open(
                            draft = open.draft.withDeletedOpinion(),
                            failure = result.failure,
                            partial = PartialKind.OPINION_DELETED,
                        )
                    }
                    onRemoved()
                }
                is ReviewRemoval.Failed ->
                    if (result.failure == ReviewFailure.SESSION_EXPIRED) {
                        expire(session)
                    } else {
                        // `partial` se conserva: si antes hubo un parcial, la opinión sigue borrada.
                        state = open.copy(
                            sending = false,
                            removing = false,
                            confirmingRemoval = false,
                            failure = result.failure,
                        )
                    }
            }
        }
    }

    private fun ReviewSubmission.failureOrNull(): ReviewFailure? = when (this) {
        ReviewSubmission.Published -> null
        is ReviewSubmission.PartiallyPublished -> failure
        is ReviewSubmission.Failed -> failure
    }

    // 401: se borra la sesión (GradusNavHost lleva a Login) y la hoja se cierra sin enseñar error.
    private suspend fun expire(session: Session) {
        sessions.clearIfCurrent(session)
        state = CourseReviewSheetState.Closed
    }

    // Editar borra el fallo y los avisos de parcial: el borrador ya recuerda lo guardado y lo borrado.
    private fun edit(change: (ReviewDraft) -> ReviewDraft) {
        val open = state as? CourseReviewSheetState.Open ?: return
        if (open.sending) return
        state = open.copy(draft = change(open.draft), failure = null, partial = null)
    }

    private fun isSending(): Boolean = (state as? CourseReviewSheetState.Open)?.sending == true
}
