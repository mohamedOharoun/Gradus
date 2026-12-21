package es.ulpgc.pamn.dominio.data.progress

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import es.ulpgc.pamn.dominio.data.reminder.CourseReminderEntity
import es.ulpgc.pamn.dominio.data.reminder.UserReminderSettingsEntity
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

// Acceso a las tablas del progreso: insertar y leer (7a), lo que usa RoomProgressStore (7b),
// sincronización (7c: pendingRows y settle) y baja / marcado protegido en transacción (B4).
// Patrón Unit of Work (@Transaction) para operaciones compuestas atómicas.
@Dao
interface ProgressDao {

    @Insert
    suspend fun insertEnrollment(enrollment: EnrollmentEntity)

    @Insert
    suspend fun insertMasteredModule(module: MasteredModuleEntity)

    // INSERT OR IGNORE: si ya hay una fila con esa clave primaria, no la toca (se conservan la fecha y
    // pending). Ojo: SQLite NO ignora así las violaciones de clave foránea; esas siguen lanzando.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEnrollmentIfAbsent(enrollment: EnrollmentEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMasteredModuleIfAbsent(module: MasteredModuleEntity)

    @Query("SELECT * FROM enrollments WHERE user_id = :userId AND course_id = :courseId")
    suspend fun enrollment(userId: String, courseId: String): EnrollmentEntity?

    @Query("SELECT * FROM mastered_modules WHERE user_id = :userId AND course_id = :courseId")
    suspend fun masteredModules(userId: String, courseId: String): List<MasteredModuleEntity>

    // Los Flow de Room vuelven a consultar con cualquier cambio en la tabla, aunque sea de otro
    // usuario u otro curso: quien los use debe filtrar los valores repetidos.
    @Query("SELECT EXISTS(SELECT 1 FROM enrollments WHERE user_id = :userId AND course_id = :courseId)")
    fun watchEnrolled(userId: String, courseId: String): Flow<Boolean>

    @Query("SELECT module_id FROM mastered_modules WHERE user_id = :userId AND course_id = :courseId")
    fun watchMasteredIds(userId: String, courseId: String): Flow<List<String>>

    // Todas las filas del usuario, para Inicio (docs/tareas/inicio.md, paso 2). Solo lectura. Cada una
    // vuelve a consultar al cambiar su tabla; RoomProgressStore.enrollments las junta.
    @Query("SELECT * FROM enrollments WHERE user_id = :userId")
    fun watchEnrollments(userId: String): Flow<List<EnrollmentEntity>>

    @Query("SELECT * FROM mastered_modules WHERE user_id = :userId")
    fun watchMasteredModules(userId: String): Flow<List<MasteredModuleEntity>>

    @Query("SELECT * FROM course_reminders WHERE user_id = :userId")
    fun watchCourseReminders(userId: String): Flow<List<CourseReminderEntity>>

    // Ids de todos los cursos en los que está inscrito el usuario. Como los otros Flow, se repite con
    // cualquier cambio en las tablas: RoomProgressStore filtra los valores iguales.
    @Query("SELECT course_id FROM enrollments WHERE user_id = :userId")
    fun watchEnrolledCourseIds(userId: String): Flow<List<String>>

    // --- Sincronización (7c): lo usan pendingRows y settle, de abajo. ---

    // Las inscripciones que hay que subir: las pendientes y las que tienen algún módulo, la pausa o el
    // recordatorio pendientes (el contrato no admite nada suelto: van dentro de su inscripción aunque ya
    // estuviera subida).
    @Query(
        """SELECT * FROM enrollments WHERE user_id = :userId AND (pending = 1 OR pause_pending = 1
               OR EXISTS (SELECT 1 FROM mastered_modules AS m WHERE m.user_id = enrollments.user_id
                          AND m.course_id = enrollments.course_id AND m.pending = 1)
               OR EXISTS (SELECT 1 FROM course_reminders AS r WHERE r.user_id = enrollments.user_id
                          AND r.course_id = enrollments.course_id AND r.pending = 1))""",
    )
    suspend fun enrollmentsToUpload(userId: String): List<EnrollmentEntity>

