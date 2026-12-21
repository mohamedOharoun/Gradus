package es.ulpgc.pamn.dominio.data.reminder

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import es.ulpgc.pamn.dominio.course.reminder.ReminderAlgorithm
import es.ulpgc.pamn.dominio.course.reminder.ReminderSettings
import es.ulpgc.pamn.dominio.course.reminder.ReminderTime
import es.ulpgc.pamn.dominio.course.reminder.truncateToMicros
import kotlin.time.Instant

// Fila de la tabla `user_reminder_settings` (v6): preferencias de recordatorios por cuenta
// (algoritmo y hora preferida) sincronizadas con el progreso (D1-D3). Una fila por usuario; solo
// existe tras una escritura local o remota, así que `updated_at` es siempre NOT NULL.
@Entity(tableName = "user_reminder_settings")
data class UserReminderSettingsEntity(
    @PrimaryKey
    @ColumnInfo(name = "user_id") val userId: String,
    val algorithm: String,
    val hour: Int,
    val minute: Int,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(defaultValue = "0") val pending: Boolean = false,
)

// Patrón Mapper: convierte entre la fila de Room y el Value Object del dominio.
// `ReminderTime` y `ReminderAlgorithm.valueOf` validan rangos y valores al leer.
fun UserReminderSettingsEntity.toDomain(): ReminderSettings = ReminderSettings(
    algorithm = ReminderAlgorithm.valueOf(algorithm),
    time = ReminderTime(hour, minute),
    updatedAt = updatedAt,
)

// Persiste siempre `updatedAt` truncado a microsegundos para coincidir con PostgreSQL y la LWW.
fun ReminderSettings.toEntity(userId: String, pending: Boolean = false): UserReminderSettingsEntity {
    val at = requireNotNull(updatedAt) { "ReminderSettings persisted in Room must have updatedAt" }
    return UserReminderSettingsEntity(
        userId = userId,
        algorithm = algorithm.name,
        hour = time.hour,
        minute = time.minute,
        updatedAt = at.truncateToMicros(),
        pending = pending,
    )
}
