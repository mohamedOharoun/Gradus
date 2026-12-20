package es.ulpgc.pamn.dominio.course.progress

import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettingsStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Clock
import kotlin.time.Instant

// ProgressStore, EnrollmentStore, EnrolledCourses, ProgressSyncStore, EnrollmentsReader,
// CoursePauseStore y ReminderStore en memoria: el progreso dura mientras la app está abierta (como
// InMemorySessionStore). Un solo objeto cumple los siete puertos (patrón Repository del agregado
// CourseProgress, que guarda también la pausa y el recordatorio).
// Un solo MutableStateFlow con el progreso de cada usuario: id de la cuenta de la sesión →
// UserProgress. Así settle cambia inscripciones, módulos, pausas y recordatorios en una sola
// update (atómico, sin Mutex). La sesión y el reloj se inyectan (el reloj, para fijar las fechas
// en los tests).
class InMemoryProgressStore(
    private val sessions: SessionStore,
    private val clock: Clock = Clock.System,
) : ProgressStore, EnrollmentStore, EnrolledCourses, ProgressSyncStore, EnrollmentsReader, CoursePauseStore,
    ReminderStore, ReminderSettingsStore {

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

    override suspend fun setPause(courseId: String, pause: EnrollmentPause) {
        change { user, _ -> user.withPause(courseId, pause) }
    }

    override fun reminders(): Flow<List<CourseReminder>> =
        watch(whenNoSession = emptyList()) { it.reminders() }

    override fun reminder(courseId: String): Flow<CourseReminder?> =
        watch(whenNoSession = null) { it.reminderOf(courseId) }

    override fun settings(): Flow<ReminderSettings> =
        watch(whenNoSession = ReminderSettings.DEFAULT) { it.effectiveReminderSettings() }

    override suspend fun setAlgorithm(algorithm: ReminderAlgorithm, updatedAt: Instant): Boolean =
        updateReminderSettings { it.withReminderAlgorithm(algorithm, updatedAt) }

    override suspend fun setTime(time: ReminderTime, updatedAt: Instant): Boolean =
        updateReminderSettings { it.withReminderTime(time, updatedAt) }

    // Sin sesión o sin inscripción no se llama a change. withReminder lanza si change devuelve otro
    // curso: update no cambia el valor y la excepción sale. Devolver el mismo mapa no avisa a nadie.
    override suspend fun update(courseId: String, change: (CourseReminder?) -> CourseReminder?) {
        val userId = sessions.current()?.account?.id ?: return
        progress.update { all ->
            val user = all[userId] ?: return@update all
            val course = user.courses[courseId] ?: return@update all
            val changed = change(course.reminder) ?: return@update all
            val updated = user.withReminder(courseId, changed)
            if (updated === user) all else all + (userId to updated)
        }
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
                updated.courses.isEmpty() && updated.reminderSettings == null -> all - userId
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

    private suspend fun updateReminderSettings(transform: (UserProgress) -> UserProgress): Boolean {
        val userId = sessions.current()?.account?.id ?: return false
        var changed = false
        progress.update { all ->
            val current = all[userId] ?: UserProgress()
            val updated = transform(current)
            changed = updated !== current
            if (changed) all + (userId to updated) else all
        }
        return changed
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
