package es.ulpgc.pamn.dominio.data.reminder

// Puerto ligero en app/ (patrón Command, igual que ClearUserDrafts): limpia los recordatorios
// locales de una cuenta al eliminarla y sincroniza la alarma, sin acoplar DeleteAccountViewModel
// a Room ni a WorkManager.
fun interface ClearUserReminders {
    suspend fun clearForUser(userId: String)
}
