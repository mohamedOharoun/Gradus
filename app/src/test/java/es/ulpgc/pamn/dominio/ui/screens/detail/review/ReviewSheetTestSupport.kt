package es.ulpgc.pamn.dominio.ui.screens.detail.review

import es.ulpgc.pamn.dominio.account.Session
import es.ulpgc.pamn.dominio.course.opinion.CourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.DeleteOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.FakeCourseOpinionGateway
import es.ulpgc.pamn.dominio.course.opinion.OpinionText
import es.ulpgc.pamn.dominio.course.opinion.RateOutcome
import es.ulpgc.pamn.dominio.course.opinion.SaveOpinionOutcome
import es.ulpgc.pamn.dominio.course.opinion.StarRating
import kotlinx.coroutines.CompletableDeferred

// Piezas comunes de los tests del ViewModel de la hoja «Valora el curso».

// Una llamada de escritura en vuelo: lo que se pidió (`arg`) y la respuesta, que decide el test.
internal class WriteCall<A, T>(val arg: A) {
    val answer = CompletableDeferred<T>()
}

// Las tres escrituras esperan a que el test responda y quedan registradas en orden. Delegación de Kotlin (`by`):
// todo lo demás lo hace el gateway falso.
internal class PendingWritesGateway(
    fake: FakeCourseOpinionGateway = FakeCourseOpinionGateway(),
) : CourseOpinionGateway by fake {

    val rates = mutableListOf<WriteCall<StarRating, RateOutcome>>()
    val saves = mutableListOf<WriteCall<OpinionText, SaveOpinionOutcome>>()
    val deletes = mutableListOf<WriteCall<Unit, DeleteOpinionOutcome>>()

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
}
