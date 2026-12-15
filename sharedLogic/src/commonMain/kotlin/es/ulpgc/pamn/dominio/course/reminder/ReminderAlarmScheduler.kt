package es.ulpgc.pamn.dominio.course.reminder

import kotlin.time.Instant

// Puerto: la única alarma de recordatorios del móvil (recordatorios.md, D7). En la app lo
// implementa WorkReminderScheduler con un trabajo único de WorkManager.
interface ReminderAlarmScheduler {

    // Programa la alarma para `at`; si ya había una, la sustituye.
    fun schedule(at: Instant)

    // Quita la alarma. Si no había ninguna, no hace nada.
    fun cancel()
}
