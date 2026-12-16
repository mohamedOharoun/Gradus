package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.settings.SettingsStore
import kotlin.time.Clock

// Caso de uso: anota una práctica en el recordatorio del curso y reprograma la alarma
// (recordatorios.md, D2 y D3).
// - Solo si el recordatorio existe y está activado. Un curso pausado también cuenta: la pausa solo
//   silencia avisos.
// - Adapta la memoria al algoritmo de Ajustes antes de practicar. adaptTo es idempotente, así que
//   se llama siempre: el ajuste es del móvil y los recordatorios, de cada usuario.
class RecordCoursePractice(
    private val reminders: ReminderStore,
    private val settings: SettingsStore,
    private val localClock: LocalReminderClock,
    private val sync: SyncReminderSchedule,
    private val clock: Clock = Clock.System,
) {

    suspend fun record(courseId: String, grade: ReviewGrade) {
        // Todo lo impuro se lee antes: la lambda de update puede repetirse.
        val now = clock.now()
        val (algorithm, time) = settings.settings.value.let { it.reminderAlgorithm to it.reminderTime }
        val scheduler = ReminderSchedulers.forAlgorithm(algorithm)
        reminders.update(courseId) { current ->
            current?.takeIf { it.enabled }?.let { reminder ->
                val state = reminder.state.adaptTo(algorithm)
                    .practiced(grade, now, scheduler) { days -> localClock.dueAt(now, days, time) }
                reminder.copy(state = state)
            }
        }
        sync.sync()
    }
}
