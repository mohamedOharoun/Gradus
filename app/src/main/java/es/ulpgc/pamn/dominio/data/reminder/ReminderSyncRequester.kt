package es.ulpgc.pamn.dominio.data.reminder

// Pide sincronizar la alarma de recordatorios sin esperar al resultado (no es suspend): quien la
// llama sigue a lo suyo. La implementa ReminderSyncLauncher (sobre appScope, para que no se
// cancele al salir de la pantalla).
// Patrón Command (fun interface): en los tests basta una lambda, p. ej. ReminderSyncRequester { count++ }.
fun interface ReminderSyncRequester {
    fun requestSync()
}
