package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.course.CourseCopyStore
import es.ulpgc.pamn.dominio.course.loadCourse
import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import es.ulpgc.pamn.dominio.course.reminder.dueReminders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlin.time.Clock

// Lo que hace ReminderWorker cuando suena la alarma (recordatorios.md, D7), fuera del worker para
// probarlo en la JVM: avisa de los recordatorios vencidos (activados y sin pausar) en UNA sola
// notificación y deja la alarma en el siguiente vencimiento futuro.
// Los títulos salen de la copia local del curso, nunca de la red.
class NotifyDueReminders(
    private val reminders: ReminderStore,
    private val pauses: CoursePauseStore,
    private val copies: CourseCopyStore,
    private val notifier: ReminderNotifier,
    private val sync: SyncReminderSchedule,
    private val clock: Clock = Clock.System,
) {

    suspend fun run() {
        val due = dueReminders(
            reminders = reminders.reminders().first(),
            pausedCourseIds = pauses.pausedCourseIds().first(),
            now = clock.now(),
        )
        if (due.isNotEmpty()) notifier.notify(due.map { it.toNotice() })

        // EL ORDEN ES CRÍTICO: sync() programa con REPLACE el MISMO trabajo único que está ejecutando
        // este worker, así que WorkManager lo cancela. Si sync() fuera antes de notificar, el aviso
        // se perdería. Por eso va siempre al final, haya avisado o no.
        sync.sync()
    }

    private suspend fun CourseReminder.toNotice() = ReminderNotice(courseId, titleOf(courseId))

    // Sin copia o si leerla falla, se avisa igual sin título. La cancelación se relanza siempre.
    private suspend fun titleOf(courseId: String): String? =
        try {
            copies.loadCourse(courseId)?.title
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
}
