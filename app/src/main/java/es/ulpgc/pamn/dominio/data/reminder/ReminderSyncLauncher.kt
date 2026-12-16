package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Patrón Command: implementa ReminderSyncRequester lanzando sync.sync() en un ámbito de aplicación
// (appScope), así reprogramar o cancelar la alarma no se cancela al salir de la pantalla.
// CancellationException se relanza siempre; el resto de Exception se descarta porque sync() lee
// la sesión y Room, y un fallo ahí no debe cerrar la app (la alarma se arregla la próxima vez
// que se abra).
class ReminderSyncLauncher(
    private val sync: SyncReminderSchedule,
    private val scope: CoroutineScope,
) : ReminderSyncRequester {

    override fun requestSync() {
        scope.launch {
            try {
                sync.sync()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // La alarma se corrige la próxima vez que se abra la app.
            }
        }
    }
}
