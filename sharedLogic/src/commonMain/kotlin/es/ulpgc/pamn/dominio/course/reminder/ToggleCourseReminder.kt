package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.EnrolledCourses
import es.ulpgc.pamn.dominio.settings.SettingsStore
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Instant

// Caso de uso: activa o desactiva el recordatorio de un curso y reprograma la alarma.
// - Activar sin inscripción no hace nada (ni siquiera reprograma): una baja puede terminar justo
//   al pulsar. Desactivar no lo comprueba, porque apagar nunca hace daño.
// - Reactivar conserva la memoria y lastReviewedAt: así la regla anti-inflación sigue valiendo.
class ToggleCourseReminder(
    private val reminders: ReminderStore,
    private val enrolled: EnrolledCourses,
    private val settings: SettingsStore,
    private val localClock: LocalReminderClock,
    private val sync: SyncReminderSchedule,
    private val clock: Clock = Clock.System,
) {

    suspend fun setEnabled(courseId: String, enabled: Boolean) {
        if (enabled && courseId !in enrolled.enrolledCourseIds().first()) return
        // Todo lo impuro se lee antes: la lambda de update puede repetirse.
        val now = clock.now()
        val tomorrow = localClock.dueAt(now, days = 1, settings.settings.value.reminderTime)
        reminders.update(courseId) { current -> toggled(current, courseId, enabled, tomorrow, now) }
        sync.sync()
    }
}

// Pura: null significa «no escribas nada» (no existía y se desactiva, o ya tenía ese valor).
private fun toggled(
    current: CourseReminder?,
    courseId: String,
    enabled: Boolean,
    tomorrow: Instant,
    now: Instant,
): CourseReminder? = when {
    // Provisional (Paso 3a): solo el recordatorio nuevo lleva updatedAt = now; las copias, en el Paso 4.
    current == null -> if (enabled) CourseReminder(courseId, enabled = true, ReminderState(nextDueAt = tomorrow), updatedAt = now) else null
    current.enabled == enabled -> null
    enabled -> current.copy(enabled = true, state = current.state.copy(nextDueAt = maxOf(current.state.nextDueAt, tomorrow)))
    else -> current.copy(enabled = false)
}
