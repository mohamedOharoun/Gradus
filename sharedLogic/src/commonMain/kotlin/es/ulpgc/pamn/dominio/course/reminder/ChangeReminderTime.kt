package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.ProgressSyncTrigger
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Instant

// Caso de uso: cambia la hora preferida y mueve los recordatorios del estudiante, también los
// desactivados (para que al reactivarlos ya tengan la hora buena).
// - Si no hay sesión o la hora no cambia, no hace nada (ni escribe ni reprograma ni sincroniza).
// - Los no vencidos pasan al mismo día local con la hora nueva; si esa hora ya pasó hoy, el de hoy
//   queda vencido y se verá en Inicio.
// - Los vencidos no se tocan: moverlos no cambiaría nada, ya están en Inicio.
// - Se escribe uno a uno (el puerto no tiene escritura en bloque); cada escritura es atómica y al
//   final se pide sincronizar siempre que cambie la hora, aunque haya 0 cursos con recordatorio (D4).
class ChangeReminderTime(
    private val reminders: ReminderStore,
    private val settings: ReminderSettingsStore,
    private val localClock: LocalReminderClock,
    private val sync: SyncReminderSchedule,
    private val progressSync: ProgressSyncTrigger,
    private val clock: Clock = Clock.System,
) {

    suspend fun change(time: ReminderTime) {
        val now = clock.now().truncateToMicros()
        if (!settings.setTime(time, now)) return
        reminders.reminders().first()
            .filterNot { it.state.isDue(now) }
            .forEach { reminder ->
                // La fecha nueva se calcula fuera de update, que debe recibir una lambda pura.
                val oldDue = reminder.state.nextDueAt
                val newDue = localClock.dueAt(oldDue, days = 0, time)
                if (newDue == oldDue) return@forEach
                reminders.update(reminder.courseId) { current ->
                    current?.movedFrom(oldDue, newDue, now)
                }
            }
        sync.sync()
        progressSync.requestSync()
    }
}

// Si la fecha cambió entre la lectura y la escritura (p. ej. una práctica, que ya usa la hora
// nueva), no se pisa con la calculada a partir de la vieja.
private fun CourseReminder.movedFrom(oldDue: Instant, newDue: Instant, now: Instant): CourseReminder? =
    if (state.nextDueAt != oldDue) null
    else copy(state = state.copy(nextDueAt = newDue), updatedAt = now)
