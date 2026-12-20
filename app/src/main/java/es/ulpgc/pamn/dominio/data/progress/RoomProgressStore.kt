package es.ulpgc.pamn.dominio.data.progress

import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import es.ulpgc.pamn.dominio.course.progress.EnrollmentSnapshot
import es.ulpgc.pamn.dominio.course.progress.EnrolledCourses
import es.ulpgc.pamn.dominio.course.progress.EnrollmentStore
import es.ulpgc.pamn.dominio.course.progress.EnrollmentsReader
import es.ulpgc.pamn.dominio.course.progress.ProgressSnapshot
import es.ulpgc.pamn.dominio.course.progress.ProgressStore
import es.ulpgc.pamn.dominio.course.progress.ProgressSyncStore
import es.ulpgc.pamn.dominio.data.session.watchForUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

// ProgressStore, EnrollmentStore, EnrolledCourses, ProgressSyncStore, EnrollmentsReader y
// CoursePauseStore guardados en el móvil con Room (Adapter de los puertos). Se comporta igual que
// InMemoryProgressStore: por usuario (session.account.id), primera fecha, pending solo al insertar,
// sin sesión lee vacío y escribir (enroll / markMastered / setPause) lanza.
// La pausa y el recordatorio (v5) viajan con su inscripción: pending() los trae si están pendientes y
// settle los fusiona con LWW (ProgressSettle.kt). El recordatorio de un curso lo escribe
// RoomReminderStore sobre la misma tabla.
// unenroll recibe userId explícito, es idempotente y borra la inscripción con un solo DELETE (la
// cascada de v4 borra sus dominados y su recordatorio); markMastered comprueba e inserta en
// @Transaction para evitar carreras con una baja concurrente (decisión B-5). pending y settle van
// también cada uno en su transacción.
class RoomProgressStore(
    private val dao: ProgressDao,
    private val sessions: SessionStore,
    private val clock: Clock = Clock.System,
) : ProgressStore, EnrollmentStore, EnrolledCourses, ProgressSyncStore, EnrollmentsReader, CoursePauseStore {

    override fun mastered(courseId: String): Flow<Set<String>> =
        sessions.watchForUser(whenNoSession = emptySet()) { userId ->
            dao.watchMasteredIds(userId, courseId).map { it.toSet() }
        }

    override fun enrolled(courseId: String): Flow<Boolean> =
        sessions.watchForUser(whenNoSession = false) { userId -> dao.watchEnrolled(userId, courseId) }

    // Inicio (docs/tareas/inicio.md, paso 2): las tres tablas del usuario, juntas con el Mapper de
    // ProgressRows (cada inscripción con sus módulos, su pausa y su recordatorio). combine emite cuando
    // cambia cualquiera de las tres. Por la clave foránea no hay módulo ni recordatorio sin inscripción;
    // si un instante llegara antes el módulo o el recordatorio que su inscripción (o al revés, en una
    // baja), toSnapshot lo deja fuera sin lanzar y el valor siguiente lo corrige.
    override fun enrollments(): Flow<List<EnrollmentSnapshot>> =
        sessions.watchForUser(whenNoSession = emptyList()) { userId ->
            combine(
                dao.watchEnrollments(userId),
                dao.watchMasteredModules(userId),
                dao.watchCourseReminders(userId),
            ) { enrollments, modules, reminders ->
                ProgressRows(enrollments, modules, reminders).toSnapshot().enrollments
            }
        }

    // Room devuelve una lista; el puerto promete un conjunto (sin orden ni repetidos).
    override fun enrolledCourseIds(): Flow<Set<String>> =
        sessions.watchForUser(whenNoSession = emptySet()) { userId ->
            dao.watchEnrolledCourseIds(userId).map { it.toSet() }
        }

    override fun paused(courseId: String): Flow<Boolean> =
        sessions.watchForUser(whenNoSession = false) { userId -> dao.watchPaused(userId, courseId) }

    override fun pausedCourseIds(): Flow<Set<String>> =
        sessions.watchForUser(whenNoSession = emptySet()) { userId ->
            dao.watchPausedCourseIds(userId).map { it.toSet() }
        }

    // Si ya estaba inscrito, INSERT OR IGNORE no toca la fila: se conservan la fecha y pending.
    override suspend fun enroll(courseId: String) {
        val userId = currentUserId()
        dao.insertEnrollmentIfAbsent(EnrollmentEntity(userId, courseId, clock.now(), pending = true))
    }

    // La inscripción se comprueba e inserta en la misma transacción (markMasteredIfEnrolled): así
    // no puede entrelazarse con una baja concurrente y lanza la IllegalStateException del puerto
    // (con el curso, nunca el token), quedando la clave foránea como segunda capa.
    override suspend fun markMastered(courseId: String, moduleId: String) {
        val userId = currentUserId()
        val saved = dao.markMasteredIfEnrolled(
            MasteredModuleEntity(userId, courseId, moduleId, clock.now(), pending = true),
        )
        check(saved) { "Not enrolled in course $courseId: enroll before mastering it" }
    }

    // Sin inscripción el UPDATE no afecta a ninguna fila ni la crea; repetir el estado actual tampoco
    // escribe. Si cambia, deja pause_pending = 1 (la inscripción y los módulos no se tocan).
    override suspend fun setPause(courseId: String, pause: EnrollmentPause) {
        dao.updatePause(currentUserId(), courseId, pause.paused, pause.updatedAt)
    }

    // El usuario va por parámetro (decisión B-2): no lee SessionStore y es idempotente.
    // ON DELETE CASCADE borra los dominados y el recordatorio de ese curso.
    override suspend fun unenroll(userId: String, courseId: String) =
        dao.deleteEnrollment(userId, courseId)

    // El usuario va por parámetro (decisión 11): estos dos no leen la sesión.
    override suspend fun pending(userId: String): ProgressSnapshot = dao.pendingRows(userId).toPendingSnapshot()

    override suspend fun settle(userId: String, sent: ProgressSnapshot, remote: ProgressSnapshot) =
        dao.settle(sent = sent.toRows(userId), remote = remote.toRows(userId))

    private suspend fun currentUserId(): String =
        checkNotNull(sessions.current()) { "There is no session: log in first" }.account.id
}
