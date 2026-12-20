package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.EnrolledCourses
import es.ulpgc.pamn.dominio.course.progress.ProgressSyncTrigger
import es.ulpgc.pamn.dominio.settings.SettingsStore
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Instant

// Caso de uso: activa o desactiva el recordatorio de un curso, reprograma la alarma y pide
// sincronizar solo si el recordatorio cambia de verdad.
// - Activar sin inscripción no hace nada (ni siquiera reprograma): una baja puede terminar justo
//   al pulsar. Desactivar no lo comprueba, porque apagar nunca hace daño.
// - Reactivar conserva la memoria y lastReviewedAt: así la regla anti-inflación sigue valiendo.
class ToggleCourseReminder(
    private val reminders: ReminderStore,
    private val enrolled: EnrolledCourses,
    private val settings: SettingsStore,
    private val localClock: LocalReminderClock,
    private val sync: SyncReminderSchedule,
    private val progressSync: ProgressSyncTrigger,
    private val clock: Clock = Clock.System,
) {

    suspend fun setEnabled(courseId: String, enabled: Boolean) {
        if (enabled && courseId !in enrolled.enrolledCourseIds().first()) return
        // Todo lo impuro se lee antes: la lambda de update puede repetirse.
        val now = clock.now().truncateToMicros()
        val tomorrow = localClock.dueAt(now, days = 1, settings.settings.value.reminderTime)
        var changed = false
        reminders.update(courseId) { current ->
            val next = toggled(current, courseId, enabled, tomorrow, now)
            changed = next != null
            next
        }
        sync.sync()
        if (changed) progressSync.requestSync()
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
    current == null -> if (enabled) CourseReminder(courseId, enabled = true, ReminderState(nextDueAt = tomorrow), updatedAt = now) else null
    current.enabled == enabled -> null
    enabled -> current.copy(
        enabled = true,
        state = current.state.copy(nextDueAt = maxOf(current.state.nextDueAt, tomorrow)),
        updatedAt = now,
    )
    else -> current.copy(enabled = false, updatedAt = now)
}