    @Query("SELECT * FROM mastered_modules WHERE user_id = :userId AND pending = 1")
    suspend fun pendingModules(userId: String): List<MasteredModuleEntity>

    @Query("SELECT * FROM course_reminders WHERE user_id = :userId AND pending = 1")
    suspend fun pendingReminders(userId: String): List<CourseReminderEntity>

    @Query("SELECT * FROM course_reminders WHERE user_id = :userId AND course_id = :courseId")
    suspend fun reminder(userId: String, courseId: String): CourseReminderEntity?

    @Query("SELECT * FROM user_reminder_settings WHERE user_id = :userId AND pending = 1")
    suspend fun pendingReminderSettings(userId: String): UserReminderSettingsEntity?

    @Query("SELECT * FROM user_reminder_settings WHERE user_id = :userId")
    suspend fun reminderSettings(userId: String): UserReminderSettingsEntity?

    // Sacar de la cola por clave, sin mirar fechas. Si la fila no existe, no cambia nada.
    @Query("UPDATE enrollments SET pending = 0 WHERE user_id = :userId AND course_id = :courseId")
    suspend fun unqueueEnrollment(userId: String, courseId: String)

    @Query(
        "UPDATE mastered_modules SET pending = 0 " +
            "WHERE user_id = :userId AND course_id = :courseId AND module_id = :moduleId",
    )
    suspend fun unqueueModule(userId: String, courseId: String, moduleId: String)

    // La pausa / el recordatorio salen de la cola solo si su fecha de edición local es la enviada: una
    // edición hecha mientras la petición viajaba tiene otra fecha y sigue pendiente (D3).
    @Query(
        "UPDATE enrollments SET pause_pending = 0 " +
            "WHERE user_id = :userId AND course_id = :courseId AND paused_updated_at = :sentUpdatedAt",
    )
    suspend fun unqueuePause(userId: String, courseId: String, sentUpdatedAt: Instant)

    @Query(
        "UPDATE course_reminders SET pending = 0 " +
            "WHERE user_id = :userId AND course_id = :courseId AND updated_at = :sentUpdatedAt",
    )
    suspend fun unqueueReminder(userId: String, courseId: String, sentUpdatedAt: Instant)

    @Query(
        "UPDATE user_reminder_settings SET pending = 0 " +
            "WHERE user_id = :userId AND updated_at = :sentUpdatedAt",
    )
    suspend fun unqueueReminderSettings(userId: String, sentUpdatedAt: Instant)

    // Gana la pausa remota (LWW): sobrescribe valor y fecha y deja de estar pendiente.
    @Query(
        "UPDATE enrollments SET paused = :paused, paused_updated_at = :updatedAt, pause_pending = 0 " +
            "WHERE user_id = :userId AND course_id = :courseId",
    )
    suspend fun overwritePause(userId: String, courseId: String, paused: Boolean, updatedAt: Instant)

    // Gana el recordatorio remoto: se escribe la fila entera (pending = false). @Upsert de Room hace
    // INSERT y, si choca con la clave, UPDATE (no usa la sintaxis de SQLite 3.24). Es seguro aquí: no
    // borra la fila y course_reminders no tiene hijos. Sin inscripción, la clave foránea lanza.
    @Upsert
    suspend fun upsertReminder(reminder: CourseReminderEntity)

    // Ganan las preferencias remotas (LWW): se escribe la fila entera (pending = false) con @Upsert.
    @Upsert
    suspend fun upsertReminderSettings(settings: UserReminderSettingsEntity)

    // Quedarse con la fecha más antigua (MIN con dos argumentos da el menor; las fechas son
    // nanosegundos, que conservan el orden). pending no se toca.
    @Query(
        "UPDATE enrollments SET enrolled_at = MIN(enrolled_at, :enrolledAt) " +
            "WHERE user_id = :userId AND course_id = :courseId",
    )
    suspend fun keepOlderEnrollmentDate(userId: String, courseId: String, enrolledAt: Instant)

    @Query(
        "UPDATE mastered_modules SET mastered_at = MIN(mastered_at, :masteredAt) " +
            "WHERE user_id = :userId AND course_id = :courseId AND module_id = :moduleId",
    )
    suspend fun keepOlderMasteredDate(userId: String, courseId: String, moduleId: String, masteredAt: Instant)

