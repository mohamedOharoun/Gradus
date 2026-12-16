package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.course.reminder.SyncReminderSchedule

// Implementación del Command ClearUserReminders: borra los recordatorios del usuario en Room y
// sincroniza la alarma de WorkManager (cancelándola si ya no queda ninguno pendiente).
class UserRemindersCleaner(
    private val dao: CourseReminderDao,
    private val sync: SyncReminderSchedule,
) : ClearUserReminders {

    override suspend fun clearForUser(userId: String) {
        dao.deleteReminders(userId)
        sync.sync()
    }
}
