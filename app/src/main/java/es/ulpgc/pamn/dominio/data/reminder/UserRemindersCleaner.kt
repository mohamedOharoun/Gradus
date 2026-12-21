package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule

// Implementación del Command ClearUserReminders: borra en transacción los recordatorios de cursos y
// las preferencias de recordatorios del usuario en Room y sincroniza la alarma de WorkManager
// (cancelándola si ya no queda ninguno pendiente).
class UserRemindersCleaner(
    private val dao: CourseReminderDao,
    private val sync: SyncReminderSchedule,
) : ClearUserReminders {

    override suspend fun clearForUser(userId: String) {
        dao.deleteAllReminderDataForUser(userId)
        sync.sync()
    }
}
