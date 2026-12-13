package es.ulpgc.pamn.dominio.ui.screens.detail.review

import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.DeleteOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.DeleteRatingOutcome
import es.ulpgc.pamn.dominio.course.opinion.FakeCourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.RateOutcome
import es.ulpgc.pamn.dominio.course.opinion.RemoveCourseReview
import es.ulpgc.pamn.dominio.course.opinion.SaveOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import es.ulpgc.pamn.dominio.course.opinion.SubmitCourseReview
import es.ulpgc.pamn.dominio.data.progress.ProgressSyncRequester
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.COURSE_ID
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.CountingSessionStore
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.sessionStoreWith
import es.ulpgc.pamn.dominio.ui.screens.detail.opinions.testSession
import kotlinx.coroutines.CompletableDeferred

// Piezas comunes de los tests del ViewModel de la hoja «Valora el curso».

// Una llamada de escritura en vuelo: lo que se pidió (`arg`) y la respuesta, que decide el test.
internal class WriteCall<A, T>(val arg: A) {
    val answer = CompletableDeferred<T>()
}

// Las cuatro escrituras esperan a que el test responda y quedan registradas en orden. Delegación de Kotlin
// (`by`): todo lo demás lo hace el gateway falso.
internal class PendingWritesGateway(
    fake: FakeCourseOpinionGateway = FakeCourseOpinionGateway(),
) : CourseOpinionGateway by fake {

    val rates = mutableListOf<WriteCall<StarRating, RateOutcome>>()
    val saves = mutableListOf<WriteCall<OpinionText, SaveOpinionOutcome>>()
    val deletes = mutableListOf<WriteCall<Unit, DeleteOpinionOutcome>>()
    val ratingDeletes = mutableListOf<WriteCall<Unit, DeleteRatingOutcome>>()

    // Las sesiones con las que llegaron las escrituras (para comprobar que no se usa otra).
    val sessionsSeen = mutableListOf<Session>()

    override suspend fun rate(session: Session, courseId: String, stars: StarRating): RateOutcome {
        sessionsSeen += session
        return WriteCall<StarRating, RateOutcome>(stars).also { rates += it }.answer.await()
    }

    override suspend fun saveOpinion(session: Session, courseId: String, text: OpinionText): SaveOpinionOutcome {
        sessionsSeen += session
        return WriteCall<OpinionText, SaveOpinionOutcome>(text).also { saves += it }.answer.await()
    }

    override suspend fun deleteOpinion(session: Session, courseId: String): DeleteOpinionOutcome {
        sessionsSeen += session
        return WriteCall<Unit, DeleteOpinionOutcome>(Unit).also { deletes += it }.answer.await()
    }

    override suspend fun deleteRating(session: Session, courseId: String): DeleteRatingOutcome {
        sessionsSeen += session
        return WriteCall<Unit, DeleteRatingOutcome>(Unit).also { ratingDeletes += it }.answer.await()
    }
}

// Cuenta las peticiones de sincronizar el progreso (ProgressSyncRequester.requestSync).
internal class SyncCounter : ProgressSyncRequester {
    var requests = 0
        private set

    override fun requestSync() {
        requests++
    }
}

// El ViewModel con sus dependencias de prueba, compartido por los tests de publicar y de eliminar.
internal class Harness(
    val gateway: PendingWritesGateway,
    val sessions: CountingSessionStore,
    val viewModel: CourseReviewSheetViewModel,
    private val sync: SyncCounter,
) {
    // Cuántas veces ha pedido la hoja sincronizar el progreso.
    val syncRequests get() = sync.requests

    // Cuántas veces se ha llamado a `onPublished` (en el destino: CourseOpinionsViewModel::refresh).
    var published = 0
        private set

    // Cuántas veces se ha llamado a `onRemoved` (en el destino, también CourseOpinionsViewModel::refresh).
    var removed = 0
        private set

    val state get() = viewModel.state
    val open get() = viewModel.state as CourseReviewSheetState.Open

    fun publish() = viewModel.onPublish { published++ }

    fun confirmRemoval() = viewModel.onRemoveConfirm { removed++ }
}

internal suspend fun harness(session: Session? = testSession()): Harness {
    val gateway = PendingWritesGateway()
    val sessions = CountingSessionStore(sessionStoreWith(session))
    val sync = SyncCounter()
    val viewModel = CourseReviewSheetViewModel(
        COURSE_ID,
        SubmitCourseReview(gateway),
        RemoveCourseReview(gateway),
        sessions,
        sync,
    )
    return Harness(gateway, sessions, viewModel, sync)
}
