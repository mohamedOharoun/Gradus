package es.ulpgc.pamn.dominio.course.progress

// Puerto ligero (patrón Port / SAM) para pedir una sincronización en segundo plano cuando cambia
// algo del progreso (pausa o recordatorio). La app lo inyecta desde ReminderModule hacia WorkManager.
fun interface ProgressSyncTrigger {
    fun requestSync()
}
