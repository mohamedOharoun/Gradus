package es.ulpgc.pamn.dominio.data.reminder

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// Acceso a `user_reminder_settings`: lectura puntual y reactiva (Flow) y actualización atómica en
// transacción (patrón Unit of Work). Usa @Upsert (sin ON CONFLICT DO UPDATE manual por SQLite 3.22).
@Dao
interface UserReminderSettingsDao {

    @Upsert
    suspend fun upsert(settings: UserReminderSettingsEntity)

    @Query("SELECT * FROM user_reminder_settings WHERE user_id = :userId")
    suspend fun find(userId: String): UserReminderSettingsEntity?

    @Query("SELECT * FROM user_reminder_settings WHERE user_id = :userId")
    fun watch(userId: String): Flow<UserReminderSettingsEntity?>

    // Lee, compara y escribe en UNA sola transacción: si `change` devuelve null no escribe y
    // devuelve false; si devuelve fila nueva, la persiste con @Upsert y devuelve true.
    @Transaction
    suspend fun update(
        userId: String,
        change: (UserReminderSettingsEntity?) -> UserReminderSettingsEntity?,
    ): Boolean {
        val updated = change(find(userId)) ?: return false
        upsert(updated)
        return true
    }
}
