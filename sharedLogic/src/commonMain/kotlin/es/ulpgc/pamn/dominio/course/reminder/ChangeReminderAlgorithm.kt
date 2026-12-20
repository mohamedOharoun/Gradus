package es.ulpgc.pamn.dominio.course.reminder

import es.ulpgc.pamn.dominio.course.progress.ProgressSyncTrigger
import kotlin.time.Clock

// Caso de uso: cambia el algoritmo de repetición espaciada del usuario actual y pide sincronizar
// solo si el valor cambió de verdad (sincronizacion-preferencias-recordatorios.md, D4).
class ChangeReminderAlgorithm(
    private val settings: ReminderSettingsStore,
    private val progressSync: ProgressSyncTrigger,
    private val clock: Clock = Clock.System,
) {

    suspend fun change(algorithm: ReminderAlgorithm) {
        val now = clock.now().truncateToMicros()
        if (settings.setAlgorithm(algorithm, now)) {
            progressSync.requestSync()
        }
    }
}