    // Lo pendiente del usuario. Las cuatro lecturas van en una transacción: ven el mismo estado (una
    // foto consistente), así que cada módulo y recordatorio pendiente tiene su inscripción, y las
    // preferencias pendientes viajan incluso sin ninguna inscripción.
    @Transaction
    suspend fun pendingRows(userId: String): ProgressRows = ProgressRows(
        enrollments = enrollmentsToUpload(userId),
        modules = pendingModules(userId),
        reminders = pendingReminders(userId),
        reminderSettings = pendingReminderSettings(userId),
    )

    // settle en UNA transacción: si algo lanza, se deshace todo. Nunca DELETE. Patrón Unit of Work.
    // 1. sent sale de la cola (unqueueSent, en ProgressSettle.kt).
    // 2. remote se fusiona (mergeRemote): lo que no está entra con su pending a false (de toRows); en lo
    //    que ya estaba gana la fecha más antigua y su pending no cambia; la pausa, el recordatorio y
    //    las preferencias de recordatorios van por LWW. Orden: enrollments → mastered_modules →
    //    course_reminders → user_reminder_settings (claves foráneas).
    // Sin UPSERT manual (INSERT … ON CONFLICT DO UPDATE): necesita SQLite 3.24 y Android 10 trae la 3.22.
    // Tampoco @Upsert en enrollments: reescribiría la fila entera, pending incluido.
    @Transaction
    suspend fun settle(sent: ProgressRows, remote: ProgressRows) {
        unqueueSent(sent)
        mergeRemote(remote)
    }

    // --- Baja local y marcado protegido en transacción (B4) ---

    // Baja: desde v4 las claves foráneas de mastered_modules y course_reminders llevan ON DELETE
    // CASCADE, así que este único DELETE (atómico por sí solo) borra también los dominados y el
    // recordatorio de ese usuario en ese curso. Si no hay fila, no cambia nada.
    @Query("DELETE FROM enrollments WHERE user_id = :userId AND course_id = :courseId")
    suspend fun deleteEnrollment(userId: String, courseId: String)

    // Comprueba la inscripción e inserta el módulo en la misma transacción: evita carreras con una
    // baja concurrente (la baja espera a que la transacción termine). Devuelve false si el usuario
    // no está inscrito (el almacén lanza la IllegalStateException del puerto).
    @Transaction
    suspend fun markMasteredIfEnrolled(module: MasteredModuleEntity): Boolean {
        if (enrollment(module.userId, module.courseId) == null) return false
        insertMasteredModuleIfAbsent(module)
        return true
    }

    // --- Pausa local de cursos (recordatorios.md, D6 / 3b) ---

    // Sin fecha (paused_updated_at nulo) no hay pausa guardada: el `paused` de v4 no cuenta.
    @Query(
        "SELECT EXISTS(SELECT 1 FROM enrollments WHERE user_id = :userId AND course_id = :courseId " +
            "AND paused = 1 AND paused_updated_at IS NOT NULL)",
    )
    fun watchPaused(userId: String, courseId: String): Flow<Boolean>

    @Query(
        "SELECT course_id FROM enrollments " +
            "WHERE user_id = :userId AND paused = 1 AND paused_updated_at IS NOT NULL",
    )
    fun watchPausedCourseIds(userId: String): Flow<List<String>>

    // Un solo UPDATE: guarda estado y fecha y deja la pausa pendiente, pero solo si el estado cambia
    // (la fecha no cuenta; sin pausa guardada, el estado actual es «no pausado»). No crea inscripción si
    // no existe y deja intactos enrolled_at y pending.
    @Query(
        "UPDATE enrollments SET paused = :paused, paused_updated_at = :updatedAt, pause_pending = 1 " +
            "WHERE user_id = :userId AND course_id = :courseId " +
            "AND (CASE WHEN paused_updated_at IS NULL THEN 0 ELSE paused END) != :paused",
    )
    suspend fun updatePause(userId: String, courseId: String, paused: Boolean, updatedAt: Instant)
}
