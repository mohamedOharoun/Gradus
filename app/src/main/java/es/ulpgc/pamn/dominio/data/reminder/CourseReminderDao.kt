package es.ulpgc.pamn.dominio.data.reminder

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

// Acceso mínimo a `course_reminders` (3a). Los Flow y la transacción de actualización llegan en 3b.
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
}
