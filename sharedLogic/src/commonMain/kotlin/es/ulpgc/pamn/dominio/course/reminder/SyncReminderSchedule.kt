package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

// Caso de uso: deja la alarma en el siguiente vencimiento futuro de los recordatorios activados y
// sin pausar del estudiante de la sesión; si no hay ninguno (o no hay sesión), la quita.
// La lectura va dentro del Mutex: si coinciden dos llamadas, la última en terminar ha leído lo más
// reciente y su alarma es la buena. Por eso la app debe usar una sola instancia.
class SyncReminderSchedule(
    private val reminders: ReminderStore,
    private val pauses: CoursePauseStore,
    private val alarm: ReminderAlarmScheduler,
    private val clock: Clock = Clock.System,
) {
    private val mutex = Mutex()

    suspend fun sync() = mutex.withLock {
        val next = nextTriggerInstant(
            reminders = reminders.reminders().first(),
            pausedCourseIds = pauses.pausedCourseIds().first(),
            now = clock.now(),
        )
        if (next == null) alarm.cancel() else alarm.schedule(next)
    }
}
