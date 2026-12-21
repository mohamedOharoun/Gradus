package es.ulpgc.pamn.dominio.data.reminder

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// Acceso a `course_reminders`: lectura puntual y reactiva (Flow) y actualización atómica en
// transacción (patrón Unit of Work). Trabaja siempre con entidades; el Mapper va en RoomReminderStore.
@Dao
interface CourseReminderDao {

    // @Upsert reescribe la fila entera, que es lo que interesa aquí: el recordatorio se guarda
    // completo cada vez. Room no usa la sintaxis UPSERT de SQLite 3.24 (Android 10 trae la 3.22):
    // intenta INSERT y, si choca con la clave primaria, hace UPDATE. Sin inscripción, la clave
    // foránea lanza SQLiteConstraintException.
    @Upsert
    suspend fun upsert(reminder: CourseReminderEntity)

    @Query("SELECT * FROM course_reminders WHERE user_id = :userId AND course_id = :courseId")
    suspend fun reminder(userId: String, courseId: String): CourseReminderEntity?

    // Todos los recordatorios del usuario (incluidos los desactivados), ordenados por curso.
    // Los Flow de Room vuelven a consultar con cualquier cambio en la tabla: RoomReminderStore
    // filtra los valores repetidos con watchForUser.
    @Query("SELECT * FROM course_reminders WHERE user_id = :userId ORDER BY course_id")
    fun watchReminders(userId: String): Flow<List<CourseReminderEntity>>

    @Query("SELECT * FROM course_reminders WHERE user_id = :userId AND course_id = :courseId")
    fun watchReminder(userId: String, courseId: String): Flow<CourseReminderEntity?>

    @Query("SELECT EXISTS(SELECT 1 FROM enrollments WHERE user_id = :userId AND course_id = :courseId)")
    suspend fun isEnrolled(userId: String, courseId: String): Boolean

    @Query("DELETE FROM course_reminders WHERE user_id = :userId")
    suspend fun deleteReminders(userId: String)

    @Query("DELETE FROM user_reminder_settings WHERE user_id = :userId")
    suspend fun deleteReminderSettings(userId: String)

    // Borra en UNA transacción atómica tanto los recordatorios de cursos (`course_reminders`) como
    // las preferencias de recordatorios (`user_reminder_settings`) del usuario al eliminar su cuenta.
    @Transaction
    suspend fun deleteAllReminderDataForUser(userId: String) {
        deleteReminders(userId)
        deleteReminderSettings(userId)
    }

    // Lee y actualiza en UNA transacción: comprueba primero la inscripción para no escribir ni
    // lanzar por clave foránea si el estudiante ya se dio de baja, lee la fila actual, aplica
    // change y solo escribe si devuelve una fila (si lanza, Room deshace la transacción).
    @Transaction
    suspend fun updateIfEnrolled(
        userId: String,
        courseId: String,
        change: (CourseReminderEntity?) -> CourseReminderEntity?,
    ) {
        if (!isEnrolled(userId, courseId)) return
        val updated = change(reminder(userId, courseId)) ?: return
        upsert(updated)
    }
}
