package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import kotlin.time.Clock

// Caso de uso: pausa o reanuda un curso y reprograma la alarma (recordatorios.md, D6). Va en este
// paquete, y no en progress, porque depende de la alarma.
// Sin sesión, CoursePauseStore.setPause lanza IllegalStateException: se propaga y no se reprograma nada.
class ToggleCoursePause(
    private val pauses: CoursePauseStore,
    private val sync: SyncReminderSchedule,
    // Provisional (Paso 3b): Clock.System por defecto; el truncado y el disparador de sync, en el Paso 4.
    private val clock: Clock = Clock.System,
) {

    suspend fun setPaused(courseId: String, paused: Boolean) {
        pauses.setPause(courseId, EnrollmentPause(paused, clock.now()))
        sync.sync()
    }
}
