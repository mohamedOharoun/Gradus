package es.ulpgc.pamn.dominio.data.reminder

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import es.ulpgc.pamn.dominio.data.progress.EnrollmentEntity
import kotlin.time.Instant

// Fila de la tabla `course_reminders` (v4): el recordatorio de un usuario para un curso, con la
// memoria del algoritmo aplanada en columnas. Una fila por usuario y curso.
// La clave foránea (user_id, course_id) → enrollments con ON DELETE CASCADE: sin inscripción no hay
// recordatorio, y darse de baja lo borra solo. Empieza igual que la clave primaria, así que SQLite
// ya tiene su índice.
// v5: `updated_at` (fecha de la última edición, la usa la LWW) y `pending` (falta por subir). Los
// recordatorios que vienen de v4 quedan con updated_at = 0 y pending = 0.
// El init comprueba que las dos columnas de FSRS van juntas; Room usa este constructor al leer, así
// que se comprueba al escribir y al leer. Los rangos los valida el dominio en toDomain().
@Entity(
    tableName = "course_reminders",
    primaryKeys = ["user_id", "course_id"],
    foreignKeys = [
        ForeignKey(
            entity = EnrollmentEntity::class,
            parentColumns = ["user_id", "course_id"],
            childColumns = ["user_id", "course_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class CourseReminderEntity(
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "course_id") val courseId: String,
    val enabled: Boolean,
    @ColumnInfo(name = "next_due_at") val nextDueAt: Instant,
    @ColumnInfo(name = "last_reviewed_at") val lastReviewedAt: Instant?,
    val repetitions: Int,
    val lapses: Int,
    @ColumnInfo(name = "interval_days") val intervalDays: Int,
    @ColumnInfo(name = "ease_factor") val easeFactor: Double,
    @ColumnInfo(name = "leitner_box") val leitnerBox: Int,
    @ColumnInfo(name = "fsrs_stability") val fsrsStability: Double?,
    @ColumnInfo(name = "fsrs_difficulty") val fsrsDifficulty: Double?,
    @ColumnInfo(name = "updated_at", defaultValue = "0") val updatedAt: Instant,
    @ColumnInfo(defaultValue = "0") val pending: Boolean = false,
) {
    init {
        require((fsrsStability == null) == (fsrsDifficulty == null)) {
            "fsrs_stability y fsrs_difficulty van las dos o ninguna."
        }
    }
}
