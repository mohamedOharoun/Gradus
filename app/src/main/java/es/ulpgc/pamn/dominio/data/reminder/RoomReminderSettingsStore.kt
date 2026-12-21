package es.ulpgc.pamn.dominio.data.reminder

import es.ulpgc.pamn.dominio.account.SessionStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettingsStore
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.course.reminder.truncateToMicros
import es.ulpgc.pamn.dominio.data.session.watchForUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

// Adaptador del puerto ReminderSettingsStore sobre Room (D3). Aislado por usuario con watchForUser
// y escrituras atómicas en transacción: sin sesión o sin cambio efectivo devuelve false sin escribir.
class RoomReminderSettingsStore(
    private val dao: UserReminderSettingsDao,
    private val sessions: SessionStore,
) : ReminderSettingsStore {

    override fun settings(): Flow<ReminderSettings> =
        sessions.watchForUser(whenNoSession = ReminderSettings.DEFAULT) { userId ->
            dao.watch(userId).map { it?.toDomain() ?: ReminderSettings.DEFAULT }
        }

    override suspend fun setAlgorithm(algorithm: ReminderAlgorithm, updatedAt: Instant): Boolean =
        writeChange(updatedAt) { current ->
            if (current.algorithm == algorithm) null else current.copy(algorithm = algorithm)
        }

    override suspend fun setTime(time: ReminderTime, updatedAt: Instant): Boolean =
        writeChange(updatedAt) { current ->
            if (current.time == time) null else current.copy(time = time)
        }

    private suspend fun writeChange(
        updatedAt: Instant,
        transform: (ReminderSettings) -> ReminderSettings?,
    ): Boolean {
        val userId = sessions.current()?.account?.id ?: return false
        val truncated = updatedAt.truncateToMicros()
        return dao.update(userId) { row ->
            val before = row?.toDomain() ?: ReminderSettings.DEFAULT
            val changed = transform(before) ?: return@update null
            changed.copy(updatedAt = truncated).toEntity(userId, pending = true)
        }
    }
}
