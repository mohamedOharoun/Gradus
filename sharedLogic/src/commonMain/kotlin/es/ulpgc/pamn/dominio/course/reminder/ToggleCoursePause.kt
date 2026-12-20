package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore
import es.ulpgc.pamn.dominio.course.progress.EnrollmentPause
import es.ulpgc.pamn.dominio.course.progress.ProgressSyncTrigger
import kotlinx.coroutines.flow.first
import kotlin.time.Clock

// Caso de uso: pausa o reanuda un curso, reprograma la alarma (recordatorios.md, D6) y pide
// sincronizar solo si el estado de pausa cambia de verdad. Va en este paquete, y no en progress,
// porque depende de la alarma.
// Sin sesión, CoursePauseStore.setPause lanza IllegalStateException: se propaga y no se reprograma ni sincroniza.
class ToggleCoursePause(
    private val pauses: CoursePauseStore,
    private val sync: SyncReminderSchedule,
    private val progressSync: ProgressSyncTrigger,
    private val clock: Clock = Clock.System,
) {

    suspend fun setPaused(courseId: String, paused: Boolean) {
        val wasPaused = pauses.paused(courseId).first()
        pauses.setPause(courseId, EnrollmentPause(paused, clock.now().truncateToMicros()))
        val changed = pauses.paused(courseId).first() != wasPaused
        sync.sync()
        if (changed) progressSync.requestSync()
    }
}
