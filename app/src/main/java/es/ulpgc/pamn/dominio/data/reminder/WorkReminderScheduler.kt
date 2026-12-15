package es.ulpgc.pamn.dominio.data.reminder

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlarmScheduler
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

// Adapter: implementa el puerto ReminderAlarmScheduler con WorkManager (recordatorios.md, D7).
// - Trabajo único ("course-reminders") con ExistingWorkPolicy.REPLACE: siempre hay como mucho una
//   alarma, la última programada.
// - Sin restricción de red: el aviso funciona sin conexión.
// - initialDelay hasta `at`: WorkManager no ejecuta ReminderWorker antes de ese momento.
class WorkReminderScheduler(
    private val workManager: WorkManager,
    private val clock: Clock = Clock.System,
) : ReminderAlarmScheduler {

    override fun schedule(at: Instant) {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMillisUntil(at, clock.now()), TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    // Si no hay trabajo con ese nombre, WorkManager no hace nada.
    override fun cancel() {
        workManager.cancelUniqueWork(WORK_NAME)
    }

    companion object {
        const val WORK_NAME: String = "course-reminders"
    }
}

// Función pura: el retraso hasta `at`, redondeado hacia arriba al milisegundo (mejor 1 ms tarde que
// despertar antes del vencimiento) y nunca negativo (lo pasado se ejecuta ya).
internal fun delayMillisUntil(at: Instant, now: Instant): Long {
    val delay = at - now
    val whole = delay.inWholeMilliseconds
    val roundedUp = if (delay > whole.milliseconds) whole + 1 else whole
    return roundedUp.coerceAtLeast(0)
}
