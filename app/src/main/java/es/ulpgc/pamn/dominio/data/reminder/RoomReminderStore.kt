package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.reminder.CourseReminder
import es.ulpgc.pamn.dominio.course.reminder.ReminderStore
import es.ulpgc.pamn.dominio.data.session.watchForUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// Adaptador del puerto ReminderStore guardado en el móvil con Room (recordatorios.md, 3b).
// Traduce entre entidades y dominio con CourseReminderMapper; las lecturas reactivas comparten
// watchForUser con RoomProgressStore y las escrituras son atómicas vía CourseReminderDao.
class RoomReminderStore(
    private val dao: CourseReminderDao,
    private val sessions: SessionStore,
) : ReminderStore {

    override fun reminders(): Flow<List<CourseReminder>> =
        sessions.watchForUser(whenNoSession = emptyList()) { userId ->
            dao.watchReminders(userId).map { rows -> rows.map(CourseReminderEntity::toDomain) }
        }

    override fun reminder(courseId: String): Flow<CourseReminder?> =
        sessions.watchForUser(whenNoSession = null) { userId ->
            dao.watchReminder(userId, courseId).map { it?.toDomain() }
        }

    // La sesión se lee antes de abrir la transacción: sin sesión termina sin llamar a change.
    // Dentro de la transacción, si change devuelve otro courseId lanza IllegalArgumentException
    // antes del upsert y no se escribe nada. Si change devuelve un recordatorio igual al actual no se
    // escribe (ni queda pendiente); si cambia, se guarda con pending = true (D1).
    override suspend fun update(courseId: String, change: (CourseReminder?) -> CourseReminder?) {
        val userId = sessions.current()?.account?.id ?: return
        dao.updateIfEnrolled(userId, courseId) { current ->
            val before = current?.toDomain()
            val changed = change(before) ?: return@updateIfEnrolled null
            require(changed.courseId == courseId) { "change must keep the course id $courseId" }
            if (changed == before) null else changed.toEntity(userId, pending = true)
        }
    }
}
