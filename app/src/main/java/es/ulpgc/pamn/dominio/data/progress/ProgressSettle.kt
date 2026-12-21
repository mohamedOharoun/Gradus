package es.ulpgc.pamn.dominio.data.progress

import es.ulpgc.pamn.dominio.course.progress.mergePause
import es.ulpgc.pamn.dominio.course.reminder.mergeReminder
import es.ulpgc.pamn.dominio.course.reminder.mergeReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.remoteWins
import es.ulpgc.pamn.dominio.course.reminder.truncateToMicros
import es.ulpgc.pamn.dominio.data.reminder.CourseReminderEntity
import es.ulpgc.pamn.dominio.data.reminder.UserReminderSettingsEntity
import es.ulpgc.pamn.dominio.data.reminder.toDomain
import es.ulpgc.pamn.dominio.data.reminder.toEntity

// Las dos mitades de ProgressDao.settle (D2/D3), aparte para que el DAO sea corto. Solo llaman a las
// consultas del DAO: la transacción la abre settle. Sin SQL de UPSERT (SQLite 3.22 de Android 10):
// INSERT OR IGNORE + UPDATE condicional, y las reglas LWW son las funciones puras de sharedLogic
// (mergePause / mergeReminder / remoteWins + mergeReminderSettings), no SQL.

// 1. Lo enviado sale de la cola, por clave. La pausa, el recordatorio y las preferencias de
//    recordatorios, solo si se enviaron (fecha de edición enviada no nula) y su fecha de edición local
//    sigue siendo esa: una edición hecha mientras la petición viajaba sigue pendiente (como
//    stillPending de UserProgressSync). Si lo enviado era null no hay fecha y el pendiente no se toca.
internal suspend fun ProgressDao.unqueueSent(sent: ProgressRows) {
    sent.enrollments.forEach { row ->
        unqueueEnrollment(row.userId, row.courseId)
        row.pausedUpdatedAt?.let { sentAt -> unqueuePause(row.userId, row.courseId, sentAt) }
    }
    sent.modules.forEach { unqueueModule(it.userId, it.courseId, it.moduleId) }
    sent.reminders.forEach { unqueueReminder(it.userId, it.courseId, it.updatedAt) }
    sent.reminderSettings?.let { unqueueReminderSettings(it.userId, it.updatedAt.truncateToMicros()) }
}

// 2. Lo remoto se fusiona en el orden enrollments → mastered_modules → course_reminders →
//    user_reminder_settings (claves foráneas). La inscripción y los módulos: unión y fecha más antigua,
//    pending intacto. La pausa, el recordatorio y las preferencias: LWW; si gana el remoto sobrescribe
//    y deja de estar pendiente; si no, no se escribe.
internal suspend fun ProgressDao.mergeRemote(remote: ProgressRows) {
    remote.enrollments.forEach { row ->
        insertEnrollmentIfAbsent(row)
        keepOlderEnrollmentDate(row.userId, row.courseId, row.enrolledAt)
        mergeRemotePause(row)
    }
    remote.modules.forEach {
        insertMasteredModuleIfAbsent(it)
        keepOlderMasteredDate(it.userId, it.courseId, it.moduleId, it.masteredAt)
    }
    remote.reminders.forEach { mergeRemoteReminder(it) }
    remote.reminderSettings?.let { mergeRemoteReminderSettings(it) }
}

// null pierde contra cualquier pausa: sin pausa remota no se toca nada. La fila existe (se acaba de
// insertar o ya estaba).
private suspend fun ProgressDao.mergeRemotePause(remote: EnrollmentEntity) {
    val incoming = remote.pause() ?: return
    val local = enrollment(remote.userId, remote.courseId)?.pause()
    val merged = mergePause(local, incoming)
    if (merged != null && merged != local) {
        overwritePause(remote.userId, remote.courseId, merged.paused, merged.updatedAt)
    }
}

private suspend fun ProgressDao.mergeRemoteReminder(remote: CourseReminderEntity) {
    val local = reminder(remote.userId, remote.courseId)?.toDomain()
    val merged = mergeReminder(local, remote.toDomain())
    if (merged != null && merged != local) {
        upsertReminder(merged.toEntity(remote.userId, pending = false))
    }
}

// Reutiliza remoteWins y mergeReminderSettings de sharedLogic sin decidir por igualdad: si el remoto
// gana, sobrescribe con updatedAt truncado y pending = false; si no, conserva fila y pending.
private suspend fun ProgressDao.mergeRemoteReminderSettings(remote: UserReminderSettingsEntity) {
    val incoming = remote.toDomain()
    val local = reminderSettings(remote.userId)?.toDomain()
    if (remoteWins(local, incoming)) {
        val winner = mergeReminderSettings(local, incoming) ?: return
        upsertReminderSettings(winner.toEntity(remote.userId, pending = false))
    }
}
