package es.ulpgc.pamn.dominio.course.progress

import es.ulpgc.pamn.dominio.account.SessionStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Clock
import kotlin.time.Instant

// ProgressStore, EnrollmentStore, EnrolledCourses, ProgressSyncStore, EnrollmentsReader y
// CoursePauseStore en memoria: el progreso dura mientras la app está abierta (como
// InMemorySessionStore). Un solo objeto cumple los seis puertos.
// Un solo MutableStateFlow con el progreso de cada usuario: id de la cuenta de la sesión →
// UserProgress. La sesión y el reloj se inyectan (el reloj, para fijar las fechas en los tests).
class InMemoryProgressStore(
    private val sessions: SessionStore,
    private val clock: Clock = Clock.System,
) : ProgressStore, EnrollmentStore, EnrolledCourses, ProgressSyncStore, EnrollmentsReader, CoursePauseStore {

    private val progress = MutableStateFlow<Map<String, UserProgress>>(emptyMap())

    override fun mastered(courseId: String): Flow<Set<String>> =
        watch(whenNoSession = emptySet()) { it.masteredIds(courseId) }

    override fun enrolled(courseId: String): Flow<Boolean> =
        watch(whenNoSession = false) { it.isEnrolledIn(courseId) }

    // Inicio (docs/tareas/inicio.md, paso 2): todas las inscripciones, con lo dominado.
    override fun enrollments(): Flow<List<EnrollmentSnapshot>> =
        watch(whenNoSession = emptyList()) { it.snapshot() }

    override fun enrolledCourseIds(): Flow<Set<String>> =
        watch(whenNoSession = emptySet()) { it.enrolledCourseIds() }

    override fun paused(courseId: String): Flow<Boolean> =
        watch(whenNoSession = false) { it.isPaused(courseId) }

    override fun pausedCourseIds(): Flow<Set<String>> =
        watch(whenNoSession = emptySet()) { it.pausedCourseIds() }

    override suspend fun setPaused(courseId: String, paused: Boolean) {
        change { user, _ -> user.withPaused(courseId, paused) }
    }

    override suspend fun enroll(courseId: String) {
        change { user, now -> user.enrolledIn(courseId, now) }
    }

    // withoutCourse es pura: una sola update aplica la baja de forma atómica sin tocar el mapa si
    // el usuario o el curso no existen.
    override suspend fun unenroll(userId: String, courseId: String) {
        progress.update { all ->
            val current = all[userId] ?: return@update all
            val updated = current.withoutCourse(courseId)
            when {
                updated === current -> all
                updated.courses.isEmpty() -> all - userId
                else -> all + (userId to updated)
            }
        }
    }

    override suspend fun markMastered(courseId: String, moduleId: String) {
        change { user, now -> user.masteredIn(courseId, moduleId, now) }
    }

    override suspend fun pending(userId: String): ProgressSnapshot = progressOf(userId).pending()

    // settled es pura: una sola update aplica las dos partes de golpe (atómico).
    override suspend fun settle(userId: String, sent: ProgressSnapshot, remote: ProgressSnapshot) {
        progress.update { all -> all + (userId to (all[userId] ?: UserProgress()).settled(sent, remote)) }
    }

    // Todo el estado de un usuario, con sus fechas (solo lectura). Lo usan pending y los tests
    // (que necesitan ver también lo ya subido).
    internal fun progressOf(userId: String): UserProgress = progress.value[userId] ?: UserProgress()

    // La sesión se lee al empezar a escuchar (el bloque de flow se ejecuta entonces): quien ya
    // escucha sigue con su usuario aunque luego entre otro. Sin sesión emite el valor vacío y termina.
    // distinctUntilChanged evita avisar cuando cambia otro curso.
    private fun <T> watch(whenNoSession: T, select: (UserProgress) -> T): Flow<T> = flow {
        val userId = sessions.current()?.account?.id
        if (userId == null) emit(whenNoSession)
        else emitAll(progress.map { select(it[userId] ?: UserProgress()) }.distinctUntilChanged())
    }

    // current() y clock.now() se leen antes de update: current() es suspend y la lambda de update
    // puede repetirse si dos escrituras coinciden, así que debe ser pura. Si la lambda lanza
    // (p. ej. dominar sin inscripción), update no cambia el valor: no queda nada escrito.
    private suspend fun change(transform: (UserProgress, now: Instant) -> UserProgress) {
        val userId = checkNotNull(sessions.current()) { "There is no session: log in first" }.account.id
        val now = clock.now()
        progress.update { all -> all + (userId to transform(all[userId] ?: UserProgress(), now)) }
    }
}
