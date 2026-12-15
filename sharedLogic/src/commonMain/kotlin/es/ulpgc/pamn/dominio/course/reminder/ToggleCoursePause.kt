package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.CoursePauseStore

// Caso de uso: pausa o reanuda un curso y reprograma la alarma (recordatorios.md, D6). Va en este
// paquete, y no en progress, porque depende de la alarma.
// Sin sesión, setPaused lanza IllegalStateException: se propaga y no se reprograma nada.
class ToggleCoursePause(
    private val pauses: CoursePauseStore,
    private val sync: SyncReminderSchedule,
) {

    suspend fun setPaused(courseId: String, paused: Boolean) {
        pauses.setPaused(courseId, paused)
        sync.sync()
    }
}
